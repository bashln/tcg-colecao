package app.tcg.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardImageTest {

    @Test
    fun keeps_primary_and_fallback_when_both_exist() {
        assertEquals(
            CardImageSources("https://cdn/a.webp", "https://cdn/b.jpg"),
            cardImageSources("https://cdn/a.webp", "https://cdn/b.jpg"),
        )
    }

    @Test
    fun primary_only_has_no_fallback() {
        assertEquals(
            CardImageSources("https://cdn/a.webp", null),
            cardImageSources("https://cdn/a.webp", null),
        )
    }

    @Test
    fun fallback_only_is_used_when_primary_is_missing() {
        assertEquals(
            CardImageSources(null, "https://cdn/b.jpg"),
            cardImageSources(null, "https://cdn/b.jpg"),
        )
    }

    @Test
    fun blank_and_duplicate_fallback_urls_are_ignored() {
        assertEquals(CardImageSources(null, null), cardImageSources("  ", "  "))
        assertEquals(
            CardImageSources("https://cdn/a.webp", null),
            cardImageSources("https://cdn/a.webp", "https://cdn/a.webp"),
        )
        assertNull(cardImageSources(null, null).primary)
        assertNull(cardImageSources(null, null).fallback)
    }
}
