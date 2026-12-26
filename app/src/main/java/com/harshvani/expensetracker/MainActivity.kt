package com.harshvani.expensetracker

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.harshvani.expensetracker.ui.App
import com.harshvani.expensetracker.ui.ExpenseTrackerTheme
import com.harshvani.expensetracker.ui.ThemeChoice

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        // Android 12 and later remember the theme of each app themselves.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            ThemeChoice.current(newBase).configuration()?.let(::applyOverrideConfiguration)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Asked again whenever the theme changes. By default this asks the window, which on Android 8 still
        // reports the old theme at that moment.
        val isDark = { _: Resources ->
            resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT, isDark),
            navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM, isDark),
        )
        AppLock.hideInRecents(this)
        setContent {
            ExpenseTrackerTheme { App() }
        }
    }

    private companion object {
        // The defaults of enableEdgeToEdge, which it doesn't make public.
        val LIGHT_SCRIM = Color.argb(0xE6, 0xFF, 0xFF, 0xFF)
        val DARK_SCRIM = Color.argb(0x80, 0x1B, 0x1B, 0x1B)
    }
}
