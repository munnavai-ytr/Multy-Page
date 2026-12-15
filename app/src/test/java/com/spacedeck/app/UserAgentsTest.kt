package com.spacedeck.app

import com.spacedeck.app.data.db.SpaceEntity
import com.spacedeck.app.data.db.TabEntity
import com.spacedeck.app.session.UserAgents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UserAgentsTest {
    @Test
    fun `tab desktop override wins`() {
        val space = SpaceEntity(name = "s", colorArgb = 0, iconEmoji = "x", position = 0)
        val tab = TabEntity(spaceId = 1, tabId = 1, position = 0, desktopMode = true)
        assertEquals(UserAgents.DESKTOP, UserAgents.resolve(space, tab))
    }

    @Test
    fun `space custom ua when tab is mobile`() {
        val space = SpaceEntity(
            name = "s", colorArgb = 0, iconEmoji = "x", position = 0,
            userAgent = "MyCustomUA/1.0"
        )
        val tab = TabEntity(spaceId = 1, tabId = 1, position = 0)
        assertEquals("MyCustomUA/1.0", UserAgents.resolve(space, tab))
    }

    @Test
    fun `null ua means system default`() {
        val space = SpaceEntity(name = "s", colorArgb = 0, iconEmoji = "x", position = 0)
        val tab = TabEntity(spaceId = 1, tabId = 1, position = 0)
        assertNull(UserAgents.resolve(space, tab))
    }
}
