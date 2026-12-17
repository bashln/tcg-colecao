package app.tcg.core.data.discovery

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class WebDiscoveryTest {

    @Test
    fun returns_immediately_when_probe_is_ready() = runTest {
        val phases = mutableListOf<WebDiscoveryPhase>()

        val result = awaitWebDiscovery(onPhase = { phases += it }) {
            WebDiscoveryProbe.Ready("R\$ 0,49")
        }

        assertEquals("R\$ 0,49", result)
        assertEquals(0L, currentTime)
        assertEquals(listOf(WebDiscoveryPhase.LOADING), phases)
    }

    @Test
    fun keeps_polling_pending_until_ready() = runTest {
        var probes = 0

        val result = awaitWebDiscovery(retryDelayMs = 1_500L) {
            probes += 1
            if (probes <= 3) WebDiscoveryProbe.Pending else WebDiscoveryProbe.Ready("R\$ 0,49")
        }

        assertEquals("R\$ 0,49", result)
        assertEquals(4, probes)
        assertEquals(4_500L, currentTime)
    }

    @Test
    fun transitions_to_verifying_immediately_on_challenge_without_duplicates() = runTest {
        val phases = mutableListOf<WebDiscoveryPhase>()
        var probes = 0

        val result = awaitWebDiscovery(
            timeoutMs = 30_000L,
            retryDelayMs = 1_000L,
            verifyingAfterMs = 20_000L,
            onPhase = { phases += it },
        ) {
            probes += 1
            when {
                probes <= 3 -> WebDiscoveryProbe.ChallengeDetected
                else -> WebDiscoveryProbe.Ready("R\$ 12,50")
            }
        }

        assertEquals("R\$ 12,50", result)
        assertEquals(3_000L, currentTime)
        assertEquals(
            listOf(WebDiscoveryPhase.LOADING, WebDiscoveryPhase.VERIFYING),
            phases,
        )
    }

    @Test
    fun falls_back_to_verifying_after_window_when_pending() = runTest {
        val phases = mutableListOf<WebDiscoveryPhase>()

        awaitWebDiscovery<String>(
            timeoutMs = 10_000L,
            retryDelayMs = 1_000L,
            verifyingAfterMs = 3_000L,
            onPhase = { phases += it },
        ) {
            WebDiscoveryProbe.Pending
        }

        assertEquals(
            listOf(
                WebDiscoveryPhase.LOADING,
                WebDiscoveryPhase.VERIFYING,
                WebDiscoveryPhase.TIMED_OUT,
            ),
            phases,
        )
    }

    @Test
    fun emits_timed_out_and_returns_null_at_deadline() = runTest {
        val phases = mutableListOf<WebDiscoveryPhase>()

        val result = awaitWebDiscovery<String>(
            timeoutMs = 6_000L,
            retryDelayMs = 1_500L,
            onPhase = { phases += it },
        ) {
            WebDiscoveryProbe.Pending
        }

        assertNull(result)
        assertEquals(6_000L, currentTime)
        assertEquals(WebDiscoveryPhase.TIMED_OUT, phases.last())
    }

    @Test
    fun hung_probe_is_bounded_by_read_timeout() = runTest {
        var probes = 0

        val result = awaitWebDiscovery<String>(
            timeoutMs = 4_000L,
            retryDelayMs = 1_000L,
            readTimeoutMs = 500L,
        ) {
            probes += 1
            awaitCancellation()
        }

        assertNull(result)
        assertEquals(4_000L, currentTime)
        assertTrue(probes in 2..4, "expected bounded probes within 4s deadline, got $probes")
    }

    @Test
    fun default_budget_covers_cloudflare_challenge() {
        assertTrue(
            WebDiscoveryBudget.TIMEOUT_MS >= 60_000L,
            "A challenge took ~40 s on a real device; the deadline must leave room above that.",
        )
        assertTrue(WebDiscoveryBudget.VERIFYING_AFTER_MS < WebDiscoveryBudget.TIMEOUT_MS)
    }

    @Test
    fun anti_bot_detector_recognizes_cloudflare_titles_and_snippets() {
        assertTrue(AntiBotDetector.isChallenge(title = "Just a moment...", bodySnippet = null))
        assertTrue(AntiBotDetector.isChallenge(title = "Um momento…", bodySnippet = null))
        assertTrue(AntiBotDetector.isChallenge(title = "Attention Required! | Cloudflare", bodySnippet = null))
        assertTrue(
            AntiBotDetector.isChallenge(
                title = "LigaPokémon",
                bodySnippet = "Verify you are human by completing the action below.",
            ),
        )
        assertTrue(
            AntiBotDetector.isChallenge(
                title = null,
                bodySnippet = "Verificando se você é humano. Isso pode levar alguns segundos.",
            ),
        )
        assertTrue(
            AntiBotDetector.isChallenge(
                title = "",
                bodySnippet = "Please enable JavaScript and cookies to continue",
            ),
        )
        assertTrue(
            AntiBotDetector.isChallenge(
                title = "",
                bodySnippet = "Checking your browser before accessing ligapokemon.com.br",
            ),
        )
        assertTrue(
            AntiBotDetector.isChallenge(
                title = "LigaPokémon",
                bodySnippet = "Charizard ex - R\$ 45,00",
                hasChallengeWidget = true,
            ),
        )
    }

    @Test
    fun returns_null_early_when_page_settled_without_payload() = runTest {
        val phases = mutableListOf<WebDiscoveryPhase>()

        val result = awaitWebDiscovery<String>(
            timeoutMs = 75_000L,
            retryDelayMs = 1_000L,
            settledTimeoutMs = 3_000L,
            onPhase = { phases += it },
        ) {
            WebDiscoveryProbe.PageSettled
        }

        assertNull(result)
        assertEquals(3_000L, currentTime)
        assertEquals(listOf(WebDiscoveryPhase.LOADING), phases)
    }

    @Test
    fun resets_settled_window_when_challenge_appears() = runTest {
        val phases = mutableListOf<WebDiscoveryPhase>()
        var probes = 0

        val result = awaitWebDiscovery(
            timeoutMs = 30_000L,
            retryDelayMs = 1_000L,
            settledTimeoutMs = 3_000L,
            onPhase = { phases += it },
        ) {
            probes += 1
            when {
                probes <= 2 -> WebDiscoveryProbe.PageSettled
                probes <= 6 -> WebDiscoveryProbe.ChallengeDetected
                else -> WebDiscoveryProbe.Ready("R\$ 18,00")
            }
        }

        assertEquals("R\$ 18,00", result)
        assertEquals(listOf(WebDiscoveryPhase.LOADING, WebDiscoveryPhase.VERIFYING), phases)
    }

    @Test
    fun anti_bot_detector_returns_false_for_normal_pages_and_blanks() {
        assertFalse(
            AntiBotDetector.isChallenge(
                title = "Charizard ex (125/197) - LigaPokémon",
                bodySnippet = "Menor R\$ 39,90 Médio R\$ 48,50 Maior R\$ 60,00",
            ),
        )
        assertFalse(AntiBotDetector.isChallenge(title = null, bodySnippet = null))
        assertFalse(AntiBotDetector.isChallenge(title = "   ", bodySnippet = ""))
    }
}
