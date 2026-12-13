package com.hsc.notirelay.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.hsc.notirelay.model.HistoryEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen() {
    val history by Store.history.collectAsState()
    var filter by remember { mutableIntStateOf(0) } // 0 전체, 1 성공, 2 실패
    var query by remember { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("실행 내역") {
            IconButton(onClick = { confirmClear = true }, enabled = history.isNotEmpty()) {
                Icon(Icons.Default.DeleteSweep, "내역 지우기")
            }
        }
        if (history.isEmpty()) {
            EmptyState(Icons.Default.History, "아직 실행된 내역이 없어요", "조건이 충족되어 규칙이 실행되면 여기에 표시됩니다")
        } else {
            Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "전체 ${history.size}",
                    "성공 ${history.count { it.success }}",
                    "실패 ${history.count { !it.success }}",
                ).forEachIndexed { i, label ->
                    FilterChip(
                        selected = filter == i, onClick = { filter = i }, label = { Text(label) },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Color.White, selectedContainerColor = Brand, selectedLabelColor = Color.White,
                        ),
                    )
                }
            }
            SearchField(query, { query = it })
            val filtered = history.filter { h ->
                (filter == 0 || (filter == 1) == h.success) && (query.isBlank() ||
                    listOf(h.ruleName, h.appLabel, h.title, h.text, h.target).any { it.contains(query, true) })
            }
            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                items(filtered, key = { it.id }) { HistoryCard(it) }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("실행 내역을 모두 지울까요?") },
            confirmButton = { TextButton(onClick = { Store.clearHistory(); confirmClear = false }) { Text("지우기", color = Danger) } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("취소") } },
        )
    }
}

private val timeFmt = SimpleDateFormat("MM/dd HH:mm:ss", Locale.KOREA)

@Composable
private fun HistoryCard(h: HistoryEntry) {
    SoftCard {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(if (h.success) Success else Danger),
                contentAlignment = Alignment.Center,
            ) { Icon(if (h.success) Icons.Default.Check else Icons.Default.Close, null, tint = Color.White) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row {
                    Text(h.ruleName, color = Brand, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text(timeFmt.format(Date(h.time)), color = TextSub, fontSize = 12.sp)
                }
                Text(h.title.ifBlank { h.appLabel }, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextMain,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(h.text, fontSize = 15.sp, color = TextMain, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Filled.Send, null, tint = TextSub, modifier = Modifier.size(14.dp))
                    Text(" ${h.target}", color = TextSub, fontSize = 13.sp)
                }
                if (!h.success && h.error.isNotBlank()) {
                    Text(h.error, color = Danger, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}
