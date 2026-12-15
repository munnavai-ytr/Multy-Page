package com.spacedeck.app.session

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.spacedeck.app.MainActivity
import com.spacedeck.app.R
import com.spacedeck.app.data.db.SpaceEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Pinned home-screen shortcut for a Space (launcher must support it — most do). */
@Singleton
class ShortcutBridge @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun pinSpace(space: SpaceEntity) {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) return
        val shortcut = ShortcutInfoCompat.Builder(context, "space_${space.id}")
            .setShortLabel(space.name.take(12))
            .setLongLabel("SpaceDeck: ${space.name}")
            .setIcon(IconCompat.createWithResource(context, R.drawable.ic_space_shortcut))
            .setIntent(
                Intent(context, MainActivity::class.java).apply {
                    action = Intent.ACTION_VIEW
                    data = Uri.parse("spacedeck://space/${space.id}")
                }
            )
            .build()
        ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
    }
}
