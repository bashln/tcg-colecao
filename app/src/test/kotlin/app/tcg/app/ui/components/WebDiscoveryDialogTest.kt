package app.tcg.app.ui.components

import app.tcg.core.data.discovery.WebDiscoveryProbe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WebDiscoveryDialogTest {

    @Test
    fun parses_ready_payload_from_json_object() {
        val raw = """{"payload":"42.50","title":"LigaPokémon","body":"Preço médio","widget":false}"""

        val result = parseProbeSnapshot(raw) { it.toDoubleOrNull() }

        assertEquals(WebDiscoveryProbe.Ready(42.50), result)
    }

    @Test
    fun throwing_parser_does_not_crash_and_falls_back_to_challenge_check() {
        val raw = """{"payload":"bad","title":"Just a moment...","body":"","widget":false}"""

        val result = parseProbeSnapshot<Double>(raw) { error("boom") }

        assertEquals(WebDiscoveryProbe.ChallengeDetected, result)
    }

    @Test
    fun detects_challenge_from_widget_flag_when_payload_is_empty() {
        val raw = """{"payload":"","title":"LigaPokémon","body":"","widget":true}"""

        val result = parseProbeSnapshot(raw) { it.toDoubleOrNull() }

        assertEquals(WebDiscoveryProbe.ChallengeDetected, result)
    }

    @Test
    fun detects_challenge_from_title_when_payload_fails_to_parse() {
        val raw = """{"payload":"not-a-number","title":"Just a moment...","body":"","widget":false}"""

        val result = parseProbeSnapshot(raw) { it.toDoubleOrNull() }

        assertEquals(WebDiscoveryProbe.ChallengeDetected, result)
    }

    @Test
    fun returns_pending_for_null_blank_or_malformed_snapshots() {
        assertEquals(WebDiscoveryProbe.Pending, parseProbeSnapshot(null) { it })
        assertEquals(WebDiscoveryProbe.Pending, parseProbeSnapshot("null") { it })
        assertEquals(WebDiscoveryProbe.Pending, parseProbeSnapshot("   ") { it })
        assertEquals(WebDiscoveryProbe.Pending, parseProbeSnapshot("{invalid") { it })
    }

    @Test
    fun returns_pending_when_page_is_marked_stale() {
        val raw = """{"payload":"42.50","title":"LigaPokémon","body":"Preço médio","widget":false,"readyState":"complete","href":"https://www.ligapokemon.com.br/?view=cards/card","stale":true}"""

        assertEquals(WebDiscoveryProbe.Pending, parseProbeSnapshot(raw) { it.toDoubleOrNull() })
    }

    @Test
    fun returns_page_settled_when_https_page_completed_without_challenge() {
        val raw = """{"payload":"","title":"LigaPokémon","body":"Nenhuma carta encontrada","widget":false,"readyState":"complete","href":"https://www.ligapokemon.com.br/?view=cards/card","stale":false}"""

        assertEquals(WebDiscoveryProbe.PageSettled, parseProbeSnapshot(raw) { it.toDoubleOrNull() })
    }

    @Test
    fun build_probe_script_wraps_expression_and_queries_turnstile_markers() {
        val script = buildProbeScript("window.__quote")

        assertTrue(script.contains("(window.__quote)"))
        assertTrue(script.contains("challenges.cloudflare.com"))
        assertTrue(script.contains(".cf-turnstile"))
    }
}
