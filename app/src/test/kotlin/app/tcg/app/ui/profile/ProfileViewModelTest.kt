package app.tcg.app.ui.profile

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import app.tcg.app.data.backup.BackupStatus
import app.tcg.app.data.backup.CollectionBackup
import app.tcg.app.data.backup.ImportLocalState
import app.tcg.app.data.backup.ImportPreview
import app.tcg.app.data.backup.ImportResult
import app.tcg.app.data.backup.ImportSummary
import app.tcg.app.data.backup.ImportTicket
import app.tcg.app.data.backup.ValidatedWebBackup
import app.tcg.app.data.preferences.AppPreferences
import app.tcg.app.data.prices.PriceRefresher
import app.tcg.app.testutil.FakeCollectionRepository
import app.tcg.app.testutil.MainDispatcherRule
import app.tcg.app.testutil.testCard
import app.tcg.app.testutil.testEntry
import app.tcg.app.testutil.testPrice
import app.tcg.core.data.ligapokemon.LigaBatchSummary
import app.tcg.core.data.ligapokemon.LigaQuote
import app.tcg.core.data.repository.CardRepository
import app.tcg.core.data.repository.PriceRefreshReport
import app.tcg.core.data.repository.SetCatalogResult
import app.tcg.core.domain.model.Card
import app.tcg.core.domain.model.CardPrice
import app.tcg.core.domain.model.CardVariant
import app.tcg.core.domain.model.Condition
import app.tcg.core.domain.model.Currency
import app.tcg.core.domain.model.Money
import app.tcg.core.domain.model.PriceSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

class FakeCollectionBackup : CollectionBackup {
    val _status = MutableStateFlow<BackupStatus>(BackupStatus.Unset)
    override val status: Flow<BackupStatus> = _status

    var chosenFolder: String? = null
    var previewResult: ImportPreview = ImportPreview.Invalid("Sem arquivo")
    var confirmResult: ImportResult = ImportResult.Success(ImportSummary(1, 0, 0))

    override suspend fun chooseBackupFolder(treeUri: String) {
        chosenFolder = treeUri
        _status.value = BackupStatus.Current(treeUri, 12345L)
    }

    override suspend fun previewImport(bytes: ByteArray): ImportPreview = previewResult

    override suspend fun confirmImport(ticket: ImportTicket): ImportResult = confirmResult
}

