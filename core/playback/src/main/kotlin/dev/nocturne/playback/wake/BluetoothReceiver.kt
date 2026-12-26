package dev.nocturne.playback.wake

import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import dev.nocturne.playback.OnConnect
import dev.nocturne.playback.PlaybackService
import dev.nocturne.playback.PlaybackStore

/** The service's cue that a Bluetooth speaker, headphones or car has just connected. */
internal const val ACTION_CONNECTED = "dev.nocturne.playback.CONNECTED"

/** Wakes the player when Bluetooth audio connects, if that is asked for in Settings. */
class BluetoothReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action != BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED) return
        when (intent.getIntExtra(BluetoothProfile.EXTRA_STATE, BluetoothProfile.STATE_DISCONNECTED)) {
            BluetoothProfile.STATE_CONNECTED -> wake(context)
            BluetoothProfile.STATE_DISCONNECTED -> CarLink.set(false)
        }
    }

    private fun wake(context: Context) {
        if (PlaybackStore(context).load().onConnect == OnConnect.Nothing) return
        val start = Intent(context, PlaybackService::class.java).setAction(ACTION_CONNECTED)
        try {
            ContextCompat.startForegroundService(context, start)
        } catch (e: IllegalStateException) {
            // Android may refuse a start from the background; the car then stays as it was.
            Log.w("Nocturne", "Not allowed to start for Bluetooth", e)
        }
    }
}
