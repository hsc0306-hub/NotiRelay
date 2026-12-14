package com.hsc.notirelay.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** 앱 대신 문자(SMS)를 직접 받는 가상 패키지 이름 */
const val SMS_PKG = "@sms"
const val SMS_LABEL = "문자 메시지 (SMS 직접 수신)"

enum class MatchMode { OR, AND }

enum class ActionType { TELEGRAM, WEBHOOK, HARU }

const val DEFAULT_TELEGRAM_TEMPLATE = "[{app}] {title}\n{text}"
const val DEFAULT_HARU_TITLE = "{text}"
const val DEFAULT_HARU_NOTE = "[{app}] {title}\n{time}"
const val HARU_ENDPOINT = "https://asia-northeast3-haru-data.cloudfunctions.net/inbox"

fun defaultTemplate(type: ActionType) = when (type) {
    ActionType.TELEGRAM -> DEFAULT_TELEGRAM_TEMPLATE
    ActionType.WEBHOOK -> DEFAULT_WEBHOOK_TEMPLATE
    ActionType.HARU -> DEFAULT_HARU_TITLE
}

const val DEFAULT_WEBHOOK_TEMPLATE =
    "{\"app\":\"{app}\",\"package\":\"{package}\",\"title\":\"{title}\",\"text\":\"{text}\",\"time\":\"{time}\",\"rule\":\"{rule}\"}"

data class AppRef(val pkg: String, val label: String) {
    fun toJson(): JSONObject = JSONObject().put("pkg", pkg).put("label", label)

    companion object {
        fun from(o: JSONObject) = AppRef(o.getString("pkg"), o.optString("label", o.getString("pkg")))
    }
}

/** days: Calendar.DAY_OF_WEEK 값 (1=일 ~ 7=토) */
data class TimeWindow(
    val enabled: Boolean = false,
    val days: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7),
    val startMin: Int = 9 * 60,
    val endMin: Int = 21 * 60,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("enabled", enabled)
        .put("days", JSONArray(days.toList()))
        .put("start", startMin)
        .put("end", endMin)

    companion object {
        fun from(o: JSONObject?): TimeWindow {
            if (o == null) return TimeWindow()
            val arr = o.optJSONArray("days") ?: JSONArray()
            return TimeWindow(
                enabled = o.optBoolean("enabled"),
                days = (0 until arr.length()).map { arr.getInt(it) }.toSet(),
                startMin = o.optInt("start", 9 * 60),
                endMin = o.optInt("end", 21 * 60),
            )
        }
    }
}

data class RuleAction(
    val id: String = UUID.randomUUID().toString(),
    val type: ActionType,
    val botToken: String = "",
    val chatId: String = "",
    val url: String = "",
    /** "Key: Value" 형식, 줄마다 하나 */
    val headers: String = "",
    val template: String = defaultTemplate(type),
    /** 하루정리: 연동 키, 메모 형식, 오늘 날짜로 넣을지 */
    val haruKey: String = "",
    val noteTemplate: String = DEFAULT_HARU_NOTE,
    val haruToday: Boolean = false,
    /** 하루정리에서 받을 곳: true면 가계부, false면 할일 */
    val haruMoney: Boolean = false,
) {
    fun summary(): String = when (type) {
        ActionType.TELEGRAM -> "텔레그램 · ${chatId.ifBlank { "Chat ID 없음" }}"
        ActionType.WEBHOOK -> "웹훅 · ${url.removePrefix("https://").removePrefix("http://").take(32).ifBlank { "URL 없음" }}"
        ActionType.HARU -> if (haruMoney) "하루정리 가계부" else "하루정리 할일" + if (haruToday) " · 오늘" else " · 기본함"
    }

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("type", type.name)
        .put("botToken", botToken).put("chatId", chatId)
        .put("url", url).put("headers", headers).put("template", template)
        .put("haruKey", haruKey).put("noteTemplate", noteTemplate).put("haruToday", haruToday).put("haruMoney", haruMoney)

    companion object {
        fun from(o: JSONObject): RuleAction {
            val type = runCatching { ActionType.valueOf(o.getString("type")) }.getOrDefault(ActionType.WEBHOOK)
            return RuleAction(
                id = o.optString("id", UUID.randomUUID().toString()),
                type = type,
                botToken = o.optString("botToken"),
                chatId = o.optString("chatId"),
                url = o.optString("url"),
                headers = o.optString("headers"),
                template = o.optString("template").ifBlank { defaultTemplate(type) },
                haruKey = o.optString("haruKey"),
                noteTemplate = o.optString("noteTemplate", DEFAULT_HARU_NOTE),
                haruToday = o.optBoolean("haruToday"),
                haruMoney = o.optBoolean("haruMoney"),
            )
        }
    }
}

