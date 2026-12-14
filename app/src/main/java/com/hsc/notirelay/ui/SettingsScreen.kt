package com.hsc.notirelay.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.hsc.notirelay.data.Store
import com.hsc.notirelay.engine.Sender
import com.hsc.notirelay.model.ActionType
import com.hsc.notirelay.model.NotiItem
import com.hsc.notirelay.model.RuleAction
import com.hsc.notirelay.service.NotiListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun listenerEnabled(ctx: Context) =
    NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)

private fun smsGranted(ctx: Context) =
    ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED

private fun batteryIgnored(ctx: Context) =
    (ctx.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(ctx.packageName)

@SuppressLint("BatteryLife")
@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by Store.settings.collectAsState()
    val connected by Store.listenerConnected.collectAsState()
    val lastNotiAt by Store.lastNotiAt.collectAsState()

    var listenerOn by remember { mutableStateOf(listenerEnabled(context)) }
    var smsOn by remember { mutableStateOf(smsGranted(context)) }
    var batteryOn by remember { mutableStateOf(batteryIgnored(context)) }
    var token by remember { mutableStateOf(settings.defaultBotToken) }
    var chatId by remember { mutableStateOf(settings.defaultChatId) }
    var haruKey by remember { mutableStateOf(settings.defaultHaruKey) }
    var chats by remember { mutableStateOf<List<Pair<String, String>>?>(null) }

    LifecycleResumeEffect(Unit) {
        listenerOn = listenerEnabled(context)
        smsOn = smsGranted(context)
        batteryOn = batteryIgnored(context)
        onPauseOrDispose { }
    }

    val smsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { smsOn = it }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_LONG).show()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenHeader("설정")

        SettingsSection("권한 및 동작")
        SoftCard {
            StatusRow(Icons.Default.NotificationsActive, "알림 접근 권한", listenerOn,
                if (listenerOn) "켜짐" else "꺼짐 · 눌러서 켜기") {
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
            HorizontalDivider()
            StatusRow(Icons.Default.Sms, "문자(SMS) 직접 수신", smsOn,
                if (smsOn) "켜짐 · 인증번호 문자도 원문 그대로" else "꺼짐 · 눌러서 허용") {
                smsLauncher.launch(Manifest.permission.RECEIVE_SMS)
            }
            HorizontalDivider()
            StatusRow(Icons.Default.BatteryChargingFull, "배터리 최적화 제외", batteryOn,
                if (batteryOn) "제외됨 · 백그라운드에서 안정적" else "눌러서 제외 (권장)") {
                context.startActivity(
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
                )
            }
            HorizontalDivider()
            StatusRow(
                Icons.Default.Refresh, "알림 감지 점검", connected,
                (if (connected) "감지 중" else "연결 안 됨 · 눌러서 재연결") +
                    (if (lastNotiAt > 0) " · 마지막 수신 ${timeAgo(lastNotiAt)}" else ""),
            ) {
                val cn = ComponentName(context, NotiListener::class.java)
                val pm = context.packageManager
                pm.setComponentEnabledSetting(cn, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
                pm.setComponentEnabledSetting(cn, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
                NotificationListenerService.requestRebind(cn)
                toast("알림 감지를 다시 연결했어요")
            }
            HorizontalDivider()
            StatusRow(Icons.Default.Lock, "알림 접근이 회색으로 막혀 있다면", null,
                "앱 정보 → 오른쪽 위 ⋮ → '제한된 설정 허용' 후 다시 켜세요") {
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
            }
        }

        SettingsSection("일반")
        SoftCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("전체 일시정지", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Text("켜면 알림은 기록만 하고 전달하지 않아요", color = TextSub, fontSize = 13.sp)
                }
                Switch(settings.paused, { v -> Store.updateSettings { it.copy(paused = v) } },
                    colors = SwitchDefaults.colors(checkedTrackColor = Brand))
            }
        }

        SettingsSection("텔레그램 기본값")
        SoftCard {
            Text("새 텔레그램 동작에 자동으로 채워져요. @BotFather에서 봇을 만들고 토큰을 붙여넣은 뒤, 봇에게 아무 말이나 보내고 'Chat ID 찾기'를 누르세요.",
                color = TextSub, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(token, { v -> token = v.trim(); Store.updateSettings { it.copy(defaultBotToken = token) } },
                label = { Text("봇 토큰") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(chatId, { v -> chatId = v.trim(); Store.updateSettings { it.copy(defaultChatId = chatId) } },
                label = { Text("Chat ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Row {
                OutlinedButton(onClick = {
                    if (token.isBlank()) toast("봇 토큰을 먼저 입력하세요")
                    else scope.launch {
                        val r = withContext(Dispatchers.IO) { runCatching { Sender.telegramChats(token) } }
                        r.onSuccess { found -> if (found.isEmpty()) { toast("대화가 없어요. 봇에게 먼저 메시지를 보내 주세요.") } else { chats = found } }
                            .onFailure { toast("불러오기 실패: ${it.message}") }
                    }
                }) { Text("Chat ID 찾기") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = {
                    scope.launch {
                        val r = withContext(Dispatchers.IO) { Sender.telegram(token, chatId, "✅ 알림릴레이 연결 테스트") }
                        toast(if (r.ok) "전송 성공" else r.message)
                    }
                }) { Text("테스트 메시지") }
            }
        }

        SettingsSection("하루정리 연동")
        SoftCard {
            Text("하루정리 메뉴 → 외부 연동 → '문자·알림으로 할일 받기'에서 만든 키를 붙여 넣으면, 새 '하루정리로 보내기' 동작에 자동으로 채워져요.",
                color = TextSub, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(haruKey, { v -> haruKey = v.trim(); Store.updateSettings { it.copy(defaultHaruKey = haruKey) } },
                label = { Text("연동 키") }, placeholder = { Text("haru_...") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = {
                scope.launch {
                    val test = RuleAction(type = ActionType.HARU, haruKey = haruKey)
                    val sample = NotiItem(pkg = "test", appLabel = "알림릴레이", title = "연결 테스트", text = "알림릴레이 연결 테스트")
                    val r = withContext(Dispatchers.IO) { Sender.send(test, sample, "테스트") }
                    toast(if (r.ok) "하루정리 기본함에 테스트 할일을 넣었어요" else r.message)
                }
            }) { Text("테스트 할일 보내기") }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("지금 재생 중인 노래 보내기", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Text("유튜브 뮤직·멜론 등에서 재생 중인 노래 제목과 가수가 하루정리 오늘 카드에 보여요",
                        color = TextSub, fontSize = 13.sp)
                }
                Switch(settings.nowPlaying, { v ->
                    if (v && haruKey.isBlank()) toast("연동 키를 먼저 넣어 주세요")
                    else {
                        Store.updateSettings { it.copy(nowPlaying = v) }
                        NotiListener.watcher?.refresh()
                        if (!v) scope.launch(Dispatchers.IO) { Sender.nowPlaying(haruKey, "", "", "", false) }
                    }
                }, colors = SwitchDefaults.colors(checkedTrackColor = Brand))
            }
        }

        SettingsSection("데이터")
        SoftCard {
            TextButton(onClick = { Store.clearNotis(); toast("받은 알림 목록을 비웠어요") }) { Text("받은 알림 목록 비우기") }
            TextButton(onClick = { Store.clearHistory(); toast("실행 내역을 비웠어요") }) { Text("실행 내역 비우기", color = Danger) }
        }
        Text("알림릴레이 0.1.0", color = TextSub, fontSize = 12.sp, modifier = Modifier.padding(24.dp))
    }

    chats?.let { list ->
        AlertDialog(
            onDismissRequest = { chats = null },
            title = { Text("Chat ID 선택") },
            text = {
                Column {
                    list.forEach { (id, name) ->
                        Text(
                            "$name  ($id)",
                            modifier = Modifier.fillMaxWidth().clickable {
                                chatId = id
                                Store.updateSettings { it.copy(defaultChatId = id) }
                                chats = null
                            }.padding(vertical = 12.dp),
                            fontSize = 16.sp,
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { chats = null }) { Text("닫기") } },
        )
    }
}

@Composable
private fun SettingsSection(title: String) {
    Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TextMain,
        modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 4.dp))
}

/** ok: true=초록 체크, false=빨간 경고, null=안내 */
@Composable
private fun StatusRow(icon: ImageVector, title: String, ok: Boolean?, sub: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = TextSub)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, color = TextMain)
            Text(sub, fontSize = 13.sp, color = if (ok == false) Danger else TextSub)
        }
        when (ok) {
            true -> Icon(Icons.Default.CheckCircle, null, tint = Success, modifier = Modifier.size(22.dp))
            false -> Icon(Icons.Default.Error, null, tint = Danger, modifier = Modifier.size(22.dp))
            null -> Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = TextSub)
        }
    }
}
