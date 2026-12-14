package com.hsc.notirelay.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hsc.notirelay.data.Store
import com.hsc.notirelay.model.AppRef
import com.hsc.notirelay.model.NotiItem
import com.hsc.notirelay.model.Rule

@Composable
fun NotificationsScreen(onCreateRule: (Rule) -> Unit, onAdd: () -> Unit) {
    val notis by Store.notis.collectAsState()
    var cat by remember { mutableStateOf(Category.ALL) }
    var query by remember { mutableStateOf("") }
    var menu by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader("알림 선택", "규칙을 만들 알림을 선택하세요") {
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "메뉴") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("샘플 알림 넣기") }, onClick = { menu = false; Store.addSamples() })
                        DropdownMenuItem(text = { Text("목록 비우기") }, onClick = { menu = false; Store.clearNotis() })
                    }
                }
            }

            if (notis.isEmpty()) {
                EmptyState(
                    Icons.Default.NotificationsNone,
                    "아직 수신된 문자/앱 알림이 없어요",
                    "먼저 샘플로 어떻게 작동하는지 확인해보세요",
                ) { Button(onClick = { Store.addSamples() }) { Text("샘플 문자 알림 보기") } }
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // 알림이 하나도 없는 분류는 숨김 (전체와 지금 고른 분류는 항상 보임)
                    val shown = Category.entries.map { c -> c to notis.count { c.matches(it) } }
                        .filter { (c, n) -> n > 0 || c == Category.ALL || c == cat }
                    items(shown, key = { it.first.name }) { (c, count) ->
                        FilterChip(
                            selected = cat == c,
                            onClick = { cat = c },
                            label = { Text("${c.label}  $count") },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color.White,
                                selectedContainerColor = Brand,
                                selectedLabelColor = Color.White,
                            ),
                        )
                    }
                }
                SearchField(query, { query = it })

                val filtered = notis.filter { n ->
                    cat.matches(n) && (query.isBlank() ||
                        listOf(n.appLabel, n.title, n.text).any { it.contains(query, ignoreCase = true) })
                }
                LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                    if (filtered.isEmpty()) {
                        item { Text("검색 결과가 없습니다.", color = TextSub, modifier = Modifier.padding(40.dp)) }
                    }
                    items(filtered, key = { it.id }) { n ->
                        NotiCard(n) {
                            onCreateRule(Rule(name = n.appLabel, apps = listOf(AppRef(n.pkg, n.appLabel))))
                        }
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = onAdd,
            containerColor = Brand,
            contentColor = Color.White,
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
        ) { Icon(Icons.Default.Add, "규칙 추가") }
    }
}

@Composable
private fun NotiCard(n: NotiItem, onCreateRule: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    SoftCard(Modifier.clickable { expanded = !expanded }.animateContentSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(n.pkg)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(n.appLabel, color = Brand, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(timeAgo(n.time), color = TextSub, fontSize = 12.sp)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    if (expanded) "${n.title}\n${n.text}" else listOf(n.title, n.text).filter { it.isNotBlank() }.joinToString(" "),
                    fontSize = 15.sp, color = TextMain,
                    maxLines = if (expanded) 20 else 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, null, tint = TextSub)
        }
        if (expanded) {
            Spacer(Modifier.height(10.dp))
            FilledTonalButton(onClick = onCreateRule, modifier = Modifier.align(Alignment.End)) {
                Text("이 앱으로 규칙 만들기")
            }
        }
    }
}
