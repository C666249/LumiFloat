package com.lumi.floatstudy.ui

import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*
import com.lumi.floatstudy.core.StudyEngine
import com.lumi.floatstudy.overlay.OverlayService

class PasteActivity : ComponentActivity() {
    companion object { const val EXTRA_TEXT="initialText" }
    private var content by mutableStateOf("")
    private var clipboardChecked=false
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        content=intent.getStringExtra(EXTRA_TEXT) ?: ""
        setContent {
            LumiTheme {
                Column(Modifier.fillMaxSize().background(Night).statusBarsPadding()
                    .navigationBarsPadding().padding(20.dp),verticalArrangement=Arrangement.spacedBy(15.dp)) {
                    Spacer(Modifier.height(10.dp))
                    Text("粘贴并编辑",style=MaterialTheme.typography.headlineMedium)
                    Text("请检查识别或复制的内容，再明确点击发送。",color=SoftText)
                    OutlinedTextField(value=content,onValueChange={content=it},
                        label={Text("题目内容")},modifier=Modifier.fillMaxWidth().weight(1f),
                        placeholder={Text("复制题目后打开此页面，或直接输入")})
                    Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick={readClipboard()},modifier=Modifier.weight(1f)) {
                            Icon(Icons.Rounded.ContentPaste,"读取剪贴板",Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp));Text("重新粘贴")
                        }
                        Button(onClick={
                            StudyEngine.solveText(content)
                            startService(Intent(this@PasteActivity,OverlayService::class.java)
                                .setAction(OverlayService.ACTION_SHOW_RESULT))
                            finish()
                        },enabled=content.isNotBlank(),modifier=Modifier.weight(1f)) {Text("发送解题")}
                    }
                    TextButton(onClick={
                        startService(Intent(this@PasteActivity,OverlayService::class.java)
                            .setAction(OverlayService.ACTION_RESTORE))
                        finish()
                    },modifier=Modifier.align(Alignment.CenterHorizontally)) {Text("取消并返回")}
                }
            }
        }
    }
    override fun onWindowFocusChanged(hasFocus:Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if(hasFocus && !clipboardChecked && intent.getStringExtra(EXTRA_TEXT)==null) {
            clipboardChecked=true
            readClipboardIfEmpty()
        }
    }
    private fun readClipboardIfEmpty() { if(content.isBlank()) readClipboard() }
    private fun readClipboard() {
        val mgr=getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        val text=runCatching { mgr.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString() }.getOrNull()
        if(!text.isNullOrBlank()) content=text
        else Toast.makeText(this,"剪贴板没有可用文字，可手动输入",Toast.LENGTH_SHORT).show()
    }
}
