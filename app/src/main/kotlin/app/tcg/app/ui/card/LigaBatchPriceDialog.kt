package app.tcg.app.ui.card

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.tcg.app.R
import app.tcg.app.ui.components.WebViewAliveFlag
import app.tcg.app.ui.components.buildProbeScript
import app.tcg.app.ui.components.markWebViewStale
import app.tcg.app.ui.components.probeWebView
import app.tcg.core.data.discovery.WebDiscoveryBudget
import app.tcg.core.data.discovery.WebDiscoveryPhase
import app.tcg.core.data.discovery.WebDiscoveryProbe
import app.tcg.core.data.discovery.awaitWebDiscovery
import app.tcg.core.data.ligapokemon.LigaBatchSummary
import app.tcg.core.data.ligapokemon.LigaBatchTarget
import app.tcg.core.data.ligapokemon.LigaPokemonUrl
import app.tcg.core.data.ligapokemon.LigaQuote
import app.tcg.core.data.ligapokemon.LigaQuoteParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.selects.select

private val BATCH_COMPACT_VIEWPORT_HEIGHT = 168.dp
private val BATCH_EXPANDED_VIEWPORT_HEIGHT = 420.dp
private val BATCH_MAX_DIALOG_WIDTH = 560.dp
private const val BETWEEN_CARDS_DELAY_MS = 350L

private enum class BatchPhase { Loading, Verifying, Done }
internal enum class CardAbortReason { TransportError, Skipped }
internal enum class QuoteSaveOutcome { Updated, MissingQuote, Failed }

internal data class ActiveCardNavigation(
    val generation: Int,
    val expectedUrl: String,
    val started: Boolean = false,
)

internal data class CardAbortSignal(
    val generation: Int,
    val reason: CardAbortReason,
)

internal fun shouldAbortForMainFrameError(
    active: ActiveCardNavigation?,
    failedUrl: String?,
    abortedUrls: Set<String>,
): Boolean {
    if (active == null) return false
    if (failedUrl == active.expectedUrl) return true
    if (failedUrl != null && failedUrl in abortedUrls) return false
    return active.started
}

internal suspend fun persistLigaBatchQuote(
    target: LigaBatchTarget,
    quote: LigaQuote,
    onQuoteFound: suspend (LigaBatchTarget, LigaQuote) -> Boolean,
): QuoteSaveOutcome = try {
    if (onQuoteFound(target, quote)) QuoteSaveOutcome.Updated else QuoteSaveOutcome.MissingQuote
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    QuoteSaveOutcome.Failed
}

