package com.hsc.notirelay.ui

import android.app.TimePickerDialog
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.hsc.notirelay.data.Store
import com.hsc.notirelay.engine.Sender
import com.hsc.notirelay.model.ActionType
import com.hsc.notirelay.model.AppRef
import com.hsc.notirelay.model.MatchMode
import com.hsc.notirelay.model.NotiItem
import com.hsc.notirelay.model.Rule
import com.hsc.notirelay.model.RuleAction
import com.hsc.notirelay.model.SMS_LABEL
import com.hsc.notirelay.model.SMS_PKG
import com.hsc.notirelay.model.TimeWindow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun splitWords(s: String) = s.split(',', '\n').map { it.trim() }.filter { it.isNotEmpty() }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RuleEditorScreen(initial: Rule, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isExisting = remember { Store.rules.value.any { it.id == initial.id } }
    val settings = Store.settings.value

    var name by remember { mutableStateOf(initial.name) }
    val apps = remember { mutableStateListOf<AppRef>().apply { addAll(initial.apps) } }
    var keywords by remember { mutableStateOf(initial.keywords.joinToString(", ")) }
    var excludes by remember { mutableStateOf(initial.excludes.joinToString(", ")) }
    var mode by remember { mutableStateOf(initial.matchMode) }
    var window by remember { mutableStateOf(initial.window) }
    val actions = remember { mutableStateListOf<RuleAction>().apply { addAll(initial.actions) } }

    var showPicker by remember { mutableStateOf(false) }
    var showActionChooser by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var modeMenu by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    BackHandler(onBack = onClose)

    fun buildRule() = initial.copy(
        name = name.trim(),
        apps = apps.toList(),
        keywords = splitWords(keywords),
        excludes = splitWords(excludes),
        matchMode = mode,
        window = window,
        actions = actions.toList(),
    )

    fun save() {
        val r = buildRule()
        error = when {
            r.actions.isEmpty() -> "동작을 하나 이상 추가해 주세요."
            r.actions.any { it.type == ActionType.TELEGRAM && (it.botToken.isBlank() || it.chatId.isBlank()) } ->
                "텔레그램 동작의 봇 토큰과 Chat ID를 채워 주세요."
            r.actions.any { it.type == ActionType.WEBHOOK && !it.url.startsWith("http") } ->
                "웹훅 URL은 http:// 또는 https://로 시작해야 해요."
            r.actions.any { it.type == ActionType.HARU && it.haruKey.isBlank() } ->
                "하루정리 연동 키를 붙여 넣어 주세요. (하루정리 메뉴 → 외부 연동)"
            else -> null
        }
        if (error == null) {
            Store.upsertRule(r.copy(name = r.name.ifBlank { r.apps.firstOrNull()?.label ?: "새 규칙" }))
            onClose()
        }
    }

    fun test(a: RuleAction) {
        val sample = NotiItem(
            pkg = "test", appLabel = "알림릴레이", title = "테스트 알림",
            text = if (a.type == ActionType.HARU && a.haruMoney) "[테스트] 1,000원 일시불 알림릴레이테스트 승인"
            else "규칙 '${name.ifBlank { "새 규칙" }}'의 테스트 메시지입니다.",
        )
        scope.launch {
            val r = withContext(Dispatchers.IO) { Sender.send(a, sample, name) }
            Toast.makeText(context, if (r.ok) "테스트 전송 성공 ✅" else "실패: ${r.message}", Toast.LENGTH_LONG).show()
        }
    }

    Column(Modifier.fillMaxSize().background(PageBg).statusBarsPadding().navigationBarsPadding().imePadding()) {
        // 상단 바
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "뒤로") }
            Text(
                if (isExisting) "규칙 고치기" else "규칙 만들기",
                fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f),
            )
            if (isExisting) {
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, "삭제", tint = Danger) }
            }
        }

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            SoftCard {
                OutlinedTextField(name, { name = it }, label = { Text("규칙 이름") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }

            SoftCard {
                SectionTitle("알림을 가져올 앱을 골라볼까요?")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (apps.isEmpty()) Tag("모든 앱", color = TextSub, bg = Color(0xFFEFF3F7))
                    apps.forEach { app ->
                        InputChip(
                            selected = false,
                            onClick = { apps.remove(app) },
                            label = { Text(app.label) },
                            leadingIcon = { AppIcon(app.pkg, size = 20) },
                            trailingIcon = { Icon(Icons.Default.Close, "빼기", Modifier.size(16.dp)) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { showPicker = true }) { Text("앱 선택") }
            }

            SoftCard {
                SectionTitle("원하는 알림만 골라 받을까요?")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("입력한 내용이 ", fontSize = 15.sp)
                    Box {
                        OutlinedButton(onClick = { modeMenu = true }) {
                            Text(if (mode == MatchMode.OR) "하나라도 포함되면 (OR)" else "모두 포함되면 (AND)")
                            Icon(Icons.Default.ArrowDropDown, null)
                        }
                        DropdownMenu(expanded = modeMenu, onDismissRequest = { modeMenu = false }) {
                            DropdownMenuItem(text = { Text("하나라도 포함되면 (OR)") }, onClick = { mode = MatchMode.OR; modeMenu = false })
                            DropdownMenuItem(text = { Text("모두 포함되면 (AND)") }, onClick = { mode = MatchMode.AND; modeMenu = false })
                        }
                    }
                }
                Text("동작 해드릴게요.", fontSize = 15.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    keywords, { keywords = it },
                    label = { Text("포함 단어 (쉼표로 구분, 비우면 모든 알림)") },
                    placeholder = { Text("승인, 입금, 출금") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    excludes, { excludes = it },
                    label = { Text("제외 단어 (있으면 전달 안 함)") },
                    placeholder = { Text("광고, 이벤트") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            SoftCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        SectionTitle("시간대 조건")
                        Text(if (window.enabled) "정한 요일·시간에만 전달해요" else "언제든 전달해요", color = TextSub, fontSize = 13.sp)
                    }
                    Switch(
                        window.enabled, { window = window.copy(enabled = it) },
                        colors = SwitchDefaults.colors(checkedTrackColor = Brand),
                    )
                }
                if (window.enabled) {
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(2 to "월", 3 to "화", 4 to "수", 5 to "목", 6 to "금", 7 to "토", 1 to "일").forEach { (d, label) ->
                            FilterChip(
                                selected = d in window.days,
                                onClick = {
                                    window = window.copy(days = if (d in window.days) window.days - d else window.days + d)
                                },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Brand, selectedLabelColor = Color.White),
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TimeButton(window.startMin) { window = window.copy(startMin = it) }
                        Text("  ~  ")
                        TimeButton(window.endMin) { window = window.copy(endMin = it) }
                    }
                }
            }

            // 동작
            Surface(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                shape = RoundedCornerShape(20.dp), color = Color.White, shadowElevation = 1.dp,
            ) {
                Column {
                    Column(Modifier.fillMaxWidth().background(Brand.copy(alpha = 0.85f)).padding(18.dp)) {
                        Text("어떤 동작을 해볼까요?", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("조건에 맞는 알림이 오면 자동으로 실행합니다", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                    }
                    Column(Modifier.padding(14.dp)) {
                        actions.forEachIndexed { i, a ->
                            key(a.id) {
                                ActionEditor(
                                    index = i + 1, action = a,
                                    onChange = { updated -> val idx = actions.indexOfFirst { it.id == a.id }; if (idx >= 0) actions[idx] = updated },
                                    onRemove = { actions.removeAll { it.id == a.id } },
                                    onTest = { test(it) },
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { showActionChooser = true },
                            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp),
                        ) {
                            Icon(Icons.Default.AddCircleOutline, null, tint = Brand)
                            Text("  동작 추가", color = Brand)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        error?.let { Text(it, color = Danger, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)) }
        Button(
            onClick = { save() },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp).height(52.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Brand),
        ) { Text("저장", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
    }

    if (showPicker) {
        AppPickerDialog(
            initial = apps.toList(),
            onDismiss = { showPicker = false },
            onDone = { picked -> apps.clear(); apps.addAll(picked); showPicker = false },
        )
    }

    if (showActionChooser) {
        AlertDialog(
            onDismissRequest = { showActionChooser = false },
            title = { Text("동작 선택") },
            text = {
                Column {
                    ChooserRow(Icons.AutoMirrored.Filled.Send, "텔레그램 전송", "봇으로 내 텔레그램에 보내기") {
                        actions.add(RuleAction(type = ActionType.TELEGRAM, botToken = settings.defaultBotToken, chatId = settings.defaultChatId))
                        showActionChooser = false
                    }
                    ChooserRow(Icons.Default.TaskAlt, "하루정리 할일로 보내기", "내용을 하루정리 할일로 추가") {
                        actions.add(RuleAction(type = ActionType.HARU, haruKey = settings.defaultHaruKey))
                        showActionChooser = false
                    }
                    ChooserRow(Icons.Default.AccountBalanceWallet, "하루정리 가계부에 기록", "카드·은행 문자의 금액·가맹점을 가계부로") {
                        actions.add(RuleAction(type = ActionType.HARU, haruKey = settings.defaultHaruKey, haruMoney = true))
                        showActionChooser = false
                    }
                    ChooserRow(Icons.Default.Language, "웹훅 전송", "원하는 서버로 HTTP POST 보내기") {
                        actions.add(RuleAction(type = ActionType.WEBHOOK))
                        showActionChooser = false
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showActionChooser = false }) { Text("닫기") } },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("규칙을 삭제할까요?") },
            text = { Text("'${initial.name}' 규칙이 삭제돼요. 실행 내역은 남아요.") },
            confirmButton = {
                TextButton(onClick = { Store.deleteRule(initial.id); confirmDelete = false; onClose() }) {
                    Text("삭제", color = Danger)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("취소") } },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = TextMain, modifier = Modifier.padding(bottom = 10.dp))
}

@Composable
private fun TimeButton(minutes: Int, onPick: (Int) -> Unit) {
    val context = LocalContext.current
    OutlinedButton(onClick = {
        TimePickerDialog(context, { _, h, m -> onPick(h * 60 + m) }, minutes / 60, minutes % 60, true).show()
    }) { Text(minToText(minutes), fontSize = 16.sp) }
}

@Composable
private fun ChooserRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Brand)
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Text(sub, color = TextSub, fontSize = 13.sp)
        }
    }
}

@Composable
private fun ActionEditor(index: Int, action: RuleAction, onChange: (RuleAction) -> Unit, onRemove: () -> Unit, onTest: (RuleAction) -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(16.dp))
            .background(Color(0xFFF4F7FB)).padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(26.dp).clip(CircleShape).background(Brand), contentAlignment = Alignment.Center) {
                Text("$index", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Text(
                when (action.type) {
                    ActionType.TELEGRAM -> "  텔레그램 전송"
                    ActionType.WEBHOOK -> "  웹훅 전송"
                    ActionType.HARU -> if (action.haruMoney) "  하루정리 가계부에 기록" else "  하루정리 할일로 보내기"
                },
                fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onRemove) { Icon(Icons.Default.Close, "동작 삭제", tint = TextSub) }
        }
        when (action.type) {
            ActionType.TELEGRAM -> {
                OutlinedTextField(action.botToken, { onChange(action.copy(botToken = it.trim())) },
                    label = { Text("봇 토큰") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(action.chatId, { onChange(action.copy(chatId = it.trim())) },
                    label = { Text("Chat ID") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(action.template, { onChange(action.copy(template = it)) },
                    label = { Text("메시지 형식") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            }
            ActionType.WEBHOOK -> {
                OutlinedTextField(action.url, { onChange(action.copy(url = it.trim())) },
                    label = { Text("URL (POST)") }, placeholder = { Text("https://example.com/hook") },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(action.headers, { onChange(action.copy(headers = it)) },
                    label = { Text("헤더 (줄마다 Key: Value, 선택)") }, minLines = 1, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(action.template, { onChange(action.copy(template = it)) },
                    label = { Text("보낼 JSON 본문") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            }
            ActionType.HARU -> {
                OutlinedTextField(action.haruKey, { onChange(action.copy(haruKey = it.trim())) },
                    label = { Text("하루정리 연동 키") }, placeholder = { Text("haru_...") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !action.haruMoney, onClick = { onChange(action.copy(haruMoney = false)) },
                        label = { Text("할일") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Brand, selectedLabelColor = Color.White))
                    FilterChip(selected = action.haruMoney, onClick = { onChange(action.copy(haruMoney = true)) },
                        label = { Text("가계부") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Brand, selectedLabelColor = Color.White))
                }
                if (action.haruMoney) {
                    Text("문자에서 금액·가맹점·날짜를 읽어 지출(승인)이나 수입(입금)으로 기록해요. 승인 취소 문자가 오면 같은 기록을 지워요.",
                        color = TextSub, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                } else {
                OutlinedTextField(action.template, { onChange(action.copy(template = it)) },
                    label = { Text("할일 제목") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(action.noteTemplate, { onChange(action.copy(noteTemplate = it)) },
                    label = { Text("할일 메모") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    Text("오늘 할일로 넣기", fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Switch(action.haruToday, { onChange(action.copy(haruToday = it)) },
                        colors = SwitchDefaults.colors(checkedTrackColor = Brand))
                }
                }
            }
        }
        Text(
            "자리표시자: {app} {title} {text} {time} {package} {rule}",
            color = TextSub, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp),
        )
        TextButton(onClick = { onTest(action) }, modifier = Modifier.align(Alignment.End)) { Text("테스트 전송") }
    }
}

/** 설치된 앱 여러 개 고르기 */
@Composable
fun AppPickerDialog(initial: List<AppRef>, onDismiss: () -> Unit, onDone: (List<AppRef>) -> Unit) {
    val context = LocalContext.current
    var all by remember { mutableStateOf<List<AppRef>?>(null) }
    val selected = remember { mutableStateListOf<String>().apply { addAll(initial.map { it.pkg }) } }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        all = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val launchable = pm.queryIntentActivities(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0
            ).map { AppRef(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
            // 최근 알림을 보낸 앱(런처에 없는 시스템 앱 포함)도 목록에 넣는다
            val fromNotis = Store.notis.value.filter { it.pkg != SMS_PKG }.map { AppRef(it.pkg, it.appLabel) }
            listOf(AppRef(SMS_PKG, SMS_LABEL)) +
                (launchable + fromNotis).filter { it.pkg != context.packageName }
                    .distinctBy { it.pkg }.sortedBy { it.label }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = Color.White, modifier = Modifier.fillMaxHeight(0.85f)) {
            Column(Modifier.padding(vertical = 16.dp)) {
                Text("앱 선택", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 20.dp))
                SearchField(query, { query = it })
                val list = all
                if (list == null) {
                    Text("앱 목록을 불러오는 중...", color = TextSub, modifier = Modifier.padding(20.dp).weight(1f))
                } else {
                    val filtered = list.filter { query.isBlank() || it.label.contains(query, true) || it.pkg.contains(query, true) }
                    LazyColumn(Modifier.weight(1f)) {
                        items(filtered, key = { it.pkg }) { app ->
                            val checked = app.pkg in selected
                            Row(
                                Modifier.fillMaxWidth()
                                    .clickable { if (checked) selected.remove(app.pkg) else selected.add(app.pkg) }
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AppIcon(app.pkg, size = 36)
                                Spacer(Modifier.width(12.dp))
                                Text(app.label, modifier = Modifier.weight(1f), fontSize = 15.sp)
                                Checkbox(checked, { if (it) selected.add(app.pkg) else selected.remove(app.pkg) })
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("취소") }
                    TextButton(onClick = {
                        val src = all.orEmpty() + initial
                        onDone(selected.mapNotNull { pkg -> src.firstOrNull { it.pkg == pkg } })
                    }) { Text("완료 (${selected.size})") }
                }
            }
        }
    }
}
