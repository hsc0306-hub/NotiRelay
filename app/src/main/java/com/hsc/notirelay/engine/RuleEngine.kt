package com.hsc.notirelay.engine

import com.hsc.notirelay.data.Store
import com.hsc.notirelay.model.HistoryEntry
import com.hsc.notirelay.model.MatchMode
import com.hsc.notirelay.model.NotiItem
import com.hsc.notirelay.model.Rule
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object RuleEngine {

    fun matches(rule: Rule, n: NotiItem, now: Calendar = Calendar.getInstance()): Boolean {
        if (!rule.enabled) return false
        if (rule.apps.isNotEmpty() && rule.apps.none { it.pkg == n.pkg }) return false

        val content = n.title + "\n" + n.text
        val kws = rule.keywords.map { it.trim() }.filter { it.isNotEmpty() }
        if (kws.isNotEmpty()) {
            val ok = when (rule.matchMode) {
                MatchMode.OR -> kws.any { content.contains(it, ignoreCase = true) }
                MatchMode.AND -> kws.all { content.contains(it, ignoreCase = true) }
            }
            if (!ok) return false
        }
        if (rule.excludes.any { it.isNotBlank() && content.contains(it.trim(), ignoreCase = true) }) return false

        val w = rule.window
        if (w.enabled) {
            if (now.get(Calendar.DAY_OF_WEEK) !in w.days) return false
            val m = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
            val inside = if (w.startMin <= w.endMin) m in w.startMin..w.endMin
            else m >= w.startMin || m <= w.endMin // 밤을 넘기는 시간대 (예: 22:00~07:00)
            if (!inside) return false
        }
        return true
    }

    /** {app} {package} {title} {text} {time} {rule} 자리표시자를 채운다 */
    fun render(template: String, n: NotiItem, ruleName: String, jsonEscape: Boolean): String {
        fun v(s: String) = if (jsonEscape) JSONObject.quote(s).let { it.substring(1, it.length - 1) } else s
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.KOREA).format(Date(n.time))
        return template
            .replace("{app}", v(n.appLabel))
            .replace("{package}", v(n.pkg))
            .replace("{title}", v(n.title))
            .replace("{text}", v(n.text))
            .replace("{time}", v(time))
            .replace("{rule}", v(ruleName))
    }

    /** 알림 하나를 모든 규칙에 돌려 보고, 맞는 규칙의 동작을 실행한 뒤 내역에 남긴다 */
    suspend fun process(n: NotiItem) {
        if (Store.settings.value.paused) return
        processInner(n)
    }

    private suspend fun processInner(n: NotiItem): Unit = coroutineScope {
        val jobs = Store.rules.value.filter { matches(it, n) }.flatMap { rule ->
            rule.actions.map { action ->
                async {
                    val r = Sender.sendWithRetry(action, n, rule.name)
                    Store.addHistory(
                        HistoryEntry(
                            ruleName = rule.name.ifBlank { "이름 없는 규칙" },
                            appLabel = n.appLabel,
                            title = n.title,
                            text = n.text,
                            target = action.summary(),
                            success = r.ok,
                            error = if (r.ok) "" else r.message,
                        )
                    )
                }
            }
        }
        jobs.awaitAll()
        Unit
    }
}
