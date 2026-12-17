package app.tcg.core.data.discovery

import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Shared polling budgets for discovering structured data from a web page loaded inside a WebView.
 * Anti-bot interstitials (such as Cloudflare Turnstile) routinely take ~30–40 s on real devices, so
 * the default timeout leaves headroom above that while [VERIFYING_AFTER_MS] acts as a fallback
 * signal when a challenge is not recognized directly from the DOM.
 */
object WebDiscoveryBudget {
    const val TIMEOUT_MS = 75_000L
    const val RETRY_DELAY_MS = 1_500L
    const val VERIFYING_AFTER_MS = 20_000L

    /** Faster polling and grace window for batch runs where cookies are already cleared. */
    const val BATCH_RETRY_DELAY_MS = 600L
    const val BATCH_SETTLED_TIMEOUT_MS = 4_000L

    /** A single probe is a WebView JS round trip; a dead renderer must not stall the wait. */
    const val READ_TIMEOUT_MS = 2_000L
}

enum class WebDiscoveryPhase { LOADING, VERIFYING, TIMED_OUT }

sealed interface WebDiscoveryProbe<out T : Any> {
    data object Pending : WebDiscoveryProbe<Nothing>
    data object PageSettled : WebDiscoveryProbe<Nothing>
    data object ChallengeDetected : WebDiscoveryProbe<Nothing>
    data class Ready<T : Any>(val value: T) : WebDiscoveryProbe<T>
}

object AntiBotDetector {
    private val markers = listOf(
        "just a moment",
        "um momento",
        "attention required",
        "checking your browser",
        "verify you are human",
        "verificando",
        "cf-turnstile",
        "challenges.cloudflare.com",
        "enable javascript and cookies",
    )

    fun isChallenge(
        title: String?,
        bodySnippet: String?,
        hasChallengeWidget: Boolean = false,
    ): Boolean {
        if (hasChallengeWidget) return true
        return containsMarker(title) || containsMarker(bodySnippet)
    }

    private fun containsMarker(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        val normalized = text.lowercase(Locale.ROOT)
        return markers.any { normalized.contains(it) }
    }
}

/**
 * Polls [probe] until it returns [WebDiscoveryProbe.Ready] or [timeoutMs] elapses.
 * Returns null only when the deadline passes. Both the total wait and each individual probe are
 * bounded so an unresponsive WebView cannot exceed [timeoutMs].
 */
suspend fun <T : Any> awaitWebDiscovery(
    timeoutMs: Long = WebDiscoveryBudget.TIMEOUT_MS,
    retryDelayMs: Long = WebDiscoveryBudget.RETRY_DELAY_MS,
    verifyingAfterMs: Long = WebDiscoveryBudget.VERIFYING_AFTER_MS,
    readTimeoutMs: Long = WebDiscoveryBudget.READ_TIMEOUT_MS,
    settledTimeoutMs: Long? = null,
    onPhase: (WebDiscoveryPhase) -> Unit = {},
    probe: suspend () -> WebDiscoveryProbe<T>,
): T? {
    require(timeoutMs > 0 && retryDelayMs > 0 && readTimeoutMs > 0) {
        "awaitWebDiscovery needs positive budgets to terminate"
    }
    if (settledTimeoutMs != null) {
        require(settledTimeoutMs > 0) {
            "settledTimeoutMs must be positive when provided"
        }
    }
    var phase = WebDiscoveryPhase.LOADING
    onPhase(phase)

    var settledWithoutPayload = false
    val value = withTimeoutOrNull(timeoutMs) {
        var waited = 0L
        var settledWaited = 0L
        while (true) {
            val result = withTimeoutOrNull(readTimeoutMs) { probe() } ?: WebDiscoveryProbe.Pending
            when (result) {
                is WebDiscoveryProbe.Ready -> return@withTimeoutOrNull result.value
                WebDiscoveryProbe.ChallengeDetected -> {
                    settledWaited = 0L
                    if (phase != WebDiscoveryPhase.VERIFYING) {
                        phase = WebDiscoveryPhase.VERIFYING
                        onPhase(phase)
                    }
                }
                WebDiscoveryProbe.PageSettled -> {
                    if (settledTimeoutMs != null && settledWaited >= settledTimeoutMs) {
                        settledWithoutPayload = true
                        return@withTimeoutOrNull null
                    }
                }
                WebDiscoveryProbe.Pending -> {
                    settledWaited = 0L
                }
            }
            delay(retryDelayMs)
            waited += retryDelayMs
            if (result == WebDiscoveryProbe.PageSettled && settledTimeoutMs != null) {
                settledWaited += retryDelayMs
            }
            if (phase != WebDiscoveryPhase.VERIFYING && waited >= verifyingAfterMs) {
                phase = WebDiscoveryPhase.VERIFYING
                onPhase(phase)
            }
        }
        @Suppress("UNREACHABLE_CODE")
        null
    }

    if (value == null && !settledWithoutPayload) {
        onPhase(WebDiscoveryPhase.TIMED_OUT)
    }
    return value
}
