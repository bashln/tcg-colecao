package app.tcg.app.ui.card

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.tcg.app.R
import app.tcg.app.ui.components.WebDiscoveryDialog
import app.tcg.core.data.ligapokemon.LigaPokemonUrl
import app.tcg.core.data.ligapokemon.LigaQuote
import app.tcg.core.data.ligapokemon.LigaQuoteParser
import app.tcg.core.domain.model.Card
import app.tcg.core.domain.model.CardVariant

internal const val LIGA_QUOTE_EXPRESSION =
    "(typeof cards_editions !== 'undefined' && cards_editions) ? JSON.stringify(cards_editions) : ''"

@Composable
fun LigaPriceDialog(
    card: Card,
    variant: CardVariant,
    onDismiss: () -> Unit,
    onApply: (Double) -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val url = remember(card) { LigaPokemonUrl.buildUrl(card) }

    WebDiscoveryDialog<LigaQuote>(
        title = stringResource(R.string.detail_liga_web_title),
        url = url,
        probeExpression = LIGA_QUOTE_EXPRESSION,
        parsePayload = { LigaQuoteParser.parse(it, card.collectorNumber) },
        loadingText = stringResource(R.string.detail_liga_web_loading),
        verifyingText = stringResource(R.string.detail_liga_web_verifying),
        failedText = stringResource(R.string.detail_liga_web_failed),
        onDismiss = onDismiss,
        failureActions = {
            OpenBrowserButton(onClick = { uriHandler.openUri(url) })
        },
        resultContent = { quote ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                quote.normalMedium?.let { QuoteLine(R.string.detail_liga_web_normal, it) }
                quote.foilMedium?.let { QuoteLine(R.string.detail_liga_web_foil, it) }
                val amount = quote.mediumFor(variant)
                if (amount == null) {
                    Text(
                        text = stringResource(R.string.detail_liga_web_variant_missing),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OpenBrowserButton(onClick = { uriHandler.openUri(url) })
                } else {
                    Button(
                        onClick = {
                            onApply(amount)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.detail_liga_web_apply, money(amount)))
                    }
                }
            }
        },
    )
}

@Composable
private fun QuoteLine(labelRes: Int, amount: Double) {
    Text(
        text = stringResource(labelRes, money(amount)),
        style = MaterialTheme.typography.bodyLarge,
    )
}

@Composable
private fun OpenBrowserButton(onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.detail_liga_web_browser))
    }
}

private fun money(amount: Double): String = "%.2f".format(amount)
