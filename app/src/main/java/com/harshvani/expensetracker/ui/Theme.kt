package com.harshvani.expensetracker.ui

import android.app.Activity
import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit

enum class ThemeChoice(val label: String) {
    PHONE("Same as phone"),
    LIGHT("Light"),
    DARK("Dark");

    /** The setting that makes an activity use this theme, or null to leave it to the phone. */
    fun configuration(): Configuration? = when (this) {
        PHONE -> null
        LIGHT -> Configuration().apply { uiMode = Configuration.UI_MODE_NIGHT_NO }
        DARK -> Configuration().apply { uiMode = Configuration.UI_MODE_NIGHT_YES }
    }

    fun applyTo(activity: Activity) {
        preferences(activity).edit { putString(KEY, name) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Restarts the activity if needed, and gives Android's launch screen the same theme.
            activity.getSystemService(UiModeManager::class.java).setApplicationNightMode(
                when (this) {
                    PHONE -> UiModeManager.MODE_NIGHT_AUTO
                    LIGHT -> UiModeManager.MODE_NIGHT_NO
                    DARK -> UiModeManager.MODE_NIGHT_YES
                },
            )
        } else {
            activity.recreate()
        }
    }

    companion object {
        private const val KEY = "theme"

        private fun preferences(context: Context) = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

        fun current(context: Context): ThemeChoice =
            preferences(context).getString(KEY, null)?.let(::valueOf) ?: PHONE
    }
}

@Composable
fun ExpenseTrackerTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && dark -> dynamicDarkColorScheme(context)
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = colors, content = content)
}