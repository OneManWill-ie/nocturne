@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package dev.nocturne.playback.wake

import android.os.Bundle
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList

/**
 * Media3 redraws the notification by itself once a cover has loaded, and that
 * takes a paused player out of the foreground without asking the service.
 * While a car is connected the redraw goes through [redraw] instead, which asks.
 */
internal class CarNotifications(
    private val usual: MediaNotification.Provider,
    private val redraw: () -> Unit,
) : MediaNotification.Provider {
    override fun createNotification(
        mediaSession: MediaSession,
        customLayout: ImmutableList<CommandButton>,
        actionFactory: MediaNotification.ActionFactory,
        onNotificationChangedCallback: MediaNotification.Provider.Callback,
    ): MediaNotification =
        usual.createNotification(mediaSession, customLayout, actionFactory) { late ->
            if (CarLink.connected) redraw() else onNotificationChangedCallback.onNotificationChanged(late)
        }

    override fun handleCustomCommand(
        session: MediaSession,
        action: String,
        extras: Bundle,
    ): Boolean = usual.handleCustomCommand(session, action, extras)
}
