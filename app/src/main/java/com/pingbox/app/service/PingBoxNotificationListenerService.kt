package com.pingbox.app.service

import android.app.Notification
import android.app.Person
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.os.BundleCompat
import com.pingbox.app.core.dispatchers.DispatcherProvider
import com.pingbox.app.domain.processor.NotificationCaptureEngine
import com.pingbox.app.domain.processor.RawChatMessage
import com.pingbox.app.domain.processor.RawNotificationSnapshot
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

/**
 * Layanan sistem untuk menangkap notifikasi masuk secara langsung dan memprosesnya di luar main thread.
 */
@AndroidEntryPoint
class PingBoxNotificationListenerService : NotificationListenerService() {

    @Inject
    lateinit var captureEngine: NotificationCaptureEngine

    @Inject
    lateinit var healthMonitor: ListenerHealthMonitor

    @Inject
    lateinit var dispatcherProvider: DispatcherProvider

    private var serviceScope: CoroutineScope? = null
    private val eventQueue = Channel<ListenerEvent>(capacity = Channel.UNLIMITED)
    private val appInfoCache = ConcurrentHashMap<String, Pair<String, Boolean>>()

    private sealed interface ListenerEvent {
        data class Posted(val snapshot: RawNotificationSnapshot) : ListenerEvent
        data class Removed(val notificationKey: String, val removedAt: Long) : ListenerEvent
    }

