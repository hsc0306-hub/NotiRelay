package com.hsc.notirelay.ui

import android.os.Bundle
import android.provider.Telephony
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.AccountBalanceWallet
import com.hsc.notirelay.data.Store
import com.hsc.notirelay.model.ActionType
import com.hsc.notirelay.model.RuleAction
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.hsc.notirelay.model.AppRef
import com.hsc.notirelay.model.Rule
import com.hsc.notirelay.model.SMS_LABEL
import com.hsc.notirelay.model.SMS_PKG

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AppTheme { AppRoot() } }
    }
}

@Composable
fun AppRoot() {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Rule?>(null) }
    var showTemplates by remember { mutableStateOf(false) }

    val current = editing
    if (current != null) {
        RuleEditorScreen(initial = current, onClose = { editing = null; tab = 1 })
    } else {
        Scaffold(
            containerColor = PageBg,
            bottomBar = {
                NavigationBar(containerColor = Color.White) {
                    val items = listOf(
                        "알림 선택" to Icons.Default.Notifications,
                        "규칙" to Icons.AutoMirrored.Filled.List,
                        "실행 내역" to Icons.Default.History,
                        "설정" to Icons.Default.Settings,
                    )
                    items.forEachIndexed { i, (label, icon) ->
                        NavigationBarItem(
                            selected = tab == i,
                            onClick = { tab = i },
                            icon = { Icon(icon, null) },
                            label = { Text(label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Brand, selectedTextColor = Brand, indicatorColor = BrandSoft,
                            ),
                        )
                    }
                }
            },
        ) { pad ->
            Box(Modifier.fillMaxSize().padding(pad)) {
                when (tab) {
                    0 -> NotificationsScreen(onCreateRule = { editing = it }, onAdd = { showTemplates = true })
                    1 -> RulesScreen(onEdit = { editing = it }, onAdd = { showTemplates = true })
                    2 -> HistoryScreen()
                    else -> SettingsScreen()
                }
            }
        }
    }

    if (showTemplates) {
        TemplateDialog(
            onDismiss = { showTemplates = false },
            onPick = { showTemplates = false; editing = it },
        )
    }
}

/** "어떤 알림을 감지할까요?" 템플릿 선택 */
@Composable
fun TemplateDialog(onDismiss: () -> Unit, onPick: (Rule) -> Unit) {
    val context = LocalContext.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(28.dp), color = Color.White) {
            Column(Modifier.padding(vertical = 22.dp)) {
                Row(Modifier.padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("어떤 알림을 감지할까요?", fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "닫기") }
                }
                Row(Modifier.padding(horizontal = 22.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Bolt, null, tint = Brand, modifier = Modifier.size(18.dp))
                    Text(" 많이 쓰는 자동 전달 템플릿", color = Brand, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
                TemplateRow(Icons.Default.CreditCard, "카드 결제/승인 알림", "카드 승인·결제·취소 내역 자동 전달") {
                    onPick(Rule(name = "카드 결제/승인", keywords = listOf("승인", "결제", "취소")))
                }
                TemplateRow(Icons.Default.AccountBalance, "은행 계좌 입출금 알림", "계좌 입금·출금·이체 내역 자동 전달") {
                    onPick(Rule(name = "은행 입출금", keywords = listOf("입금", "출금", "이체")))
                }
                TemplateRow(Icons.Default.Key, "본인인증 & OTP", "본인확인·로그인 인증번호 자동 전달") {
                    onPick(Rule(name = "인증번호", keywords = listOf("인증번호", "OTP", "본인확인"),
                        apps = listOf(AppRef(SMS_PKG, SMS_LABEL))))
                }
                Spacer(Modifier.height(10.dp))
                Text("직접 고르기", color = TextSub, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp))
                TemplateRow(Icons.Default.Sms, "문자를 수신할 때", "모든 문자(SMS)를 원문 그대로") {
                    onPick(Rule(name = "모든 문자", apps = listOf(AppRef(SMS_PKG, SMS_LABEL))))
                }
                TemplateRow(Icons.Default.AccountBalanceWallet, "카드·은행 문자를 가계부로", "승인·입금·출금 문자를 하루정리 가계부에 기록") {
                    onPick(Rule(name = "카드·은행 → 가계부", apps = listOf(AppRef(SMS_PKG, SMS_LABEL)),
                        keywords = listOf("승인", "입금", "출금", "결제", "취소"), excludes = listOf("누적한도", "광고"),
                        actions = listOf(RuleAction(type = ActionType.HARU, haruMoney = true, haruKey = Store.settings.value.defaultHaruKey))))
                }
                TemplateRow(Icons.Default.TaskAlt, "문자를 하루정리 할일로", "받은 문자를 하루정리 기본함에 추가") {
                    onPick(Rule(name = "문자 → 하루정리", apps = listOf(AppRef(SMS_PKG, SMS_LABEL)),
                        actions = listOf(RuleAction(type = ActionType.HARU, haruKey = Store.settings.value.defaultHaruKey))))
                }
                TemplateRow(Icons.Default.Apps, "특정 앱에서 알림을 받을 때", "내가 설치한 앱의 알림") {
                    onPick(Rule(name = "앱 알림"))
                }
                // 기본 문자 앱 이름을 참고로 표시 (MMS 등은 이 앱의 알림으로 잡힘)
                Telephony.Sms.getDefaultSmsPackage(context)?.let {
                    Text(
                        "MMS·RCS 채팅은 문자 앱($it)의 알림으로 잡혀요.",
                        color = TextSub, fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TemplateRow(icon: ImageVector, title: String, sub: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFFF4F7FB))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(BrandSoft), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Brand)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextMain)
            Text(sub, color = TextSub, fontSize = 13.sp)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = TextSub)
    }
}
