package app.tcg.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import app.tcg.core.domain.model.Card
import coil.compose.AsyncImage

internal data class CardImageSources(val primary: String?, val fallback: String?)

internal fun cardImageSources(imageUrl: String?, fallbackImageUrl: String?): CardImageSources {
    val primary = imageUrl?.takeIf { it.isNotBlank() }
    val fallback = fallbackImageUrl?.takeIf { it.isNotBlank() && it != primary }
    return CardImageSources(primary, fallback)
}

@Composable
fun CardImage(
    card: Card,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
) {
    val sources = cardImageSources(card.imageUrl, card.fallbackImageUrl)
    var useFallback by remember(sources.primary, sources.fallback) {
        mutableStateOf(sources.primary == null && sources.fallback != null)
    }
    AsyncImage(
        model = if (useFallback) sources.fallback else sources.primary,
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier,
        onError = {
            if (!useFallback && sources.fallback != null) useFallback = true
        },
    )
}
