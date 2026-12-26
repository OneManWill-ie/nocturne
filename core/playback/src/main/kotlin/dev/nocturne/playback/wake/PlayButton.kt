@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package dev.nocturne.playback.wake

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.media3.session.MediaButtonReceiver
import dev.nocturne.playback.PlaybackStore

/**
 * Lets a car's or headset's play button start the app when it is closed, or
 * not, as Settings has it. Android sends the button to this receiver.
 */
fun applyPlayButtonStart(context: Context) {
    val receiver = ComponentName(context, MediaButtonReceiver::class.java)
    val wanted =
        if (PlaybackStore(context).load().buttonStarts) {
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
    val packages = context.packageManager
    if (packages.getComponentEnabledSetting(receiver) != wanted) {
        packages.setComponentEnabledSetting(receiver, wanted, PackageManager.DONT_KILL_APP)
    }
}
