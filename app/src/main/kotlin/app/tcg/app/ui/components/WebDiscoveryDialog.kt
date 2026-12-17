package app.tcg.app.ui.components

import android.annotation.SuppressLint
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
import app.tcg.core.data.discovery.AntiBotDetector
import app.tcg.core.data.discovery.WebDiscoveryPhase
import app.tcg.core.data.discovery.WebDiscoveryProbe
import app.tcg.core.data.discovery.awaitWebDiscovery
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

private val COMPACT_VIEWPORT_HEIGHT = 168.dp
private val EXPANDED_VIEWPORT_HEIGHT = 420.dp
private val MAX_DIALOG_WIDTH = 560.dp

private sealed interface DiscoveryState<out T : Any> {
    data object Loading : DiscoveryState<Nothing>
    data object Verifying : DiscoveryState<Nothing>
    data class Ready<T : Any>(val value: T) : DiscoveryState<T>
    data object Failed : DiscoveryState<Nothing>
}

internal class WebViewAliveFlag(var value: Boolean = true)

internal const val STALE_PAGE_SCRIPT =
    "window.__tcgStale = true; try { delete window.cards_editions; } catch (e) { window.cards_editions = undefined; } 'ok';"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun <T : Any> WebDiscoveryDialog(
    title: String,
    url: String,
    probeExpression: String,
    parsePayload: (String) -> T?,
    loadingText: String,
    verifyingText: String,
    failedText: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    failureActions: @Composable () -> Unit = {},
    resultContent: @Composable (T) -> Unit,
) {
    val context = LocalContext.current
    var attempt by remember(url) { mutableIntStateOf(0) }
    var expanded by remember(url) { mutableStateOf(false) }
    var state by remember(url, attempt) { mutableStateOf<DiscoveryState<T>>(DiscoveryState.Loading) }
    var transportFailed by remember(url, attempt) { mutableStateOf(false) }
    val alive = remember(url, attempt) { WebViewAliveFlag(true) }
    val currentParsePayload by rememberUpdatedState(parsePayload)
    val currentProbeScript by rememberUpdatedState(remember(probeExpression) { buildProbeScript(probeExpression) })

    val webView = remember(url, attempt) {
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

                override fun onReceivedError(
                    view: WebView,
                    request: WebResourceRequest,
                    error: WebResourceError,
                ) {
                    if (alive.value && request.isForMainFrame && state !is DiscoveryState.Ready) {
                        view.stopLoading()
                        view.onPause()
                        transportFailed = true
                        state = DiscoveryState.Failed
                    }
                }
            }
            loadUrl(url)
        }
    }

    DisposableEffect(webView) {
        onDispose {
            alive.value = false
            webView.stopLoading()
            webView.onPause()
            // AndroidView detaches the WebView after this effect runs; destroying while attached leaks it.
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.destroy()
        }
    }

    LaunchedEffect(webView, transportFailed) {
        if (transportFailed || state is DiscoveryState.Ready) return@LaunchedEffect
        val value = awaitWebDiscovery(
            onPhase = { phase ->
                when (phase) {
                    WebDiscoveryPhase.LOADING -> state = DiscoveryState.Loading
                    WebDiscoveryPhase.VERIFYING -> state = DiscoveryState.Verifying
                    WebDiscoveryPhase.TIMED_OUT -> Unit
                }
            },
        ) {
            probeWebView(webView, currentProbeScript, alive, currentParsePayload)
        }
        webView.stopLoading()
        webView.onPause()
        if (value != null) {
            CookieManager.getInstance().flush()
            state = DiscoveryState.Ready(value)
        } else {
            state = DiscoveryState.Failed
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = modifier
                .widthIn(max = MAX_DIALOG_WIDTH)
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
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                )

                when (val current = state) {
                    DiscoveryState.Loading, DiscoveryState.Verifying -> {
                        val viewportHeight by animateDpAsState(
                            targetValue = if (expanded) EXPANDED_VIEWPORT_HEIGHT else COMPACT_VIEWPORT_HEIGHT,
                            label = "webDiscoveryViewportHeight",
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

                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

                        Text(
                            text = if (current is DiscoveryState.Verifying) verifyingText else loadingText,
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
                            TextButton(onClick = onDismiss) {
                                Text(stringResource(R.string.web_discovery_cancel))
                            }
                        }
                    }

                    is DiscoveryState.Ready -> {
                        resultContent(current.value)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(onClick = onDismiss) {
                                Text(stringResource(R.string.web_discovery_close))
                            }
                        }
                    }

                    DiscoveryState.Failed -> {
                        Text(
                            text = failedText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                        Button(
                            onClick = { attempt += 1 },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.web_discovery_retry))
                        }
                        failureActions()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(onClick = onDismiss) {
                                Text(stringResource(R.string.web_discovery_cancel))
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun buildProbeScript(probeExpression: String): String =
    """
    (function() {
      if (window.__tcgStale === true) {
        return { payload: '', title: '', body: '', widget: false, readyState: 'loading', href: '', stale: true };
      }
      var p = '';
      try {
        var raw = ($probeExpression);
        p = raw == null ? '' : String(raw);
      } catch (e) {
        p = '';
      }
      return {
        payload: p,
        title: document.title || '',
        body: (document.body && document.body.innerText) ? document.body.innerText.slice(0, 600) : '',
        widget: Boolean(document.querySelector('iframe[src*="challenges.cloudflare.com"], .cf-turnstile, #challenge-running, #cf-challenge-running')),
        readyState: document.readyState || '',
        href: (window.location && window.location.href) ? String(window.location.href) : '',
        stale: false
      };
    })()
    """.trimIndent()

internal fun <T : Any> parseProbeSnapshot(
    raw: String?,
    parsePayload: (String) -> T?,
): WebDiscoveryProbe<T> {
    if (raw.isNullOrBlank() || raw == "null") return WebDiscoveryProbe.Pending
    val obj = runCatching { Json.parseToJsonElement(raw) }.getOrNull() as? JsonObject
        ?: return WebDiscoveryProbe.Pending

    if ((obj["stale"] as? JsonPrimitive)?.booleanOrNull == true) {
        return WebDiscoveryProbe.Pending
    }

    val payload = (obj["payload"] as? JsonPrimitive)?.contentOrNull.orEmpty()
    if (payload.isNotBlank()) {
        runCatching { parsePayload(payload) }.getOrNull()?.let { return WebDiscoveryProbe.Ready(it) }
    }

    val title = (obj["title"] as? JsonPrimitive)?.contentOrNull
    val body = (obj["body"] as? JsonPrimitive)?.contentOrNull
    val widget = (obj["widget"] as? JsonPrimitive)?.booleanOrNull == true
    if (AntiBotDetector.isChallenge(title, body, widget)) {
        return WebDiscoveryProbe.ChallengeDetected
    }

    val readyState = (obj["readyState"] as? JsonPrimitive)?.contentOrNull
    val href = (obj["href"] as? JsonPrimitive)?.contentOrNull.orEmpty()
    return if (readyState == "complete" && !body.isNullOrBlank() && href.startsWith("https://")) {
        WebDiscoveryProbe.PageSettled
    } else {
        WebDiscoveryProbe.Pending
    }
}

internal suspend fun markWebViewStale(
    webView: WebView,
    alive: WebViewAliveFlag,
) = suspendCancellableCoroutine<Unit> { continuation ->
    if (!alive.value) {
        if (continuation.isActive) continuation.resume(Unit)
        return@suspendCancellableCoroutine
    }
    try {
        webView.evaluateJavascript(STALE_PAGE_SCRIPT) {
            if (continuation.isActive) continuation.resume(Unit)
        }
    } catch (_: IllegalStateException) {
        if (continuation.isActive) continuation.resume(Unit)
    }
}

internal suspend fun <T : Any> probeWebView(
    webView: WebView,
    probeScript: String,
    alive: WebViewAliveFlag,
    parsePayload: (String) -> T?,
): WebDiscoveryProbe<T> = suspendCancellableCoroutine { continuation ->
    if (!alive.value) {
        continuation.resume(WebDiscoveryProbe.Pending)
        return@suspendCancellableCoroutine
    }
    try {
        webView.evaluateJavascript(probeScript) { raw ->
            if (alive.value && continuation.isActive) {
                continuation.resume(parseProbeSnapshot(raw, parsePayload))
            }
        }
    } catch (_: IllegalStateException) {
        if (continuation.isActive) continuation.resume(WebDiscoveryProbe.Pending)
    }
}
