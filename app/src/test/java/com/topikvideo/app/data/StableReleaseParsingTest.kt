package com.topikvideo.app.data

import com.topikvideo.app.data.update.StableReleaseFinder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StableReleaseParsingTest {

    @Test
    fun picksNewestStableByPatchZero() {
        val html = """
            <a href="/gerainych/TopikVideo/tree/v1.1.6">
            <a href="/gerainych/TopikVideo/tree/v1.3.0">
            <a href="/gerainych/TopikVideo/tree/v1.3.2">
            <include-fragment src="https://github.com/gerainych/TopikVideo/releases/expanded_assets/v1.2.0">
        """.trimIndent()
        // 1.3.0 — старшая версия с патчем 0; 1.2.0 и 1.1.6 младше.
        assertEquals("1.3.0", StableReleaseFinder.pickStableVersion(html))
    }

    @Test
    fun usesStableMarkerWhenNoPatchZero() {
        val html = """
            <a href="/gerainych/TopikVideo/tree/v2.1.4">Release 2.1.4 Stable build</a>
            <a href="/gerainych/TopikVideo/tree/v2.2.1">Release 2.2.1 Beta</a>
        """.trimIndent()
        assertEquals("2.1.4", StableReleaseFinder.pickStableVersion(html))
    }

    @Test
    fun returnsNullWhenNoStable() {
        val html = """
            <a href="/gerainych/TopikVideo/tree/v3.4.2">Beta</a>
            <a href="/gerainych/TopikVideo/tree/v3.5.1">Beta</a>
        """.trimIndent()
        assertNull(StableReleaseFinder.pickStableVersion(html))
    }
}
