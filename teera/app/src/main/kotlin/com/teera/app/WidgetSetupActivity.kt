package com.teera.app

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.teera.app.ui.theme.TeeraTheme

/**
 * Item 28: on adding a widget (or holding it and choosing to set it up again), the main
 * widget's look (Ali, 26 Dec: all three, the player picks) or, for the friend's widget,
 * which friend. In the café, with the game's own pieces, the real widgets to tap.
 */
class WidgetSetupActivity : ComponentActivity() {
    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Backing out leaves no widget behind (the launcher removes it).
        setResult(Activity.RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return finish()
        val friendWidget = AppWidgetManager.getInstance(this).getAppWidgetInfo(widgetId)?.provider?.className == FriendWidget::class.java.name
        val state = WidgetStore.load(this)
        setContent {
            TeeraTheme(dark = true) {
                com.teera.app.ui.WidgetSetupScreen(
                    friendWidget = friendWidget, state = state, now = System.currentTimeMillis(),
                    onLook = { look -> done { WidgetStore.setLook(this@WidgetSetupActivity, widgetId, look) } },
                    onFriend = { id -> done { WidgetStore.setFriend(this@WidgetSetupActivity, widgetId, id) } },
                )
            }
        }
    }

    private fun done(save: () -> Unit) {
        save()
        HomeWidgets.refresh(this)
        setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        finish()
    }
}