@RunWith(RobolectricTestRunner::class)
@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun initial_state_is_loading_then_empty_collection_settles() = runTest {
        val viewModel = ProfileViewModel(FakeCollectionRepository())
        assertEquals(true, viewModel.state.value.loading)

        advanceUntilIdle()

        assertEquals(false, viewModel.state.value.loading)
        assertEquals(0, viewModel.state.value.stats.totalCards)
        assertNull(viewModel.state.value.stats.investment)
    }

    @Test
    fun stats_carry_breakdowns_and_explain_incomplete_investment() = runTest {
        val viewModel = ProfileViewModel(
            FakeCollectionRepository(
                listOf(
                    testEntry(
                        testCard("a", setId = "s1", prices = listOf(testPrice(3.0))),
                        qty = 2,
                        pricePaid = Money(1.0, Currency.USD),
                    ),
                    testEntry(
                        testCard("b", setId = "s2", prices = listOf(testPrice(5.0))),
                        condition = Condition.LIGHTLY_PLAYED,
                    ),
                ),
            ),
        )
        advanceUntilIdle()

        val stats = viewModel.state.value.stats
        assertEquals(Money(11.0, Currency.USD), stats.totalValue)
        assertEquals(3, stats.totalCards)
        assertEquals(2, stats.distinctSets)
        assertEquals(listOf(Money(1.0, Currency.USD)), stats.investment?.investedByCurrency)
        assertEquals(
            app.tcg.core.domain.stats.ProfitResult.Unavailable(
                app.tcg.core.domain.stats.ProfitUnavailableReason.INCOMPLETE_PURCHASE_RECORDS,
            ),
            stats.investment?.profit,
        )
        assertEquals(Condition.NEAR_MINT, stats.byCondition.first().key)
    }

    @Test
    fun choose_backup_folder_updates_service_and_reflects_status() = runTest {
        val fakeBackup = FakeCollectionBackup()
        val viewModel = ProfileViewModel(FakeCollectionRepository(), fakeBackup)
        advanceUntilIdle()

        assertEquals(BackupStatus.Unset, viewModel.state.value.backupStatus)

        viewModel.chooseBackupFolder(Uri.parse("content://tree/my-backup"))
        advanceUntilIdle()

        assertEquals("content://tree/my-backup", fakeBackup.chosenFolder)
        assertTrue(viewModel.state.value.backupStatus is BackupStatus.Current)
    }

    @Test
    fun preview_import_and_confirmation_lifecycle() = runTest {
        val fakeBackup = FakeCollectionBackup()
        val ticket = ImportTicket(
            backup = ValidatedWebBackup("2026-10-18T10:00:00Z", emptyList()),
            expectedLocalState = ImportLocalState(emptyList(), emptyMap(), null, emptySet()),
            actions = emptyList(),
            summary = ImportSummary(added = 2, merged = 1, unchanged = 0),
        )
        fakeBackup.previewResult = ImportPreview.Ready(ticket)
        fakeBackup.confirmResult = ImportResult.Success(ImportSummary(2, 1, 0))
        val viewModel = ProfileViewModel(FakeCollectionRepository(), fakeBackup)
        advanceUntilIdle()

        viewModel.previewImport(byteArrayOf(1, 2, 3))
        advanceUntilIdle()

        assertNotNull(viewModel.state.value.activePreview)
        assertEquals(2, viewModel.state.value.activePreview!!.summary.added)

        viewModel.confirmImport()
        advanceUntilIdle()

        assertNull(viewModel.state.value.activePreview)
        assertNotNull(viewModel.state.value.importMessage)
        assertTrue(viewModel.state.value.importMessage!!.contains("2 adicionadas, 1 combinadas"))
    }

    @Test
    fun refresh_prices_then_collection_mutation_updates_stats() = runTest {
        val entry = testEntry(testCard("a", prices = listOf(testPrice(3.0))))
        val collection = FakeCollectionRepository(listOf(entry))
        val cards = object : CardRepository {
            override suspend fun searchByName(name: String): List<Card> = emptyList()
            override suspend fun searchByNumber(setId: String?, collectorNumber: String): List<Card> = emptyList()
            override suspend fun getCard(id: String): Card? = null
            override suspend fun getSetCatalog(setId: String): SetCatalogResult = SetCatalogResult.Unavailable
            override suspend fun refreshPrices(cardIds: List<String>): PriceRefreshReport =
                PriceRefreshReport(requested = cardIds.size, refreshed = cardIds.size, unavailable = 0)
        }
        val viewModel = ProfileViewModel(collection, priceRefresher = PriceRefresher(collection, cards))
        advanceUntilIdle()
        assertEquals(Money(3.0, Currency.USD), viewModel.state.value.stats.totalValue)

        viewModel.refreshPrices()
        advanceUntilIdle()
        assertNotNull(viewModel.state.value.refreshPricesMessage)

        collection.entries.value = listOf(
            testEntry(testCard("a", prices = listOf(testPrice(3.0))), qty = 2),
        )
        advanceUntilIdle()

        assertEquals(Money(6.0, Currency.USD), viewModel.state.value.stats.totalValue)
    }

    @Test
    fun preview_import_invalid_sets_error_message() = runTest {
        val fakeBackup = FakeCollectionBackup()
        fakeBackup.previewResult = ImportPreview.Invalid("Arquivo corrompido")
        val viewModel = ProfileViewModel(FakeCollectionRepository(), fakeBackup)
        advanceUntilIdle()

        viewModel.previewImport(byteArrayOf())
        advanceUntilIdle()

        assertNull(viewModel.state.value.activePreview)
        assertEquals("Arquivo corrompido", viewModel.state.value.previewError)
    }

    @Test
    fun refresh_prices_with_liga_opens_batch_targets_and_saves_quotes() = runTest {
        val pricedCard = testCard(
            "a",
            name = "Bulbasaur",
            prices = listOf(testPrice(0.58, source = PriceSource.LIGAPOKEMON, currency = Currency.BRL)),
        )
        val unpricedCard = testCard("b", name = "Pikachu", prices = emptyList())
        val collectionRepo = FakeCollectionRepository(
            listOf(
                testEntry(pricedCard),
                testEntry(unpricedCard),
            ),
        )
        val savedCalls = mutableListOf<Triple<String, CardVariant, Double>>()
        val fakeCardRepo = object : CardRepository {
            override suspend fun searchByName(name: String): List<Card> = emptyList()
            override suspend fun searchByNumber(setId: String?, collectorNumber: String): List<Card> = emptyList()
            override suspend fun searchByNumbers(collectorNumbers: Set<String>): List<Card> = emptyList()
            override suspend fun getCard(id: String): Card? = null
            override suspend fun getSetCatalog(setId: String): SetCatalogResult = SetCatalogResult.Unavailable
            override suspend fun refreshPrices(cardIds: List<String>): PriceRefreshReport =
                error("API refresh must not run when LigaPokémon is selected")

            override suspend fun saveCardPrice(
                cardId: String,
                source: PriceSource,
                variant: CardVariant,
                marketPrice: Double,
            ) {
                savedCalls += Triple(cardId, variant, marketPrice)
            }
        }
        val sharedPrefs = ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("profile_vm_test_prefs", Context.MODE_PRIVATE)
        val prefs = AppPreferences(sharedPrefs).apply {
            setPriceSource(PriceSource.LIGAPOKEMON)
        }
        val viewModel = ProfileViewModel(
            repository = collectionRepo,
            preferences = prefs,
            cardRepository = fakeCardRepo,
        )
        advanceUntilIdle()

        viewModel.refreshPrices()
        advanceUntilIdle()

        val targets = requireNotNull(viewModel.state.value.ligaBatchTargets)
        assertEquals(listOf("b", "a"), targets.map { it.card.id })

        val covered = viewModel.saveLigaBatchQuote(targets.first(), LigaQuote(normalMedium = 12.50, foilMedium = null))
        assertTrue(covered)
        assertEquals(listOf(Triple("b", CardVariant.NORMAL, 12.50)), savedCalls)

        viewModel.finishLigaBatchRefresh(
            LigaBatchSummary(total = 2, updated = 2, missingQuote = 0, failed = 0, cancelled = false),
        )
        advanceUntilIdle()

        assertNull(viewModel.state.value.ligaBatchTargets)
        assertEquals("LigaPokémon: 2 de 2 cartas atualizadas.", viewModel.state.value.refreshPricesMessage)
    }

    @Test
    fun format_liga_batch_summary_reports_partial_and_cancelled_runs_honestly() {
        assertEquals(
            "LigaPokémon: 20 de 25 cartas atualizadas (4 sem cotação, 1 com falha).",
            formatLigaBatchSummary(LigaBatchSummary(total = 25, updated = 20, missingQuote = 4, failed = 1, cancelled = false)),
        )
        assertEquals(
            "Atualização interrompida: 12 de 25 cartas atualizadas.",
            formatLigaBatchSummary(LigaBatchSummary(total = 25, updated = 12, missingQuote = 1, failed = 0, cancelled = true)),
        )
    }

    @Test
    fun refresh_prices_with_liga_does_not_open_dialog_without_card_repository() = runTest {
        val sharedPrefs = ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("profile_vm_no_card_repo", Context.MODE_PRIVATE)
        val prefs = AppPreferences(sharedPrefs).apply {
            setPriceSource(PriceSource.LIGAPOKEMON)
        }
        val viewModel = ProfileViewModel(
            repository = FakeCollectionRepository(listOf(testEntry(testCard("a")))),
            preferences = prefs,
            cardRepository = null,
        )
        advanceUntilIdle()

        viewModel.refreshPrices()
        advanceUntilIdle()

        assertNull(viewModel.state.value.ligaBatchTargets)
        assertEquals(false, viewModel.state.value.refreshingPrices)
    }

    @Test
    fun refresh_prices_with_liga_prevents_double_tap_and_resets_on_list_error() = runTest {
        val gate = CompletableDeferred<Unit>()
        var listCalls = 0
        var shouldFail = false
        val baseRepo = FakeCollectionRepository(listOf(testEntry(testCard("a"))))
        val gatedRepo = object : app.tcg.core.data.repository.CollectionRepository by baseRepo {
            override suspend fun list(): List<app.tcg.core.domain.model.CollectionEntry> {
                listCalls += 1
                gate.await()
                if (shouldFail) throw IllegalStateException("disk error")
                return baseRepo.list()
            }
        }
        val fakeCardRepo = object : CardRepository {
            override suspend fun searchByName(name: String): List<Card> = emptyList()
            override suspend fun searchByNumber(setId: String?, collectorNumber: String): List<Card> = emptyList()
            override suspend fun searchByNumbers(collectorNumbers: Set<String>): List<Card> = emptyList()
            override suspend fun getCard(id: String): Card? = null
            override suspend fun getSetCatalog(setId: String): SetCatalogResult = SetCatalogResult.Unavailable
            override suspend fun refreshPrices(cardIds: List<String>): PriceRefreshReport = error("unused")
            override suspend fun saveCardPrice(cardId: String, source: PriceSource, variant: CardVariant, marketPrice: Double) {}
        }
        val sharedPrefs = ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("profile_vm_double_tap", Context.MODE_PRIVATE)
        val prefs = AppPreferences(sharedPrefs).apply {
            setPriceSource(PriceSource.LIGAPOKEMON)
        }
        val viewModel = ProfileViewModel(
            repository = gatedRepo,
            preferences = prefs,
            cardRepository = fakeCardRepo,
        )
        advanceUntilIdle()

        viewModel.refreshPrices()
        viewModel.refreshPrices()
        runCurrent()
        assertTrue(viewModel.state.value.refreshingPrices)

        shouldFail = true
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, listCalls)
        assertEquals(false, viewModel.state.value.refreshingPrices)
        assertNull(viewModel.state.value.ligaBatchTargets)
        assertEquals("Não foi possível carregar sua coleção agora.", viewModel.state.value.refreshPricesMessage)
    }
}
