package com.hsc.notirelay.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hsc.notirelay.data.Store
import com.hsc.notirelay.model.MatchMode
import com.hsc.notirelay.model.Rule

private val DAY_NAMES = mapOf(2 to "월", 3 to "화", 4 to "수", 5 to "목", 6 to "금", 7 to "토", 1 to "일")

fun daysText(days: Set<Int>): String = when (days) {
    setOf(1, 2, 3, 4, 5, 6, 7) -> "매일"
    setOf(2, 3, 4, 5, 6) -> "평일만"
    setOf(1, 7) -> "주말만"
    else -> listOf(2, 3, 4, 5, 6, 7, 1).filter { it in days }.joinToString(",") { DAY_NAMES.getValue(it) }
}

@Composable
fun RulesScreen(onEdit: (Rule) -> Unit, onAdd: () -> Unit) {
    val rules by Store.rules.collectAsState()
    val settings by Store.settings.collectAsState()
    var query by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("규칙") {
            IconButton(onClick = { Store.updateSettings { it.copy(paused = !it.paused) } }) {
                Icon(Icons.Default.Bedtime, "전체 일시정지", tint = if (settings.paused) Brand else TextSub)
            }
            IconButton(onClick = onAdd) { Icon(Icons.Default.Add, "규칙 추가", tint = Brand) }
        }
        if (settings.paused) {
            Text(
                "전체 일시정지 중이에요. 알림은 기록되지만 전달하지 않아요.",
                color = Color(0xFF1F5FA8), fontSize = 14.sp,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(12.dp)).background(BrandSoft).padding(12.dp),
            )
        }
        if (rules.isEmpty()) {
            EmptyState(Icons.Default.Tune, "아직 규칙이 없어요", "+ 버튼이나 알림 선택에서 규칙을 만들어 보세요")
        } else {
        SearchField(query, { query = it })
        val filtered = rules.filter { r ->
            query.isBlank() || r.name.contains(query, true) || r.apps.any { it.label.contains(query, true) } ||
                r.keywords.any { it.contains(query, true) }
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            items(filtered, key = { it.id }) { RuleCard(it, onClick = { onEdit(it) }) }
        }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RuleCard(rule: Rule, onClick: () -> Unit) {
    SoftCard(Modifier.clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.Top) {
            // 겹쳐진 앱 아이콘
            Box(Modifier.width(56.dp).height(48.dp)) {
                if (rule.apps.isEmpty()) AppIcon("*")
                rule.apps.take(2).forEachIndexed { i, app ->
                    Box(Modifier.offset(x = (i * 16).dp, y = (i * 8).dp)) { AppIcon(app.pkg, size = if (rule.apps.size > 1) 36 else 44) }
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(rule.name.ifBlank { "이름 없는 규칙" }, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextMain)
                Text(
                    if (rule.apps.isEmpty()) "모든 앱" else rule.apps.joinToString(", ") { it.label },
                    color = Brand, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Switch(
                checked = rule.enabled,
                onCheckedChange = { Store.setRuleEnabled(rule.id, it) },
                colors = SwitchDefaults.colors(checkedTrackColor = Brand),
            )
        }
        Spacer(Modifier.height(10.dp))
        if (rule.keywords.isNotEmpty()) {
            Row(verticalAlignment = Alignment.Top) {
                Text(if (rule.matchMode == MatchMode.OR) "단어:" else "모두:", color = TextSub, fontSize = 14.sp,
                    modifier = Modifier.width(44.dp).padding(top = 4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    rule.keywords.forEach { Tag(it) }
                    rule.excludes.forEach { Tag("−$it", color = Danger, bg = Color(0xFFFDECEA)) }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Row(verticalAlignment = Alignment.Top) {
            Text("동작", color = TextSub, fontSize = 14.sp, modifier = Modifier.width(44.dp))
            Column {
                if (rule.actions.isEmpty()) Text("동작 없음", color = Danger, fontSize = 14.sp)
                rule.actions.forEach { a ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Filled.Send, null, tint = TextSub, modifier = Modifier.size(14.dp))
                        Text(" " + a.summary(), fontSize = 14.sp, color = TextMain)
                    }
                }
            }
        }
        if (rule.window.enabled) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Schedule, null, tint = TextSub, modifier = Modifier.size(16.dp))
                Text(
                    " ${daysText(rule.window.days)} ${minToText(rule.window.startMin)} ~ ${minToText(rule.window.endMin)}",
                    color = TextSub, fontSize = 14.sp,
                )
            }
        }
    }
}
