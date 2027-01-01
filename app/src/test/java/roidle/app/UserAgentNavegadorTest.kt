package roidle.app

import org.junit.Assert.assertEquals
import org.junit.Test

class UserAgentNavegadorTest {
    @Test
    fun eliminaMarcadoresWebView() {
        val original = "Mozilla/5.0 (Linux; Android 14; Pixel) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/120.0.0.0 Mobile Safari/537.36"
        val esperado = "Mozilla/5.0 (Linux; Android 14; Pixel) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
        assertEquals(esperado, normalizarUserAgentWebView(original))
    }

    @Test
    fun eliminaMarcadorWv() {
        val original = "Mozilla/5.0 (Linux; Android 14; Pixel; wv) AppleWebKit/537.36 Chrome/120.0.0.0 Mobile Safari/537.36"
        val esperado = "Mozilla/5.0 (Linux; Android 14; Pixel) AppleWebKit/537.36 Chrome/120.0.0.0 Mobile Safari/537.36"
        assertEquals(esperado, normalizarUserAgentWebView(original))
    }

    @Test
    fun conservaAgenteSinMarcadores() {
        val original = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/120.0.0.0 Safari/537.36"
        assertEquals(original, normalizarUserAgentWebView(original))
    }
}
