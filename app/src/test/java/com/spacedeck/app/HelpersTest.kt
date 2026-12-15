package com.spacedeck.app

import com.spacedeck.app.session.UserscriptRunner
import com.spacedeck.app.data.db.UserscriptEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UserscriptRunnerTest {

    @Test
    fun `star matches any host`() {
        assertTrue(UserscriptRunner.hostMatches("*", "github.com"))
        assertTrue(UserscriptRunner.hostMatches("*", null))
    }

    @Test
    fun `exact host match`() {
        assertTrue(UserscriptRunner.hostMatches("github.com", "github.com"))
        assertFalse(UserscriptRunner.hostMatches("github.com", "api.github.com"))
    }

    @Test
    fun `subdomain wildcard`() {
        assertTrue(UserscriptRunner.hostMatches("*.github.com", "api.github.com"))
        assertTrue(UserscriptRunner.hostMatches("*.github.com", "github.com"))
        assertFalse(UserscriptRunner.hostMatches("*.github.com", "gitlab.com"))
    }

    @Test
    fun `null host matches nothing except star`() {
        assertFalse(UserscriptRunner.hostMatches("github.com", null))
        assertTrue(UserscriptRunner.hostMatches("*", null))
    }

    @Test
    fun `wrap keeps script inside try-catch`() {
        val script = UserscriptEntity(
            spaceId = 1, name = "test", code = "alert(1)", matchHost = "*"
        )
        val wrapped = UserscriptRunner.wrapScript(script)
        assertTrue(wrapped.contains("try{"))
        assertTrue(wrapped.contains("alert(1)"))
        assertTrue(wrapped.contains("}catch(e)"))
    }

    @Test
    fun `script name is escaped`() {
        val script = UserscriptEntity(
            spaceId = 1, name = "it's", code = "x", matchHost = "*"
        )
        val wrapped = UserscriptRunner.wrapScript(script)
        assertFalse(wrapped.contains("'it's'"))
    }
}

class DownloadBridgeTest {
    @Test
    fun `filename from content-disposition`() {
        assertEquals(
            "report.pdf",
            DownloadBridge.guessFileName(
                "https://x.com/f", "attachment; filename=\"report.pdf\"", "application/pdf"
            )
        )
    }

    @Test
    fun `filename from url last segment`() {
        assertEquals(
            "setup.exe", DownloadBridge.guessFileName("https://x.com/setup.exe", null, null)
        )
    }

    @Test
    fun `fallback name with mimetype extension`() {
        val name = DownloadBridge.guessFileName("https://x.com/", null, "application/zip")
        assertTrue(name.startsWith("download_"))
        assertTrue(name.endsWith(".zip"))
    }

    @Test
    fun `dangerous chars are stripped`() {
        assertEquals(
            "a_b",
            DownloadBridge.guessFileName("https://x.com/", "attachment; filename=\"a:b\"", null)
        )
    }
}