data class Rule(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val enabled: Boolean = true,
    /** 비어 있으면 모든 앱 */
    val apps: List<AppRef> = emptyList(),
    val keywords: List<String> = emptyList(),
    val matchMode: MatchMode = MatchMode.OR,
    val excludes: List<String> = emptyList(),
    val window: TimeWindow = TimeWindow(),
    val actions: List<RuleAction> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("enabled", enabled)
        .put("apps", JSONArray(apps.map { it.toJson() }))
        .put("keywords", JSONArray(keywords))
        .put("matchMode", matchMode.name)
        .put("excludes", JSONArray(excludes))
        .put("window", window.toJson())
        .put("actions", JSONArray(actions.map { it.toJson() }))
        .put("createdAt", createdAt)

    companion object {
        fun from(o: JSONObject): Rule = Rule(
            id = o.getString("id"),
            name = o.optString("name"),
            enabled = o.optBoolean("enabled", true),
            apps = o.optJSONArray("apps").objects().map { AppRef.from(it) },
            keywords = o.optJSONArray("keywords").strings(),
            matchMode = runCatching { MatchMode.valueOf(o.getString("matchMode")) }.getOrDefault(MatchMode.OR),
            excludes = o.optJSONArray("excludes").strings(),
            window = TimeWindow.from(o.optJSONObject("window")),
            actions = o.optJSONArray("actions").objects().map { RuleAction.from(it) },
            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
        )
    }
}

/** 감지된 알림 하나 */
data class NotiItem(
    val id: String = UUID.randomUUID().toString(),
    val pkg: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val time: Long = System.currentTimeMillis(),
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("pkg", pkg).put("label", appLabel)
        .put("title", title).put("text", text).put("time", time)

    companion object {
        fun from(o: JSONObject) = NotiItem(
            id = o.getString("id"),
            pkg = o.getString("pkg"),
            appLabel = o.optString("label"),
            title = o.optString("title"),
            text = o.optString("text"),
            time = o.optLong("time"),
        )
    }
}

/** 규칙 실행 기록 */
data class HistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val time: Long = System.currentTimeMillis(),
    val ruleName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val target: String,
    val success: Boolean,
    val error: String = "",
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("time", time).put("rule", ruleName).put("label", appLabel)
        .put("title", title).put("text", text).put("target", target)
        .put("success", success).put("error", error)

    companion object {
        fun from(o: JSONObject) = HistoryEntry(
            id = o.getString("id"),
            time = o.optLong("time"),
            ruleName = o.optString("rule"),
            appLabel = o.optString("label"),
            title = o.optString("title"),
            text = o.optString("text"),
            target = o.optString("target"),
            success = o.optBoolean("success"),
            error = o.optString("error"),
        )
    }
}

data class AppSettings(
    val paused: Boolean = false,
    val defaultBotToken: String = "",
    val defaultChatId: String = "",
    val defaultHaruKey: String = "",
    /** 지금 재생 중인 노래를 하루정리 오늘 카드에 표시 */
    val nowPlaying: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("paused", paused).put("botToken", defaultBotToken).put("chatId", defaultChatId)
        .put("haruKey", defaultHaruKey).put("nowPlaying", nowPlaying)

    companion object {
        fun from(o: JSONObject?) = if (o == null) AppSettings() else AppSettings(
            paused = o.optBoolean("paused"),
            defaultBotToken = o.optString("botToken"),
            defaultChatId = o.optString("chatId"),
            defaultHaruKey = o.optString("haruKey"),
            nowPlaying = o.optBoolean("nowPlaying"),
        )
    }
}

fun JSONArray?.objects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

fun JSONArray?.strings(): List<String> =
    if (this == null) emptyList() else (0 until length()).map { optString(it) }.filter { it.isNotBlank() }
