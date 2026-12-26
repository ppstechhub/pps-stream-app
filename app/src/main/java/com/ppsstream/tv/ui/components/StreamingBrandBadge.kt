package com.ppsstream.tv.ui.components

import android.content.pm.PackageManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap

@Composable
fun StreamingBrandBadge(
    name: String,
    packageName: String? = null,
    size: Dp = 48.dp
) {
    val context = LocalContext.current
    val appIconBitmap = remember(packageName) {
        if (packageName.isNullOrBlank()) null
        else runCatching {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            drawable.toBitmap(width = 128, height = 128).asImageBitmap()
        }.getOrNull()
    }

    if (appIconBitmap != null) {
        Image(
            bitmap = appIconBitmap,
            contentDescription = name,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(14.dp))
        )
        return
    }

    val lower = name.lowercase()
    val (colors, label) = when {
        lower.contains("hotstar") || lower.contains("jio") ->
            listOf(Color(0xFF0057FF), Color(0xFF0B1F4D)) to "JH"
        lower.contains("prime") ->
            listOf(Color(0xFF00A8E1), Color(0xFF005B82)) to "PV"
        lower.contains("netflix") ->
            listOf(Color(0xFFE50914), Color(0xFF8C0008)) to "N"
        lower.contains("aha") ->
            listOf(Color(0xFFFF6D00), Color(0xFFB73800)) to "aha"
        lower.contains("sony") ->
            listOf(Color(0xFF3E2B96), Color(0xFF1A1040)) to "SL"
        lower.contains("zee") ->
            listOf(Color(0xFF8230C6), Color(0xFF3A0F5C)) to "Z5"
        lower.contains("youtube") ->
            listOf(Color(0xFFFF0000), Color(0xFF990000)) to "YT"
        lower.contains("etv") ->
            listOf(Color(0xFFD32F2F), Color(0xFF5E0F0F)) to "ETV"
        else -> {
            val initials = name.trim().split(" ")
                .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                .take(2).joinToString("").ifBlank { "TV" }
            listOf(Color(0xFF0284C7), Color(0xFF0F172A)) to initials
        }
    }

    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(colors)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = if (label.length >= 3) 14.sp else 18.sp,
            maxLines = 1
        )
    }
}
