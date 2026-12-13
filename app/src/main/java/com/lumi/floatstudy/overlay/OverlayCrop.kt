package com.lumi.floatstudy.overlay

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.*
import com.lumi.floatstudy.ui.LumiTheme
import com.lumi.floatstudy.ui.Ink
import kotlin.math.*

/** The snapshot looks like the original app: cropping happens inside an overlay, never CropActivity. */
@Composable
fun OverlayCrop(bitmap: Bitmap, onCancel: () -> Unit, onCrop: (Int, Int, Int, Int) -> Unit) {
    var start by remember(bitmap) { mutableStateOf<Offset?>(null) }
    var end by remember(bitmap) { mutableStateOf<Offset?>(null) }
    var area by remember { mutableStateOf(androidx.compose.ui.unit.IntSize(1, 1)) }
    val valid = start != null && end != null && (end!! - start!!).getDistance() > 22f
    fun selection(): IntArray {
        val scale = min(area.width.toFloat() / bitmap.width, area.height.toFloat() / bitmap.height)
        val imageW = bitmap.width * scale
        val imageH = bitmap.height * scale
        val left = (area.width - imageW) / 2f
        val top = (area.height - imageH) / 2f
        val a = start ?: Offset(left, top)
        val b = end ?: Offset(left + imageW, top + imageH)
        val x0 = ((min(a.x, b.x) - left) / scale).roundToInt().coerceIn(0, bitmap.width - 1)
        val y0 = ((min(a.y, b.y) - top) / scale).roundToInt().coerceIn(0, bitmap.height - 1)
        val x1 = ((max(a.x, b.x) - left) / scale).roundToInt().coerceIn(x0 + 1, bitmap.width)
        val y1 = ((max(a.y, b.y) - top) / scale).roundToInt().coerceIn(y0 + 1, bitmap.height)
        return intArrayOf(x0, y0, x1, y1)
    }
    LumiTheme {
        Box(Modifier.fillMaxSize().background(Color(0xAA182438))) {
            Image(bitmap.asImageBitmap(), "屏幕截图（仅本地裁剪）", Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit)
            Canvas(Modifier.fillMaxSize().onSizeChanged { area = it }.pointerInput(bitmap) {
                detectDragGestures(onDragStart = { start = it; end = it }, onDrag = { change, _ ->
                    change.consume(); end = change.position
                })
            }) {
                val a = start; val b = end
                if (a != null && b != null) {
                    val tl = Offset(min(a.x, b.x), min(a.y, b.y))
                    val br = Offset(max(a.x, b.x), max(a.y, b.y))
                    drawRect(Color(0x33283459))
                    drawRect(Color(0x22D7ECFF), tl, Size(br.x-tl.x, br.y-tl.y))
                    drawRect(Color.White, tl, Size(br.x-tl.x, br.y-tl.y),
                        style = Stroke(width = 2.5.dp.toPx()))
                }
            }
            Column(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(12.dp)
                .clip(RoundedCornerShape(22.dp)).background(Color(0xF7FFFFFF)).padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Check, null, tint = Color(0xFF5B59BC))
                    Spacer(Modifier.width(8.dp))
                    Text("框选题目", style = MaterialTheme.typography.titleMedium, color = Ink)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onCancel) { Icon(Icons.Rounded.Close, "取消", tint = Ink) }
                }
                Text("在原页面的截图上拖动框选；仅裁剪区域会参与识别。",
                    color = Color(0xFF53627A), style = MaterialTheme.typography.bodySmall)
            }
            Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(14.dp)
                .clip(RoundedCornerShape(24.dp)).background(Color(0xF7FFFFFF)).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { start = null; end = null }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp)); Text("重选")
                }
                Button(onClick = { if (valid) { val r = selection(); onCrop(r[0], r[1], r[2], r[3]) } },
                    enabled = valid, modifier = Modifier.weight(1.5f)) {
                    Text("识别并解题")
                }
            }
        }
    }
}
