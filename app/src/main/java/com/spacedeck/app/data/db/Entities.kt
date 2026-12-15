package com.spacedeck.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A fully isolated browser profile. */
@Entity(tableName = "spaces")
data class SpaceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorArgb: Long,          // stored as ARGB long
    val iconEmoji: String,        // emoji/letter used on the tile
    val position: Int,            // order in the home grid
    val userAgent: String? = null,        // null = default (mobile)
    val desktopModeDefault: Boolean = false,
    val blockScreenshots: Boolean = false,
    val requireLock: Boolean = false,
    val extraHeadersJson: String? = null,   // {"Header-Name":"value"}
    val proxyHost: String? = null,
    val proxyPort: Int? = null,
    val proxyScheme: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "tabs", primaryKeys = ["spaceId", "tabId"])
data class TabEntity(
    val spaceId: Long,
    val tabId: Long,              // unique within a space
    val title: String = "",
    val url: String = "about:blank",
    val position: Int,
    val isPinned: Boolean = false,          // pinned = quick-launch tile
    val desktopMode: Boolean = false,       // per-tab UA toggle
    val stateBlob: ByteArray? = null,      // WebView.saveState bundle bytes
    val thumbnailPath: String? = null,
    val lastActiveAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val spaceId: Long,
    val title: String,
    val url: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val spaceId: Long,
    val title: String,
    val url: String,
    val visitedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "userscripts")
data class UserscriptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val spaceId: Long,
    val name: String,
    val code: String,
    val matchHost: String = "*",        // host glob or *
    val runAt: String = "document-end",  // document-start | document-end
    val enabled: Boolean = true
)
