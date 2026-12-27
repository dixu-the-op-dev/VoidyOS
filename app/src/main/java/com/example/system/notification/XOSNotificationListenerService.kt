package com.example.system.notification

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class XOSNotification(
    val key: String,
    val packageName: String,
    val title: String,
    val text: String,
    val postTime: Long,
    val isOngoing: Boolean
)

data class MediaPlaybackInfo(
    val isPlaying: Boolean = false,
    val trackTitle: String = "No Media Playing",
    val artistName: String = "XOS Sound",
    val packageName: String = ""
)

class XOSNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
        refreshActiveNotifications()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _isConnected.value = false
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        refreshActiveNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        refreshActiveNotifications()
    }

    private fun refreshActiveNotifications() {
        try {
            val active = activeNotifications ?: return
            val list = mutableListOf<XOSNotification>()
            var foundMedia = false

            for (sbn in active) {
                val extras = sbn.notification.extras
                val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
                val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""

                if (title.isNotEmpty() || text.isNotEmpty()) {
                    list.add(
                        XOSNotification(
                            key = sbn.key,
                            packageName = sbn.packageName,
                            title = title,
                            text = text,
                            postTime = sbn.postTime,
                            isOngoing = sbn.isOngoing
                        )
                    )
                }

                // Check for media session
                if (!foundMedia && sbn.notification.category == Notification.CATEGORY_TRANSPORT) {
                    _mediaState.value = MediaPlaybackInfo(
                        isPlaying = true,
                        trackTitle = title.ifEmpty { "Playing Audio" },
                        artistName = text.ifEmpty { sbn.packageName },
                        packageName = sbn.packageName
                    )
                    foundMedia = true
                }
            }

            _notifications.value = list
            if (!foundMedia) {
                _mediaState.value = MediaPlaybackInfo()
            }
        } catch (_: Exception) {
            // Service not bound or security restricted
        }
    }

    companion object {
        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _notifications = MutableStateFlow<List<XOSNotification>>(emptyList())
        val notifications: StateFlow<List<XOSNotification>> = _notifications.asStateFlow()

        private val _mediaState = MutableStateFlow(MediaPlaybackInfo())
        val mediaState: StateFlow<MediaPlaybackInfo> = _mediaState.asStateFlow()
    }
}
