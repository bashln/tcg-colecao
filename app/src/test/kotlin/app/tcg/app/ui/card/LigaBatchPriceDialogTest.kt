package app.tcg.app.ui.card

import app.tcg.app.testutil.testCard
import app.tcg.core.data.ligapokemon.LigaBatchTarget
import app.tcg.core.data.ligapokemon.LigaQuote
import app.tcg.core.domain.model.CardVariant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LigaBatchPriceDialogTest {

    private val sampleTarget = LigaBatchTarget(
        card = testCard("sv01-025", name = "Pikachu"),
        ownedVariants = setOf(CardVariant.NORMAL),
        hasExistingQuoteForAllOwned = false,
        oldestUpdatedAt = null,
    )
    private val sampleQuote = LigaQuote(normalMedium = 9.90, foilMedium = null)

    @Test
    fun persist_liga_batch_quote_distinguishes_updated_missing_and_failed() = runTest {
        assertEquals(
            QuoteSaveOutcome.Updated,
            persistLigaBatchQuote(sampleTarget, sampleQuote) { _, _ -> true },
        )
        assertEquals(
            QuoteSaveOutcome.MissingQuote,
            persistLigaBatchQuote(sampleTarget, sampleQuote) { _, _ -> false },
        )
        assertEquals(
            QuoteSaveOutcome.Failed,
            persistLigaBatchQuote(sampleTarget, sampleQuote) { _, _ ->
                throw IllegalStateException("database write failed")
            },
        )
    }

    @Test
    fun persist_liga_batch_quote_rethrows_cancellation_exception() = runTest {
        var rethrown = false
        try {
            persistLigaBatchQuote(sampleTarget, sampleQuote) { _, _ ->
                throw CancellationException("dialog dismissed")
            }
        } catch (_: CancellationException) {
            rethrown = true
        }
        assertTrue(rethrown)
    }

    @Test
    fun should_abort_for_main_frame_error_ignores_inactive_and_aborted_urls() {
        val url1 = "https://www.ligapokemon.com.br/?view=cards/card&card=Card1&num=001"
        val url2 = "https://www.ligapokemon.com.br/?view=cards/card&card=Card2&num=002"
        val redirectUrl = "https://www.ligapokemon.com.br/?view=cards/card&card=Card2&ed=SVI"

        assertFalse(shouldAbortForMainFrameError(active = null, failedUrl = url1, abortedUrls = emptySet()))

        val pendingNav = ActiveCardNavigation(generation = 2, expectedUrl = url2, started = false)
        assertFalse(shouldAbortForMainFrameError(pendingNav, failedUrl = url1, abortedUrls = setOf(url1)))
        assertTrue(shouldAbortForMainFrameError(pendingNav, failedUrl = url2, abortedUrls = setOf(url1)))

        val startedNav = pendingNav.copy(started = true)
        assertFalse(shouldAbortForMainFrameError(startedNav, failedUrl = url1, abortedUrls = setOf(url1)))
        assertTrue(shouldAbortForMainFrameError(startedNav, failedUrl = redirectUrl, abortedUrls = setOf(url1)))
    }
}