    override fun onCreate() {
        super.onCreate()
        val scope = CoroutineScope(SupervisorJob() + dispatcherProvider.io)
        serviceScope = scope
        scope.launch {
            for (event in eventQueue) {
                runCatching {
                    when (event) {
                        is ListenerEvent.Posted -> captureEngine.processPosted(
                            raw = event.snapshot,
                            ownPackageName = packageName
                        )
                        is ListenerEvent.Removed -> captureEngine.processRemoved(
                            notificationKey = event.notificationKey,
                            removedAtMillis = event.removedAt
                        )
                    }
                }.onFailure { error ->
                    Log.e(TAG, "Gagal memproses event notifikasi: ${error.javaClass.simpleName}")
                }
            }
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.i(TAG, "NotificationListenerService terhubung")
        healthMonitor.setServiceConnected(true)
        syncExistingActiveNotifications()
    }

    override fun onListenerDisconnected() {
        Log.w(TAG, "NotificationListenerService terputus")
        healthMonitor.setServiceConnected(false)
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val statusBarNotification = sbn ?: return
        runCatching {
            buildSnapshot(statusBarNotification)
        }.onSuccess { snapshot ->
            eventQueue.trySend(ListenerEvent.Posted(snapshot))
        }.onFailure { error ->
            Log.e(TAG, "Gagal membaca snapshot notifikasi: ${error.javaClass.simpleName}")
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val statusBarNotification = sbn ?: return
        eventQueue.trySend(
            ListenerEvent.Removed(
                notificationKey = statusBarNotification.key,
                removedAt = System.currentTimeMillis()
            )
        )
    }

    override fun onDestroy() {
        healthMonitor.setServiceConnected(false)
        eventQueue.close()
        serviceScope?.cancel()
        serviceScope = null
        super.onDestroy()
    }

    private fun syncExistingActiveNotifications() {
        serviceScope?.launch {
            runCatching {
                activeNotifications?.forEach { statusBarNotification ->
                    val snapshot = buildSnapshot(statusBarNotification)
                    eventQueue.trySend(ListenerEvent.Posted(snapshot))
                }
            }.onFailure { error ->
                Log.w(TAG, "Sinkronisasi notifikasi aktif dilewati: ${error.javaClass.simpleName}")
            }
        }
    }

    private fun buildSnapshot(sbn: StatusBarNotification): RawNotificationSnapshot {
        val notification = sbn.notification
        val extras = notification.extras ?: Bundle.EMPTY
        val packageName = sbn.packageName

        val (appName, isSystemApp) = resolveAppInfo(packageName)

        val selfPerson = BundleCompat.getParcelable(
            extras,
            Notification.EXTRA_MESSAGING_PERSON,
            Person::class.java
        )

        val historicMessages = parseMessagingBundles(
            BundleCompat.getParcelableArray(
                extras,
                Notification.EXTRA_HISTORIC_MESSAGES,
                Parcelable::class.java
            ),
            selfPerson
        )

        val currentMessages = parseMessagingBundles(
            BundleCompat.getParcelableArray(
                extras,
                Notification.EXTRA_MESSAGES,
                Parcelable::class.java
            ),
            selfPerson
        )

        val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString() }
            ?: emptyList()

        return RawNotificationSnapshot(
            appPackage = packageName,
            appName = appName,
            isSystemApp = isSystemApp,
            notificationKey = sbn.key,
            groupKey = sbn.groupKey,
            channelId = notification.channelId,
            flags = notification.flags,
            category = notification.category,
            postTime = sbn.postTime,
            title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
            titleBig = extras.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString(),
            text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
            bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString(),
            subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString(),
            conversationTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString(),
            isGroupConversation = extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false),
            textLines = textLines,
            messages = historicMessages + currentMessages,
            progressMax = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0),
            isProgressIndeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false),
            styleClassName = extras.getString(Notification.EXTRA_TEMPLATE)
        )
    }

    private fun parseMessagingBundles(
        bundles: Array<out Parcelable>?,
        selfPerson: Person?
    ): List<RawChatMessage> {
        if (bundles.isNullOrEmpty()) return emptyList()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val parsed = Notification.MessagingStyle.Message.getMessagesFromBundleArray(bundles)
            return parsed.mapNotNull { message ->
                val messageText = message.text?.toString() ?: return@mapNotNull null
                val sender = message.senderPerson
                val isSelf = sender == null || isMatchingPerson(sender, selfPerson)
                RawChatMessage(
                    senderName = sender?.name?.toString(),
                    text = messageText,
                    timestamp = message.timestamp,
                    isSelf = isSelf
                )
            }
        }

        return bundles.mapNotNull { item ->
            val bundle = item as? Bundle ?: return@mapNotNull null
            val messageText = bundle.getCharSequence("text")?.toString() ?: return@mapNotNull null
            val sender = BundleCompat.getParcelable(bundle, "sender_person", Person::class.java)
            val fallbackSenderName = sender?.name?.toString() ?: bundle.getCharSequence("sender")?.toString()
            val isSelf = (sender == null && fallbackSenderName == null) ||
                (sender != null && isMatchingPerson(sender, selfPerson))
            RawChatMessage(
                senderName = fallbackSenderName,
                text = messageText,
                timestamp = bundle.getLong("time", 0L),
                isSelf = isSelf
            )
        }
    }

    private fun isMatchingPerson(sender: Person, self: Person?): Boolean {
        if (self == null) return false
        if (!sender.key.isNullOrBlank() && sender.key == self.key) return true
        return !sender.name.isNullOrBlank() && sender.name == self.name
    }

    private fun resolveAppInfo(targetPackage: String): Pair<String, Boolean> {
        appInfoCache[targetPackage]?.let { return it }
        val pm = applicationContext.packageManager
        return try {
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(targetPackage, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(targetPackage, 0)
            }
            val label = pm.getApplicationLabel(appInfo).toString().trim().ifEmpty { targetPackage }
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            (label to isSystem).also { resolved ->
                if (appInfoCache.size >= APP_INFO_CACHE_MAX_SIZE) {
                    appInfoCache.clear()
                }
                appInfoCache[targetPackage] = resolved
            }
        } catch (_: Exception) {
            targetPackage to false
        }
    }

    private companion object {
        const val TAG = "PingBoxListener"
        const val APP_INFO_CACHE_MAX_SIZE = 512
    }
}
