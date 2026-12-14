package com.hsc.notirelay.engine

import com.hsc.notirelay.model.ActionType
import com.hsc.notirelay.model.HARU_ENDPOINT
import com.hsc.notirelay.model.NotiItem
import com.hsc.notirelay.model.RuleAction
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object Sender {
    data class Result(val ok: Boolean, val message: String)

    suspend fun sendWithRetry(action: RuleAction, n: NotiItem, ruleName: String, tries: Int = 3): Result {
        var last = Result(false, "")
        repeat(tries) { attempt ->
            last = send(action, n, ruleName)
            if (last.ok) return last
            delay(2_000L * (attempt + 1)) // 2초, 4초 후 재시도
        }
        return last
    }

    fun send(action: RuleAction, n: NotiItem, ruleName: String): Result = try {
        when (action.type) {
            ActionType.TELEGRAM -> {
                val text = RuleEngine.render(action.template, n, ruleName, jsonEscape = false)
                telegram(action.botToken, action.chatId, text)
            }
            ActionType.WEBHOOK -> {
                val body = RuleEngine.render(action.template, n, ruleName, jsonEscape = true)
                webhook(action.url, action.headers, body)
            }
            ActionType.HARU -> haru(action, n, ruleName)
        }
    } catch (e: Exception) {
        Result(false, e.message ?: e.javaClass.simpleName)
    }

    fun telegram(token: String, chatId: String, text: String): Result {
        if (token.isBlank() || chatId.isBlank()) return Result(false, "봇 토큰 또는 Chat ID가 비어 있어요")
        val body = "chat_id=" + enc(chatId.trim()) + "&text=" + enc(text.take(4000))
        val (code, resp) = http(
            "https://api.telegram.org/bot${token.trim()}/sendMessage",
            body, "application/x-www-form-urlencoded; charset=utf-8", emptyMap()
        )
        val ok = code in 200..299 && runCatching { JSONObject(resp).optBoolean("ok") }.getOrDefault(false)
        return if (ok) Result(true, "전송됨")
        else Result(false, "텔레그램 오류 $code: " + runCatching { JSONObject(resp).optString("description") }.getOrDefault(resp).take(200))
    }

    fun webhook(url: String, headers: String, body: String): Result {
        if (url.isBlank()) return Result(false, "웹훅 URL이 비어 있어요")
        val headerMap = headers.lines().mapNotNull { line ->
            val i = line.indexOf(':')
            if (i <= 0) null else line.substring(0, i).trim() to line.substring(i + 1).trim()
        }.toMap()
        val (code, resp) = http(url.trim(), body, "application/json; charset=utf-8", headerMap)
        return if (code in 200..299) Result(true, "HTTP $code")
        else Result(false, "HTTP $code ${resp.take(200)}")
    }

    /** 하루정리 서버 함수(inbox)로 할일 보내기 */
    fun haru(action: RuleAction, n: NotiItem, ruleName: String): Result {
        if (action.haruKey.isBlank()) return Result(false, "하루정리 연동 키가 비어 있어요")
        if (action.haruMoney) {
            val body = JSONObject()
                .put("key", action.haruKey.trim())
                .put("to", "money")
                .put("text", n.text.take(2000))
                .put("sender", n.title.take(60))
                .put("src", "NotiRelay")
            val (code, resp) = http(HARU_ENDPOINT, body.toString(), "application/json; charset=utf-8", emptyMap())
            val json = runCatching { JSONObject(resp) }.getOrNull()
            return if (code in 200..299) Result(true, json?.optString("summary")?.ifBlank { null } ?: "가계부에 기록됨")
            else Result(false, "가계부 오류 $code: " + (json?.optString("error")?.ifBlank { null } ?: resp).take(200))
        }
        val title = RuleEngine.render(action.template, n, ruleName, jsonEscape = false).trim()
            .ifBlank { n.title.ifBlank { n.appLabel } }
        val body = JSONObject()
            .put("key", action.haruKey.trim())
            .put("title", title.take(300))
            .put("note", RuleEngine.render(action.noteTemplate, n, ruleName, jsonEscape = false).take(5000))
            .put("list", "inbox")
            .put("src", "NotiRelay")
        if (action.haruToday) body.put("date", "today")
        val (code, resp) = http(HARU_ENDPOINT, body.toString(), "application/json; charset=utf-8", emptyMap())
        return if (code in 200..299) Result(true, "하루정리에 추가됨")
        else Result(false, "하루정리 오류 $code: " + runCatching { JSONObject(resp).optString("error") }.getOrDefault(resp).ifBlank { resp }.take(200))
    }

    /** 지금 재생 중인 노래를 하루정리로 보내기 */
    fun nowPlaying(key: String, title: String, artist: String, app: String, playing: Boolean): Result = try {
        val body = JSONObject().put("key", key.trim()).put("to", "np")
            .put("title", title.take(120)).put("artist", artist.take(120)).put("app", app.take(60)).put("playing", playing)
        val (code, resp) = http(HARU_ENDPOINT, body.toString(), "application/json; charset=utf-8", emptyMap())
        if (code in 200..299) Result(true, "전송됨") else Result(false, "HTTP $code ${resp.take(200)}")
    } catch (e: Exception) {
        Result(false, e.message ?: e.javaClass.simpleName)
    }

    /** 봇에게 최근 말을 건 대화방의 Chat ID 목록 (id to 이름) */
    fun telegramChats(token: String): List<Pair<String, String>> {
        val conn = URL("https://api.telegram.org/bot${token.trim()}/getUpdates").openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 10_000
        val text = conn.inputStream.bufferedReader().use { it.readText() }
        val result = JSONObject(text).optJSONArray("result") ?: return emptyList()
        val out = LinkedHashMap<String, String>()
        for (i in 0 until result.length()) {
            val u = result.getJSONObject(i)
            val msg = u.optJSONObject("message") ?: u.optJSONObject("channel_post") ?: u.optJSONObject("my_chat_member") ?: continue
            val chat = msg.optJSONObject("chat") ?: continue
            val id = chat.opt("id")?.toString() ?: continue
            val name = chat.optString("title").ifBlank {
                listOf(chat.optString("first_name"), chat.optString("last_name")).filter { it.isNotBlank() }.joinToString(" ")
            }.ifBlank { chat.optString("username") }
            out[id] = name
        }
        return out.map { it.key to it.value }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun http(url: String, body: String, contentType: String, headers: Map<String, String>): Pair<Int, String> {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", contentType)
            headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val resp = stream?.bufferedReader()?.use { it.readText() } ?: ""
            return code to resp
        } finally {
            conn.disconnect()
        }
    }
}
