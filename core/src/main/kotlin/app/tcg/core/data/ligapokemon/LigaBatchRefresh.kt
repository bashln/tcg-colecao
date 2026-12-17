package app.tcg.core.data.ligapokemon

import app.tcg.core.domain.model.Card
import app.tcg.core.domain.model.CardVariant
import app.tcg.core.domain.model.CollectionEntry
import app.tcg.core.domain.model.PriceSource

data class LigaBatchTarget(
    val card: Card,
    val ownedVariants: Set<CardVariant>,
    val hasExistingQuoteForAllOwned: Boolean,
    val oldestUpdatedAt: String?,
)

data class LigaBatchSummary(
    val total: Int,
    val updated: Int,
    val missingQuote: Int,
    val failed: Int,
    val cancelled: Boolean,
)

object LigaBatchPlanner {

    /**
     * Deduplicates collection entries by card and orders cards missing a LigaPokémon quote first,
     * followed by the stalest existing quotes so partial or cancelled runs maximize coverage.
     */
    fun plan(entries: List<CollectionEntry>): List<LigaBatchTarget> {
        if (entries.isEmpty()) return emptyList()
        return entries
            .groupBy { it.card.id }
            .values
            .map { group ->
                val card = group.first().card
                val ownedVariants = group.map { it.item.variant }.toSet()
                val ligaPrices = card.prices.filter {
                    it.source == PriceSource.LIGAPOKEMON &&
                        it.market != null &&
                        it.market.isFinite() &&
                        it.market > 0.0
                }
                val pricedVariants = ligaPrices.map { it.variant }.toSet()
                val hasAllOwned = ownedVariants.all { it in pricedVariants }
                val oldestUpdatedAt = ligaPrices
                    .mapNotNull { it.updatedAt?.takeIf(String::isNotBlank) }
                    .minOrNull()
                LigaBatchTarget(
                    card = card,
                    ownedVariants = ownedVariants,
                    hasExistingQuoteForAllOwned = hasAllOwned,
                    oldestUpdatedAt = oldestUpdatedAt,
                )
            }
            .sortedWith(
                compareBy<LigaBatchTarget>(
                    { it.hasExistingQuoteForAllOwned },
                    { it.oldestUpdatedAt ?: "" },
                    { it.card.name },
                    { it.card.id },
                ),
            )
    }

    /** Returns every valid positive LigaPokémon quote to persist for this card's variants. */
    fun pricesToSave(target: LigaBatchTarget, quote: LigaQuote): Map<CardVariant, Double> {
        val variants = (target.ownedVariants + target.card.variants).distinct()
        val result = linkedMapOf<CardVariant, Double>()
        for (variant in variants) {
            val amount = quote.mediumFor(variant)
            if (amount != null && amount.isFinite() && amount > 0.0) {
                result[variant] = amount
            }
        }
        return result
    }

    /** True when at least one variant the user owns received a valid LigaPokémon quote. */
    fun coversOwnedVariant(
        target: LigaBatchTarget,
        savedPrices: Map<CardVariant, Double>,
    ): Boolean = target.ownedVariants.any { it in savedPrices }
}
