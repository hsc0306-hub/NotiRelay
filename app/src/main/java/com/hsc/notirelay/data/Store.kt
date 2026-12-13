package com.hsc.notirelay.data

import android.content.Context
import android.content.SharedPreferences
import com.hsc.notirelay.model.AppSettings
import com.hsc.notirelay.model.HistoryEntry
import com.hsc.notirelay.model.NotiItem
import com.hsc.notirelay.model.Rule
import com.hsc.notirelay.model.SMS_LABEL
import com.hsc.notirelay.model.SMS_PKG
import com.hsc.notirelay.model.objects
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * 앱 전체 저장소. 규칙·받은 알림·실행 내역·설정을 SharedPreferences(JSON)에 저장하고
 * StateFlow로 화면에 바로 반영한다. 알림 감지 서비스와 화면이 같은 프로세스라 그대로 공유된다.
 */
object Store {
    private const val MAX_NOTIS = 200
    private const val MAX_HISTORY = 500

    private lateinit var prefs: SharedPreferences

    private val _rules = MutableStateFlow<List<Rule>>(emptyList())
    private val _notis = MutableStateFlow<List<NotiItem>>(emptyList())
    private val _history = MutableStateFlow<List<HistoryEntry>>(emptyList())
    private val _settings = MutableStateFlow(AppSettings())
    private val _connected = MutableStateFlow(false)
    private val _lastNotiAt = MutableStateFlow(0L)

    val rules: StateFlow<List<Rule>> = _rules
    val notis: StateFlow<List<NotiItem>> = _notis
    val history: StateFlow<List<HistoryEntry>> = _history
    val settings: StateFlow<AppSettings> = _settings
    val listenerConnected: StateFlow<Boolean> = _connected
    val lastNotiAt: StateFlow<Long> = _lastNotiAt

    @Synchronized
    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences("notirelay", Context.MODE_PRIVATE)
        _rules.value = readArray("rules").objects().mapNotNull { runCatching { Rule.from(it) }.getOrNull() }
        _notis.value = readArray("notis").objects().mapNotNull { runCatching { NotiItem.from(it) }.getOrNull() }
        _history.value = readArray("history").objects().mapNotNull { runCatching { HistoryEntry.from(it) }.getOrNull() }
        _settings.value = AppSettings.from(prefs.getString("settings", null)?.let { runCatching { JSONObject(it) }.getOrNull() })
        _lastNotiAt.value = prefs.getLong("lastNotiAt", 0L)
    }

    private fun readArray(key: String): JSONArray =
        prefs.getString(key, null)?.let { runCatching { JSONArray(it) }.getOrNull() } ?: JSONArray()

    private fun write(key: String, arr: JSONArray) = prefs.edit().putString(key, arr.toString()).apply()

    // ---------- 규칙 ----------
    @Synchronized
    fun upsertRule(rule: Rule) {
        val list = _rules.value.toMutableList()
        val idx = list.indexOfFirst { it.id == rule.id }
        if (idx >= 0) list[idx] = rule else list.add(0, rule)
        _rules.value = list
        write("rules", JSONArray(list.map { it.toJson() }))
    }

    @Synchronized
    fun deleteRule(id: String) {
        _rules.value = _rules.value.filterNot { it.id == id }
        write("rules", JSONArray(_rules.value.map { it.toJson() }))
    }

    fun setRuleEnabled(id: String, enabled: Boolean) {
        _rules.value.firstOrNull { it.id == id }?.let { upsertRule(it.copy(enabled = enabled)) }
    }

    // ---------- 받은 알림 ----------
    @Synchronized
    fun addNoti(item: NotiItem) {
        _notis.value = (listOf(item) + _notis.value).take(MAX_NOTIS)
        write("notis", JSONArray(_notis.value.map { it.toJson() }))
        _lastNotiAt.value = item.time
        prefs.edit().putLong("lastNotiAt", item.time).apply()
    }

    @Synchronized
    fun clearNotis() {
        _notis.value = emptyList()
        write("notis", JSONArray())
    }

    fun addSamples() {
        val now = System.currentTimeMillis()
        listOf(
            NotiItem(pkg = "com.kakaobank.channel", appLabel = "카카오뱅크", title = "입출금 알림",
                text = "김*원님에게 50,000원이 입금되었습니다. 잔액 1,250,000원", time = now - 11 * 60_000),
            NotiItem(pkg = "com.shcard.smartpay", appLabel = "신한카드", title = "신한카드(1*2*)",
                text = "[신한카드] 09/19 14:20 일시불 38,500원 스타벅스 승인", time = now - 31 * 60_000),
            NotiItem(pkg = SMS_PKG, appLabel = SMS_LABEL, title = "1588-1234",
                text = "[본인확인] 인증번호 [849201]를 입력해주세요.", time = now - 46 * 60_000),
            NotiItem(pkg = "com.coupang.mobile", appLabel = "쿠팡", title = "배송 알림",
                text = "주문하신 상품이 문 앞으로 배송 완료되었습니다.", time = now - 2 * 3_600_000),
            NotiItem(pkg = "com.sampleapp.delivery", appLabel = "배달 앱", title = "주문 접수",
                text = "주문이 접수되었습니다! 약 35분 후 도착 예정입니다.", time = now - 5 * 3_600_000),
        ).reversed().forEach { addNoti(it) }
    }

    // ---------- 실행 내역 ----------
    @Synchronized
    fun addHistory(entry: HistoryEntry) {
        _history.value = (listOf(entry) + _history.value).take(MAX_HISTORY)
        write("history", JSONArray(_history.value.map { it.toJson() }))
    }

    @Synchronized
    fun clearHistory() {
        _history.value = emptyList()
        write("history", JSONArray())
    }

    // ---------- 설정 ----------
    @Synchronized
    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        _settings.value = transform(_settings.value)
        prefs.edit().putString("settings", _settings.value.toJson().toString()).apply()
    }

    fun setConnected(connected: Boolean) {
        _connected.value = connected
    }
}
