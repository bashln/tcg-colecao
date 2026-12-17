package app.tcg.core.data.ligapokemon

import app.tcg.core.domain.model.Card
import app.tcg.core.domain.model.CardPrice
import app.tcg.core.domain.model.CardVariant
import app.tcg.core.domain.model.CollectionEntry
import app.tcg.core.domain.model.CollectionItem
import app.tcg.core.domain.model.Condition
import app.tcg.core.domain.model.Currency
import app.tcg.core.domain.model.PriceSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LigaBatchRefreshTest {

    @Test
    fun deduplicates_cards_and_orders_missing_quotes_before_oldest_existing() {
        val freshCard = card(
            id = "sv01-001",
            name = "Bulbasaur",
            prices = listOf(ligaPrice(CardVariant.NORMAL, 2.50, "2026-12-16T10:00:00Z")),
        )
        val staleCard = card(
            id = "sv01-002",
            name = "Ivysaur",
            prices = listOf(ligaPrice(CardVariant.NORMAL, 5.00, "2026-11-01T10:00:00Z")),
        )
        val missingCard = card(
            id = "sv01-003",
            name = "Venusaur",
            prices = emptyList(),
        )
        val partiallyMissingCard = card(
            id = "sv01-004",
            name = "Charmander",
            variants = setOf(CardVariant.NORMAL, CardVariant.HOLOFOIL),
            prices = listOf(ligaPrice(CardVariant.NORMAL, 1.50, "2026-12-15T10:00:00Z")),
        )

        val entries = listOf(
            entry(freshCard, CardVariant.NORMAL),
            entry(staleCard, CardVariant.NORMAL),
            entry(missingCard, CardVariant.NORMAL),
            entry(missingCard, CardVariant.NORMAL, Condition.LIGHTLY_PLAYED),
            entry(partiallyMissingCard, CardVariant.NORMAL),
            entry(partiallyMissingCard, CardVariant.HOLOFOIL),
        )

        val plan = LigaBatchPlanner.plan(entries)

        assertEquals(
            listOf("sv01-003", "sv01-004", "sv01-002", "sv01-001"),
            plan.map { it.card.id },
        )
        assertFalse(plan[0].hasExistingQuoteForAllOwned)
        assertFalse(plan[1].hasExistingQuoteForAllOwned)
        assertEquals(setOf(CardVariant.NORMAL, CardVariant.HOLOFOIL), plan[1].ownedVariants)
        assertTrue(plan[2].hasExistingQuoteForAllOwned)
        assertTrue(plan[3].hasExistingQuoteForAllOwned)
    }

    @Test
    fun prices_to_save_persists_valid_positive_quotes_and_checks_owned_coverage() {
        val c = card(
            id = "sv01-025",
            name = "Pikachu",
            variants = setOf(CardVariant.NORMAL, CardVariant.HOLOFOIL),
        )
        val target = LigaBatchPlanner.plan(listOf(entry(c, CardVariant.HOLOFOIL))).single()

        val normalOnly = LigaQuote(normalMedium = 4.20, foilMedium = null)
        val savedNormalOnly = LigaBatchPlanner.pricesToSave(target, normalOnly)
        assertEquals(mapOf(CardVariant.NORMAL to 4.20), savedNormalOnly)
        assertFalse(LigaBatchPlanner.coversOwnedVariant(target, savedNormalOnly))

        val both = LigaQuote(normalMedium = 4.20, foilMedium = 12.80)
        val savedBoth = LigaBatchPlanner.pricesToSave(target, both)
        assertEquals(mapOf(CardVariant.HOLOFOIL to 12.80, CardVariant.NORMAL to 4.20), savedBoth)
        assertTrue(LigaBatchPlanner.coversOwnedVariant(target, savedBoth))

        val invalid = LigaQuote(normalMedium = 0.0, foilMedium = -1.0)
        assertTrue(LigaBatchPlanner.pricesToSave(target, invalid).isEmpty())
    }

    private fun card(
        id: String,
        name: String,
        variants: Set<CardVariant> = setOf(CardVariant.NORMAL),
        prices: List<CardPrice> = emptyList(),
    ) = Card(
        id = id,
        name = name,
        setId = "sv01",
        setName = "Scarlet & Violet",
        collectorNumber = id.substringAfter('-'),
        rarity = "Common",
        hp = 60,
        types = listOf("Grass"),
        attacks = emptyList(),
        imageUrl = null,
        variants = variants,
        prices = prices,
        setTotal = 198,
    )

    private fun ligaPrice(variant: CardVariant, market: Double, updatedAt: String) = CardPrice(
        source = PriceSource.LIGAPOKEMON,
        variant = variant,
        currency = Currency.BRL,
        market = market,
        low = null,
        mid = market,
        high = null,
        trend = null,
        avg1 = null,
        avg7 = null,
        avg30 = null,
        updatedAt = updatedAt,
    )

    private fun entry(
        card: Card,
        variant: CardVariant,
        condition: Condition = Condition.NEAR_MINT,
    ) = CollectionEntry(
        item = CollectionItem(
            id = "${card.id}-$variant-$condition",
            cardId = card.id,
            quantity = 1,
            condition = condition,
            variant = variant,
            pricePaid = null,
            addedAt = 0L,
        ),
        card = card,
    )
}