/**
 * Updates LigaPokémon prices for a collection using a single shared WebView so Cloudflare
 * verification only needs to be completed once per session instead of once per card.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LigaBatchPriceDialog(
    targets: List<LigaBatchTarget>,
    onQuoteFound: suspend (LigaBatchTarget, LigaQuote) -> Boolean,
    onComplete: (LigaBatchSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val alive = remember { WebViewAliveFlag(true) }
    val abortChannel = remember { Channel<CardAbortSignal>(Channel.BUFFERED) }
    val probeScript = remember { buildProbeScript(LIGA_QUOTE_EXPRESSION) }
    val currentOnQuoteFound by rememberUpdatedState(onQuoteFound)
    val currentOnComplete by rememberUpdatedState(onComplete)

    var activeNavigation by remember { mutableStateOf<ActiveCardNavigation?>(null) }
    val abortedUrls = remember { mutableSetOf<String>() }
    var currentIndex by remember { mutableIntStateOf(0) }
    var phase by remember { mutableStateOf(BatchPhase.Loading) }
    var expanded by remember { mutableStateOf(false) }
    var updatedCount by remember { mutableIntStateOf(0) }
    var missingCount by remember { mutableIntStateOf(0) }
    var failedCount by remember { mutableIntStateOf(0) }

    val webView = remember {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(this, true)
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView,
                    request: WebResourceRequest,
                ): Boolean = request.isForMainFrame && request.url?.scheme != "https"

                override fun onPageStarted(
                    view: WebView,
                    url: String?,
                    favicon: Bitmap?,
                ) {
                    val active = activeNavigation ?: return
                    if (url == active.expectedUrl) {
                        activeNavigation = active.copy(started = true)
                    }
                }

                override fun onReceivedError(
                    view: WebView,
                    request: WebResourceRequest,
                    error: WebResourceError,
                ) {
                    val active = activeNavigation ?: return
                    if (
                        alive.value &&
                        request.isForMainFrame &&
                        phase != BatchPhase.Done &&
                        shouldAbortForMainFrameError(active, request.url?.toString(), abortedUrls)
                    ) {
                        abortChannel.trySend(CardAbortSignal(active.generation, CardAbortReason.TransportError))
                    }
                }
            }
        }
    }

    DisposableEffect(webView) {
        onDispose {
            alive.value = false
            activeNavigation = null
            abortChannel.close()
            webView.stopLoading()
            webView.onPause()
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.destroy()
        }
    }

    LaunchedEffect(webView, targets) {
        if (targets.isEmpty()) {
            phase = BatchPhase.Done
            return@LaunchedEffect
        }
        for ((index, target) in targets.withIndex()) {
            if (!alive.value) break
            val generation = index + 1
            val url = LigaPokemonUrl.buildUrl(target.card)
            currentIndex = index
            phase = BatchPhase.Loading
            while (abortChannel.tryReceive().isSuccess) {
                // Drain any stale signal from the previous card before starting the next navigation.
            }

            activeNavigation = null
            webView.stopLoading()
            markWebViewStale(webView, alive)
            abortedUrls.remove(url)
            activeNavigation = ActiveCardNavigation(generation = generation, expectedUrl = url)
            webView.loadUrl(url)

            var settledWithoutPayload = false
            var abortReason: CardAbortReason? = null
            val quote = coroutineScope {
                val discovery = async {
                    awaitWebDiscovery(
                        timeoutMs = WebDiscoveryBudget.TIMEOUT_MS,
                        retryDelayMs = WebDiscoveryBudget.BATCH_RETRY_DELAY_MS,
                        verifyingAfterMs = WebDiscoveryBudget.VERIFYING_AFTER_MS,
                        readTimeoutMs = WebDiscoveryBudget.READ_TIMEOUT_MS,
                        settledTimeoutMs = WebDiscoveryBudget.BATCH_SETTLED_TIMEOUT_MS,
                        onPhase = { discoveryPhase ->
                            when (discoveryPhase) {
                                WebDiscoveryPhase.LOADING -> phase = BatchPhase.Loading
                                WebDiscoveryPhase.VERIFYING -> phase = BatchPhase.Verifying
                                WebDiscoveryPhase.TIMED_OUT -> Unit
                            }
                        },
                    ) {
                        val probe = probeWebView(webView, probeScript, alive) { payload ->
                            LigaQuoteParser.parse(payload, target.card.collectorNumber)
                        }
                        settledWithoutPayload = probe == WebDiscoveryProbe.PageSettled
                        probe
                    }
                }
                var result: LigaQuote? = null
                var done = false
                while (!done) {
                    select<Unit> {
                        discovery.onAwait { found ->
                            result = found
                            done = true
                        }
                        abortChannel.onReceive { signal ->
                            if (signal.generation == generation) {
                                abortReason = signal.reason
                                discovery.cancel()
                                done = true
                            }
                        }
                    }
                }
                result
            }

            activeNavigation = null
            if (quote == null) {
                abortedUrls += url
            }

            when {
                quote != null -> {
                    CookieManager.getInstance().flush()
                    when (persistLigaBatchQuote(target, quote, currentOnQuoteFound)) {
                        QuoteSaveOutcome.Updated -> updatedCount += 1
                        QuoteSaveOutcome.MissingQuote -> missingCount += 1
                        QuoteSaveOutcome.Failed -> failedCount += 1
                    }
                }
                abortReason == CardAbortReason.Skipped -> missingCount += 1
                abortReason == CardAbortReason.TransportError -> failedCount += 1
                settledWithoutPayload -> missingCount += 1
                else -> failedCount += 1
            }

            if (index < targets.lastIndex && alive.value) {
                delay(BETWEEN_CARDS_DELAY_MS)
            }
        }
        activeNavigation = null
        webView.stopLoading()
        webView.onPause()
        phase = BatchPhase.Done
    }

    fun finish(cancelled: Boolean) {
        currentOnComplete(
            LigaBatchSummary(
                total = targets.size,
                updated = updatedCount,
                missingQuote = missingCount,
                failed = failedCount,
                cancelled = cancelled,
            ),
        )
    }

    Dialog(
        onDismissRequest = { finish(cancelled = phase != BatchPhase.Done) },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = modifier
                .widthIn(max = BATCH_MAX_DIALOG_WIDTH)
                .fillMaxWidth()
                .padding(24.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.liga_batch_title),
                    style = MaterialTheme.typography.headlineSmall,
                )

                val currentCard = targets.getOrNull(currentIndex)?.card
                val processedCount = (updatedCount + missingCount + failedCount).coerceAtMost(targets.size)
                val progress = if (targets.isEmpty()) 1f else processedCount.toFloat() / targets.size.toFloat()

                when (phase) {
                    BatchPhase.Loading, BatchPhase.Verifying -> {
                        if (currentCard != null) {
                            Text(
                                text = stringResource(
                                    R.string.liga_batch_progress,
                                    currentIndex + 1,
                                    targets.size,
                                    currentCard.name,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }

                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Text(
                            text = stringResource(
                                R.string.liga_batch_counts,
                                updatedCount,
                                missingCount,
                                failedCount,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        val viewportHeight by animateDpAsState(
                            targetValue = if (expanded) BATCH_EXPANDED_VIEWPORT_HEIGHT else BATCH_COMPACT_VIEWPORT_HEIGHT,
                            label = "ligaBatchViewportHeight",
                        )
                        val viewportShape = RoundedCornerShape(12.dp)
                        val viewportDescription = stringResource(R.string.web_discovery_viewport_cd)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .height(viewportHeight)
                                .clip(viewportShape)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, viewportShape)
                                .semantics { contentDescription = viewportDescription },
                        ) {
                            key(webView) {
                                AndroidView(
                                    factory = { webView },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }

                        Text(
                            text = stringResource(
                                if (phase == BatchPhase.Verifying) {
                                    R.string.liga_batch_verifying
                                } else {
                                    R.string.liga_batch_loading
                                },
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = { expanded = !expanded }) {
                                Text(
                                    stringResource(
                                        if (expanded) R.string.web_discovery_collapse else R.string.web_discovery_expand,
                                    ),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(onClick = {
                                    activeNavigation?.let { active ->
                                        abortChannel.trySend(CardAbortSignal(active.generation, CardAbortReason.Skipped))
                                    }
                                }) {
                                    Text(stringResource(R.string.liga_batch_skip))
                                }
                                TextButton(onClick = { finish(cancelled = true) }) {
                                    Text(stringResource(R.string.web_discovery_cancel))
                                }
                            }
                        }
                    }

                    BatchPhase.Done -> {
                        Text(
                            text = stringResource(R.string.liga_batch_done, updatedCount, targets.size),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        if (missingCount > 0 || failedCount > 0) {
                            Text(
                                text = stringResource(
                                    R.string.liga_batch_done_details,
                                    missingCount,
                                    failedCount,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Button(
                            onClick = { finish(cancelled = false) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.web_discovery_close))
                        }
                    }
                }
            }
        }
    }
}
