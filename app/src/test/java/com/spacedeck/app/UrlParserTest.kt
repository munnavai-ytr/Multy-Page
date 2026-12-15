package com.spacedeck.app

import com.spacedeck.app.session.UrlParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlParserTest {

    @Test
    fun `https url passes through`() {
        assertEquals(
            "https://github.com/munnavai-ytr",
            UrlParser.normalize("https://github.com/munnavai-ytr")
        )
    }

    @Test
    fun `bare domain gets https`() {
        assertEquals("https://vercel.com", UrlParser.normalize("vercel.com"))
        assertEquals("https://mail.google.com", UrlParser.normalize("mail.google.com"))
    }

    @Test
    fun `http url stays http`() {
        assertEquals("http://neverssl.com", UrlParser.normalize("http://neverssl.com"))
    }

    @Test
    fun `localhost keeps localhost http`() {
        assertEquals("http://localhost:3000", UrlParser.normalize("localhost:3000"))
    }

    @Test
    fun `query with spaces becomes search`() {
        val out = UrlParser.normalize("best laptop 2026")
        assertTrue(out.startsWith("https://duckduckgo.com/?q="))
        assertTrue(out.endsWith("best+laptop+2026"))
    }

    @Test
    fun `single word becomes search`() {
        val out = UrlParser.normalize("github")
        assertTrue(out.startsWith("https://duckduckgo.com/?q="))
    }

    @Test
    fun `ip address gets https`() {
        assertEquals("https://192.168.1.1", UrlParser.normalize("192.168.1.1"))
    }

    @Test
    fun `empty becomes blank page`() {
        assertEquals("about:blank", UrlParser.normalize("  "))
    }

    @Test
    fun `internal scheme passes through`() {
        assertEquals("spacedeck://space/3", UrlParser.normalize("spacedeck://space/3"))
    }

    @Test
    fun `isUrlLike`() {
        assertTrue(UrlParser.isUrlLike("https://a.b"))
        assertTrue(UrlParser.isUrlLike("a.b/c"))
        assertTrue(UrlParser.isUrlLike("localhost:3000"))
        assertFalse(UrlParser.isUrlLike("hello world"))
        assertFalse(UrlParser.isUrlLike("github"))
    }

    @Test
    fun `security levels`() {
        assertEquals(UrlParser.SecurityLevel.SECURE, UrlParser.securityLevel("https://x.com"))
        assertEquals(UrlParser.SecurityLevel.INSECURE, UrlParser.securityLevel("http://x.com"))
        assertEquals(UrlParser.SecurityLevel.NEUTRAL, UrlParser.securityLevel("about:blank"))
    }

    @Test
    fun `hostOf extracts host`() {
        assertEquals("github.com", UrlParser.hostOf("https://github.com/munnavai-ytr"))
        assertEquals(null, UrlParser.hostOf("about:blank"))
    }
}
