package com.lumi.floatstudy.core

import android.content.Context
import android.graphics.BitmapFactory
import android.os.SystemClock
import com.google.mlkit.vision.common.InputImage
import com.lumi.floatstudy.capture.ScreenQuestionExtractor
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object StudyEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var runJob: Job? = null
    private var generation = 0
    private var chatJob: Job? = null
    private var chatGeneration = 0
    lateinit var settings: SecureSettings; private set
    lateinit var history: History; private set
    private val _ui = MutableStateFlow(WorkUi())
    val ui = _ui.asStateFlow()
    private val client = AnswerClient()

    fun init(context: Context) {
        if (::settings.isInitialized) return
        settings = SecureSettings(context.applicationContext)
        history = History(context.applicationContext)
        _ui.value = WorkUi(selectedModel = settings.selected)
    }
    fun select(id: String) {
        if (_ui.value.stage == WorkStage.THINKING || _ui.value.stage == WorkStage.RECOGNIZING) cancel()
        if (_ui.value.chatLoading) {
            chatGeneration++
            chatJob?.cancel()
            _ui.value = _ui.value.copy(chatLoading = false, chatStartedElapsedMs = null,
                chatError = "模型已切换，请重新发送上一条提问")
        }
        settings.selected = id
        _ui.value = _ui.value.copy(selectedModel = id)
    }
    fun cancel() {
        generation++
        runJob?.cancel()
        chatGeneration++
        chatJob?.cancel()
        _ui.value = _ui.value.copy(stage = WorkStage.CANCELLED, error = "已取消本次解题",
            chatLoading = false, solveStartedElapsedMs = null, chatStartedElapsedMs = null)
    }

    fun cancelChat() {
        chatGeneration++
        chatJob?.cancel()
        _ui.value = _ui.value.copy(chatLoading = false, chatStartedElapsedMs = null, chatError = "已停止生成，可继续提问")
    }

    /** Clear only the active conversation; history answers and API keys are untouched. */
    fun startFreshChat() {
        generation++
        runJob?.cancel()
        chatGeneration++
        chatJob?.cancel()
        _ui.value = WorkUi(selectedModel = settings.selected)
    }

    /** Follow up with the prior question + answer + explanation, or start a clean study chat. */
    fun ask(question: String, freshTopic: Boolean = false) {
        val text = question.trim()
        if (text.isBlank()) return
        if (_ui.value.stage == WorkStage.RECOGNIZING || _ui.value.stage == WorkStage.THINKING) {
            _ui.value = _ui.value.copy(chatError = "请等待当前题目完成，再发送追问")
            return
        }
        chatJob?.cancel()
        val seq = ++chatGeneration
        val model = settings.models().firstOrNull { it.id == settings.selected }
        val base = if (freshTopic) WorkUi(selectedModel = settings.selected) else _ui.value
        if (model == null) {
            _ui.value = base.copy(chatLoading = false, chatError = "请先配置可用模型")
            return
        }
        val newTurns = (base.chatTurns + ChatTurn(ChatRole.USER, text)).takeLast(60)
        _ui.value = base.copy(chatTurns = newTurns, chatLoading = true, chatError = "",
            chatStartedElapsedMs = SystemClock.elapsedRealtime(), chatElapsedMs = null,
            selectedModel = model.id)
        val context = StudyConversation.messages(base.answer, newTurns)
        chatJob = scope.launch {
            try {
                val response = client.chat(model, settings.getKey(model.id), context)
                if (seq == chatGeneration) {
                    _ui.value = _ui.value.copy(chatTurns = (_ui.value.chatTurns +
                        ChatTurn(ChatRole.ASSISTANT, response)).takeLast(60),
                        chatLoading = false, chatError = "",
                        chatElapsedMs = _ui.value.chatStartedElapsedMs?.let {
                            (SystemClock.elapsedRealtime() - it).coerceAtLeast(0L)
                        }, chatStartedElapsedMs = null)
                }
            } catch (_: CancellationException) { }
            catch (e: Exception) {
                if (seq == chatGeneration) _ui.value = _ui.value.copy(chatLoading = false,
                    chatError = e.message ?: "发送失败，请检查网络或 API Key",
                    chatElapsedMs = _ui.value.chatStartedElapsedMs?.let {
                        (SystemClock.elapsedRealtime() - it).coerceAtLeast(0L)
                    }, chatStartedElapsedMs = null)
            }
        }
    }

    fun retryLastChat() {
        val current = _ui.value
        if (current.chatLoading || current.chatTurns.lastOrNull()?.role != ChatRole.USER) return
        val last = current.chatTurns.last().text
        _ui.value = current.copy(chatTurns = current.chatTurns.dropLast(1), chatError = "")
        ask(last)
    }
    fun clear() { startFreshChat() }
    fun showPast(answer: Answer) {
        cancel()
        _ui.value = WorkUi(stage = WorkStage.DONE, question = answer.question,
            answer = answer, selectedModel = settings.selected, fromCache = true)
    }
    fun solveText(question: String, image: String? = null) {
        val clean = question.trim()
        if (clean.isBlank()) {
            _ui.value = _ui.value.copy(stage = WorkStage.FAILED, error = "题目为空，请复制、输入或重新截图")
            return
        }
        chatGeneration++
        chatJob?.cancel()
        runJob?.cancel(); val seq = ++generation
        val model = settings.models().firstOrNull { it.id == settings.selected }
        if (model == null) {
            _ui.value = WorkUi(stage = WorkStage.FAILED, question = clean, error = "请先配置可用模型")
            return
        }
        val skipCache = (image != null && model.vision && settings.preferVision)
        if (settings.includeCache && !skipCache) {
            val cached = history.find(clean, model.id)
            if (cached != null) {
                _ui.value = WorkUi(stage = WorkStage.DONE, question = clean, answer = cached,
                    selectedModel = model.id, fromCache = true, screenshotPath = image)
                return
            }
        }
        _ui.value = WorkUi(stage = WorkStage.THINKING, question = clean,
            selectedModel = model.id, screenshotPath = image,
            solveStartedElapsedMs = SystemClock.elapsedRealtime())
        runJob = scope.launch {
            try {
                val result = client.solve(model, settings.getKey(model.id), clean,
                    if (model.vision && settings.preferVision) image else null)
                if (seq == generation) {
                    history.insert(result)
                    _ui.value = _ui.value.copy(stage = WorkStage.DONE, answer = result,
                        solveElapsedMs = _ui.value.solveStartedElapsedMs?.let {
                            (SystemClock.elapsedRealtime() - it).coerceAtLeast(0L)
                        }, solveStartedElapsedMs = null)
                }
            } catch (_: CancellationException) { /* user cancellation */ }
            catch (e: Exception) {
                if (seq == generation) _ui.value = _ui.value.copy(stage = WorkStage.FAILED,
                    error = e.message ?: "网络请求失败，请检查连接",
                    solveElapsedMs = _ui.value.solveStartedElapsedMs?.let {
                        (SystemClock.elapsedRealtime() - it).coerceAtLeast(0L)
                    }, solveStartedElapsedMs = null)
            }
        }
    }
    /** One full-screen screenshot is sent once to the selected vision model.
     * Never runs ML Kit OCR on this path; existing crop/OCR methods remain unchanged. */
    fun solveImage(path: String) {
        chatGeneration++
        chatJob?.cancel()
        runJob?.cancel()
        val seq = ++generation
        val model = settings.models().firstOrNull { it.id == settings.selected }
        if (model == null || !model.vision) {
            _ui.value = WorkUi(stage = WorkStage.FAILED, selectedModel = settings.selected,
                error = "当前模型不支持直接看图，请在工具台关闭直传或选择 Agnes 3 Flash")
            return
        }
        _ui.value = WorkUi(stage = WorkStage.THINKING,
            question = "正在从截图中定位题目…", screenshotPath = path, directImage = true,
            selectedModel = model.id, solveStartedElapsedMs = SystemClock.elapsedRealtime())
        runJob = scope.launch {
            try {
                val result = client.solveImage(model, settings.getKey(model.id), path)
                if (seq == generation) {
                    history.insert(result)
                    _ui.value = _ui.value.copy(stage = WorkStage.DONE, question = result.question,
                        answer = result,
                        solveElapsedMs = _ui.value.solveStartedElapsedMs?.let {
                            (SystemClock.elapsedRealtime() - it).coerceAtLeast(0L)
                        }, solveStartedElapsedMs = null)
                }
            } catch (_: CancellationException) { }
            catch (e: Exception) {
                if (seq == generation) _ui.value = _ui.value.copy(stage = WorkStage.FAILED,
                    error = e.message ?: "视觉搜题失败，请检查模型图片能力或切换 OCR",
                    solveElapsedMs = _ui.value.solveStartedElapsedMs?.let {
                        (SystemClock.elapsedRealtime() - it).coerceAtLeast(0L)
                    }, solveStartedElapsedMs = null)
            }
        }
    }

    fun recognizeAndSolve(path: String, autoScreen: Boolean = false) {
        chatGeneration++
        chatJob?.cancel()
        runJob?.cancel(); val seq = ++generation
        _ui.value = WorkUi(stage = WorkStage.RECOGNIZING, screenshotPath = path,
            selectedModel = settings.selected)
        runJob = scope.launch {
            val bitmap = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(path) }
            if (bitmap == null) {
                _ui.value = _ui.value.copy(stage = WorkStage.FAILED, error = "截图解码失败")
                return@launch
            }
            val image = InputImage.fromBitmap(bitmap, 0)
            val zh = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
            val latin = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            try {
                val a = async { zh.process(image).await().text.trim() }
                val b = async { latin.process(image).await().text.trim() }
                val z = a.await(); val l = b.await()
                if (seq != generation) return@launch
                val recognized = when {
                    z.any { it in '\u4e00'..'\u9fff' } -> z
                    l.length > z.length -> l
                    else -> z
                }
                val question = if (autoScreen) ScreenQuestionExtractor.extract(recognized) else recognized
                if (autoScreen && question.isNullOrBlank()) {
                    _ui.value = _ui.value.copy(stage = WorkStage.FAILED,
                        error = "未定位到完整题目。请关闭工具台的「自动识别题目」后手动框选。")
                } else if (recognized.isBlank()) {
                    val model = settings.models().firstOrNull { it.id == settings.selected }
                    if (settings.preferVision && model?.vision == true)
                        solveText("请识别截图中的完整题目和选项并解答；若无法辨认请说明。", path)
                    else _ui.value = _ui.value.copy(stage = WorkStage.FAILED,
                        error = "未识别出文字；可手动输入，或启用支持视觉模型的原图模式后重试。")
                } else solveText(question ?: recognized, path)
            } catch (_: CancellationException) { }
            catch (e: Exception) {
                if (seq == generation) _ui.value = _ui.value.copy(stage = WorkStage.FAILED,
                    error = "OCR 失败：${e.localizedMessage ?: "未知原因"}")
            } finally { zh.close(); latin.close(); bitmap.recycle() }
        }
    }
    fun rerun(withVision: Boolean? = null) {
        if (withVision != null) settings.preferVision = withVision
        val current = _ui.value
        if (current.directImage && current.screenshotPath != null) {
            solveImage(current.screenshotPath)
            return
        }
        // Re-run must bypass cache for a fresh attempt when user requests another answer.
        val oldCache = settings.includeCache
        settings.includeCache = false
        solveText(current.question, current.screenshotPath)
        settings.includeCache = oldCache
    }
}
