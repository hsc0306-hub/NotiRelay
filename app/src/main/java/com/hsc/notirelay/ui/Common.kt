package com.hsc.notirelay.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.hsc.notirelay.model.SMS_PKG

val Brand = Color(0xFF4A8FDB)
val BrandSoft = Color(0xFFE3EEFA)
val PageBg = Color(0xFFF3F7FB)
val TextMain = Color(0xFF1F2A37)
val TextSub = Color(0xFF7A8794)
val Success = Color(0xFF4CC17A)
val Danger = Color(0xFFE5534B)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Brand,
            onPrimary = Color.White,
            primaryContainer = BrandSoft,
            onPrimaryContainer = Color(0xFF1F5FA8),
            secondaryContainer = BrandSoft,
            onSecondaryContainer = Color(0xFF1F5FA8),
            background = PageBg,
            surface = PageBg,
            surfaceContainer = Color.White,
            onSurface = TextMain,
            onSurfaceVariant = TextSub,
            error = Danger,
        ),
        content = content,
    )
}

@Composable
fun ScreenHeader(title: String, subtitle: String? = null, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = TextMain)
            if (subtitle != null) {
                Spacer(Modifier.height(4.dp))
                Text(subtitle, fontSize = 15.sp, color = TextSub)
            }
        }
        trailing()
    }
}

@Composable
fun SearchField(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
        placeholder = { Text("검색어를 입력하세요...") },
        leadingIcon = { Icon(Icons.Default.Search, null) },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = Color.White,
            focusedContainerColor = Color.White,
            unfocusedBorderColor = Color(0xFFE2E8F0),
        ),
    )
}

@Composable
fun SoftCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        shadowElevation = 1.dp,
    ) {
        Column(Modifier.padding(18.dp), content = content)
    }
}

@Composable
fun Tag(text: String, color: Color = Brand, bg: Color = BrandSoft) {
    Box(
        Modifier.clip(RoundedCornerShape(10.dp)).background(bg).padding(horizontal = 10.dp, vertical = 4.dp)
    ) { Text(text, color = color, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
}

/** 설치된 앱 아이콘. 없으면 기본 아이콘 */
@Composable
fun AppIcon(pkg: String, size: Int = 44) {
    val context = LocalContext.current
    val bitmap = remember(pkg) {
        if (pkg == SMS_PKG) null else runCatching {
            context.packageManager.getApplicationIcon(pkg).toBitmap(128, 128).asImageBitmap()
        }.getOrNull()
    }
    if (bitmap != null) {
        Image(bitmap, null, Modifier.size(size.dp).clip(CircleShape))
    } else {
        Box(
            Modifier.size(size.dp).clip(CircleShape).background(BrandSoft).border(1.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (pkg == SMS_PKG) Icons.Default.Sms else Icons.Default.Apps, null, tint = Brand, modifier = Modifier.size((size * 0.55).dp))
        }
    }
}

@Composable
fun EmptyState(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, action: @Composable () -> Unit = {}) {
    Column(
        Modifier.fillMaxWidth().padding(top = 120.dp, start = 32.dp, end = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, null, tint = Color(0xFFB0BEC5), modifier = Modifier.size(64.dp))
        Text(title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = TextMain)
        Text(sub, fontSize = 15.sp, color = TextSub)
        Spacer(Modifier.height(8.dp))
        action()
    }
}

fun timeAgo(t: Long): String {
    val d = (System.currentTimeMillis() - t) / 1000
    return when {
        d < 60 -> "방금 전"
        d < 3600 -> "${d / 60}분 전"
        d < 86400 -> "${d / 3600}시간 전"
        else -> "${d / 86400}일 전"
    }
}

fun minToText(m: Int) = "%02d:%02d".format(m / 60, m % 60)

/** 알림 선택 화면의 분류 */
enum class Category(val label: String, val words: List<String>) {
    ALL("전체", emptyList()),
    FINANCE("금융", listOf("승인", "입금", "출금", "결제", "이체", "잔액", "취소")),
    OTP("인증번호", listOf("인증번호", "인증 번호", "OTP", "본인확인", "verification", "code")),
    DELIVERY("택배/배송", listOf("배송", "택배", "도착", "배달", "출고"));

    fun matches(title: String, text: String): Boolean =
        this == ALL || words.any { (title + " " + text).contains(it, ignoreCase = true) }
}
