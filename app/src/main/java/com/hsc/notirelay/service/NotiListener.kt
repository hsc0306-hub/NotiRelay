package com.hsc.notirelay.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.hsc.notirelay.data.Store
import com.hsc.notirelay.engine.RuleEngine
import com.hsc.notirelay.model.NotiItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class NotiListener : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** 같은 알림이 업데이트되며 여러 번 올라오는 것을 막기 위한 최근 기록 */
    private val recent = LinkedHashMap<String, Long>()

    override fun onListenerConnected() {
        Store.init(applicationContext)
        Store.setConnected(true)
        watcher?.stop()
        watcher = NowPlayingWatcher(applicationContext, scope).also { it.start() }
    }

    override fun onListenerDisconnected() {
        Store.setConnected(false)
        watcher?.stop(); watcher = null
        requestRebind(ComponentName(this, NotiListener::class.java))
    }

    override fun onDestroy() {
        watcher?.stop(); watcher = null
        scope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        Store.init(applicationContext)
        if (sbn.packageName == packageName) return

        val notif = sbn.notification ?: return
        if (notif.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (notif.flags and Notification.FLAG_ONGOING_EVENT != 0) return // 음악·다운로드 등 계속 떠 있는 알림 제외

        val extras = notif.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        val now = System.currentTimeMillis()
        val key = "${sbn.packageName}|$title|$text"
        synchronized(recent) {
            recent.entries.removeAll { now - it.value > DEDUP_MS }
            if (recent.containsKey(key)) return
            recent[key] = now
        }

        val item = NotiItem(
            pkg = sbn.packageName,
            appLabel = appLabel(this, sbn.packageName),
            title = title,
            text = text,
            time = now,
        )
        Store.addNoti(item)
        scope.launch { RuleEngine.process(item) }
    }

    companion object {
        private const val DEDUP_MS = 30_000L

        /** 지금 재생 중 감시기 (설정 화면에서 켜고 끌 때 바로 반영하려고 공개) */
        @Volatile
        var watcher: NowPlayingWatcher? = null

        fun appLabel(context: Context, pkg: String): String = try {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (e: PackageManager.NameNotFoundException) {
            pkg
        }
    }
}
