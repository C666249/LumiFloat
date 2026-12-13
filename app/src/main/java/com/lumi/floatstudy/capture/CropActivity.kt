package com.lumi.floatstudy.capture

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.lumi.floatstudy.core.StudyEngine
import com.lumi.floatstudy.overlay.OverlayService
import com.lumi.floatstudy.ui.LumiTheme
import com.lumi.floatstudy.ui.Night
import com.lumi.floatstudy.ui.Ink
import com.lumi.floatstudy.ui.SoftText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.*

class CropActivity : ComponentActivity() {
    companion object { const val EXTRA_PATH = "capturePath" }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val file = intent.getStringExtra(EXTRA_PATH)
        val bitmap = file?.let { BitmapFactory.decodeFile(it) }
        if (bitmap == null) { finish(); return }
        setContent {
            LumiTheme {
                CropContent(bitmap,
                    onExit = { showBubble(); finish() },
                    onCrop = { x0,y0,x1,y1 ->
                        val w = (x1-x0).coerceAtLeast(1)
                        val h = (y1-y0).coerceAtLeast(1)
                        val clipped = Bitmap.createBitmap(bitmap,x0,y0,w,h)
                        val path = try { CaptureStorage.save(this,clipped) }
                            finally { if (clipped !== bitmap) clipped.recycle() }
                        StudyEngine.recognizeAndSolve(path)
                        startService(Intent(this, OverlayService::class.java)
                            .setAction(OverlayService.ACTION_SHOW_RESULT))
                        finish()
                    }
                )
            }
        }
    }
    override fun onDestroy() {
        if (isFinishing) intent.getStringExtra(EXTRA_PATH)?.let { CaptureStorage.discard(this,it) }
        super.onDestroy()
    }

    private fun showBubble() = startService(Intent(this, OverlayService::class.java)
        .setAction(OverlayService.ACTION_RESTORE))
}

@Composable
private fun CropContent(image: Bitmap, onExit: () -> Unit,
                        onCrop: (Int,Int,Int,Int) -> Unit) {
    var start by remember { mutableStateOf<Offset?>(null) }
    var end by remember { mutableStateOf<Offset?>(null) }
    var area by remember { mutableStateOf(androidx.compose.ui.unit.IntSize(1,1)) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val edge = 18.dp
    val hasRect = start != null && end != null && (end!!-start!!).getDistance() > 18f
    fun pixelSelection(): IntArray {
        val renderedScale = min(area.width.toFloat()/image.width, area.height.toFloat()/image.height)
        val dw = image.width * renderedScale; val dh = image.height * renderedScale
        val left = (area.width - dw)/2f; val top = (area.height - dh)/2f
        val a = start ?: Offset(left,top)
        val b = end ?: Offset(left+dw,top+dh)
        val x0 = ((min(a.x,b.x)-left)/renderedScale).roundToInt().coerceIn(0,image.width-1)
        val y0 = ((min(a.y,b.y)-top)/renderedScale).roundToInt().coerceIn(0,image.height-1)
        val x1 = ((max(a.x,b.x)-left)/renderedScale).roundToInt().coerceIn(x0+1,image.width)
        val y1 = ((max(a.y,b.y)-top)/renderedScale).roundToInt().coerceIn(y0+1,image.height)
        return intArrayOf(x0,y0,x1,y1)
    }
    Column(Modifier.fillMaxSize().background(Night).statusBarsPadding()
        .navigationBarsPadding().padding(horizontal = edge), verticalArrangement = Arrangement.spacedBy(15.dp)) {
        Row(Modifier.fillMaxWidth().padding(top=15.dp),horizontalArrangement=Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Text("裁剪题目",color=Ink,style=MaterialTheme.typography.headlineSmall)
            TextButton(onClick = onExit) { Text("取消") }
        }
        Text("拖动框选题目，避免上传无关隐私内容。未框选时不可发送。",
            color=SoftText,style=MaterialTheme.typography.bodyMedium)
        Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(22.dp))
            .background(Color.White).onSizeChanged { area = it }) {
            Image(image.asImageBitmap(),null,Modifier.fillMaxSize(),contentScale=ContentScale.Fit)
            Canvas(Modifier.fillMaxSize().pointerInput(image) {
                detectDragGestures(onDragStart = { start=it;end=it }, onDrag={ change, _ ->
                    change.consume(); end = change.position
                })
            }) {
                val a=start; val b=end
                if(a!=null && b!=null) {
                    val tl=Offset(min(a.x,b.x),min(a.y,b.y))
                    val br=Offset(max(a.x,b.x),max(a.y,b.y))
                    drawRect(Color(0x553B1B75))
                    drawRect(Color(0x445DBCF5),topLeft=tl,size=Size(br.x-tl.x,br.y-tl.y))
                    drawRect(Color(0xFFB6D5FF),topLeft=tl,size=Size(br.x-tl.x,br.y-tl.y),
                        style=Stroke(width=2.6.dp.toPx()))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick={start=null;end=null},modifier=Modifier.weight(0.8f)) { Text("重选") }
            Button(onClick = {
                if (hasRect) { val r=pixelSelection();onCrop(r[0],r[1],r[2],r[3]) }
            },enabled=hasRect,modifier=Modifier.weight(1.4f)) {
                Icon(Icons.Rounded.Check,"裁剪"); Spacer(Modifier.width(6.dp)); Text("裁剪并识别")
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}
