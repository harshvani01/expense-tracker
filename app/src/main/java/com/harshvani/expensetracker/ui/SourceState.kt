package com.harshvani.expensetracker.ui

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.harshvani.expensetracker.Access
import com.harshvani.expensetracker.notifications.NotificationAccess
import com.harshvani.expensetracker.payments.Source
import com.harshvani.expensetracker.sms.SmsAccess

/** A place the app looks for payments: whether the user wants it to, and whether Android allows it. */
class SourceState(
    val source: Source,
    private val activity: Activity,
    access: MutableState<Access>,
    private val isGranted: () -> Boolean,
    /** Asks Android for access. */
    val request: () -> Unit,
) {
    var isOn by mutableStateOf(source.isOn(activity))
        private set
    var access by access
        private set

    val isActive get() = isOn && access == Access.GRANTED
    val needsAccess get() = isOn && access != Access.GRANTED

    fun turn(on: Boolean) {
        source.turn(on, activity)
        isOn = on
    }

    /** Notices changes the user made in Android's settings. */
    fun refresh() {
        if (isGranted()) access = Access.GRANTED else if (access == Access.GRANTED) access = Access.NOT_ASKED
    }
}

@Composable
fun rememberSmsState(activity: Activity): SourceState {
    val isGranted = { SmsAccess.isGranted(activity) }
    val access = rememberAccess(isGranted)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        access.value = SmsAccess.afterRequest(activity)
    }
    return remember { SourceState(Source.SMS, activity, access, isGranted) { launcher.launch(SmsAccess.PERMISSIONS) } }
}

@Composable
fun rememberNotificationState(activity: Activity): SourceState {
    val isGranted = { NotificationAccess.isGranted(activity) }
    val access = rememberAccess(isGranted)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        access.value = NotificationAccess.afterRequest(activity)
    }
    return remember {
        SourceState(Source.NOTIFICATIONS, activity, access, isGranted) {
            NotificationAccess.request(activity) { launcher.launch(it) }
        }
    }
}

@Composable
private fun rememberAccess(isGranted: () -> Boolean): MutableState<Access> =
    rememberSaveable { mutableStateOf(if (isGranted()) Access.GRANTED else Access.NOT_ASKED) }
