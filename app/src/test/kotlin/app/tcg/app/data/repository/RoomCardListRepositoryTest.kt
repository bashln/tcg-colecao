package app.tcg.app.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.tcg.app.data.local.CardPriceEntity
import app.tcg.app.data.local.TcgDatabase
import app.tcg.app.data.local.toPrice
import app.tcg.app.testutil.testCard
import app.tcg.app.testutil.testPrice
import app.tcg.core.domain.model.CardListDetail
import app.tcg.core.domain.model.CardListKind
import app.tcg.core.domain.model.CardVariant
import app.tcg.core.domain.model.Currency
import app.tcg.core.domain.model.PriceSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RoomCardListRepositoryTest {
    private lateinit var database: TcgDatabase
    private lateinit var repository: RoomCardListRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, TcgDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = RoomCardListRepository(database, database.cardListDao(), database.cardDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun assignment_deduplicates_cards_and_retries_without_duplicate_memberships() = runTest {
        val wanted = repository.create("  Quero  ", CardListKind.WANTED)
        val missing = repository.create("Faltantes", CardListKind.MISSING)
        val furret = testCard("swsh3-136", prices = listOf(testPrice(0.27)))
        val charizard = testCard("swsh4-25")
        database.cardDao().captureCardPrices(furret, System.currentTimeMillis())

        val first = repository.addCards(
            listOf(furret.copy(prices = emptyList()), charizard, furret.copy(prices = emptyList())),
            setOf(wanted.id, missing.id),
        )
        val retry = repository.addCards(listOf(furret.copy(prices = emptyList()), charizard), setOf(wanted.id, missing.id))

        assertEquals(4, first.addedMemberships)
        assertEquals(0, first.existingMemberships)
        assertEquals(0, retry.addedMemberships)
        assertEquals(4, retry.existingMemberships)
        assertEquals("Quero", repository.observeLists().first().first { it.list.id == wanted.id }.list.name)
        assertEquals(2, repository.observeLists().first().first { it.list.id == wanted.id }.cardCount)
        assertEquals(listOf(furret.id, charizard.id), repository.observeList(wanted.id).first()?.cards?.map { it.id })
        assertEquals(listOf(testPrice(0.27)), database.cardDao().pricesFor(furret.id).map { it.toPrice() })
    }

    @Test
    fun assignment_to_missing_destination_is_atomic() = runTest {
        val existing = repository.create("Quero", CardListKind.WANTED)

        val failure = runCatching {
            repository.addCards(listOf(testCard("swsh3-136")), setOf(existing.id, "deleted-list"))
        }.exceptionOrNull()

        assertTrue(failure is IllegalArgumentException)
        assertNull(database.cardDao().getById("swsh3-136"))
        assertTrue(repository.observeList(existing.id).first()?.cards.orEmpty().isEmpty())
    }

    @Test
    fun deleting_list_removes_members_but_keeps_card_cache() = runTest {
        val list = repository.create("Quero", CardListKind.WANTED)
        repository.addCards(listOf(testCard("swsh3-136")), setOf(list.id))

        repository.delete(list.id)

        assertFalse(repository.observeLists().first().any { it.list.id == list.id })
        assertTrue(database.cardListDao().observeCards(list.id).first().isEmpty())
        assertTrue(database.cardDao().getById("swsh3-136") != null)
    }

    @Test
    fun observe_list_reemits_when_a_card_price_changes() = runBlocking {
        val list = repository.create("Quero", CardListKind.WANTED)
        val card = testCard("swsh3-136", prices = listOf(testPrice(0.27)))
        database.cardDao().captureCardPrices(card, System.currentTimeMillis())
        repository.addCards(listOf(card.copy(prices = emptyList())), setOf(list.id))
        val emissions = Channel<CardListDetail?>(Channel.UNLIMITED)
        val collector = launch(Dispatchers.Default) {
            repository.observeList(list.id).collect { emissions.send(it) }
        }
        try {
            val before = withTimeout(5000) {
                var detail = emissions.receive()
                while (detail?.cards?.singleOrNull()?.prices?.firstOrNull {
                        it.source == PriceSource.TCGPLAYER && it.variant == CardVariant.NORMAL
                    }?.market != 0.27) {
                    detail = emissions.receive()
                }
                detail
            }
            val initialMarket = before!!.cards.single().prices.first {
                it.source == PriceSource.TCGPLAYER && it.variant == CardVariant.NORMAL
            }.market ?: Double.NaN
            assertEquals(0.27, initialMarket, 0.0)

            database.cardDao().saveSinglePrice(
                CardPriceEntity(
                    cardId = card.id,
                    source = PriceSource.TCGPLAYER,
                    variant = CardVariant.NORMAL,
                    currency = Currency.USD,
                    market = 2.0,
                    low = null,
                    mid = null,
                    high = null,
                    trend = null,
                    avg1 = null,
                    avg7 = null,
                    avg30 = null,
                    updatedAt = null,
                ),
                System.currentTimeMillis(),
            )

            val updated = withTimeout(5000) {
                var detail = emissions.receive()
                while (detail?.cards?.singleOrNull()?.prices?.firstOrNull {
                        it.source == PriceSource.TCGPLAYER && it.variant == CardVariant.NORMAL
                    }?.market != 2.0) {
                    detail = emissions.receive()
                }
                detail
            }
            val updatedMarket = updated!!.cards.single().prices.first {
                it.source == PriceSource.TCGPLAYER && it.variant == CardVariant.NORMAL
            }.market ?: Double.NaN
            assertEquals(2.0, updatedMarket, 0.0)
        } finally {
            collector.cancelAndJoin()
        }
    }

    @Test
    fun rename_rejects_an_empty_name_without_touching_the_row() = runTest {
        val list = repository.create("Quero", CardListKind.WANTED)

        val failure = runCatching { repository.rename(list.id, "   ") }.exceptionOrNull()

        assertTrue(failure is IllegalArgumentException)
        assertEquals("Quero", repository.observeLists().first().single { it.list.id == list.id }.list.name)
    }
}
