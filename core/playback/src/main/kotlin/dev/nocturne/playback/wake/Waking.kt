@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package dev.nocturne.playback.wake

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.pm.ServiceInfo
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.media3.common.Player
import androidx.media3.session.DefaultMediaNotificationProvider
import kotlinx.coroutines.delay
import androidx.media3.session.R as SessionR

private const val LOOKS = 40
private const val LOOK_MS = 250L

/** A car takes a moment after connecting before it lets the start of a song be heard. */
private const val SETTLE_MS = 1_000L

/**
 * A service started from outside the app has a few seconds to show a notice.
 * This one stands in until the player's own takes its place, under the same number.
 */
internal fun holdForeground(service: Service) {
    val channel = DefaultMediaNotificationProvider.DEFAULT_CHANNEL_ID
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val name = service.getString(SessionR.string.default_notification_channel_name)
        service.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(channel, name, NotificationManager.IMPORTANCE_LOW))
    }
    val notice =
        NotificationCompat.Builder(service, channel)
            .setSmallIcon(SessionR.drawable.media3_notification_small_icon)
            .setContentTitle("Nocturne")
            .build()
    ServiceCompat.startForeground(
        service,
        DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID,
        notice,
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0,
    )
}

/** Whether sound sent to a device of this [type] goes over Bluetooth. */
internal fun isBluetoothOutput(type: Int): Boolean =
    type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
        type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
        type == AudioDeviceInfo.TYPE_BLE_SPEAKER

/** Plays once sound has somewhere to go, so it never starts out of the phone itself. */
internal suspend fun playOnceHeard(
    context: Context,
    player: Player,
) {
    val audio = context.getSystemService(AudioManager::class.java)
    repeat(LOOKS) {
        if (audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { isBluetoothOutput(it.type) }) {
            delay(SETTLE_MS)
            if (CarLink.connected) player.play()
            return
        }
        delay(LOOK_MS)
    }
}
