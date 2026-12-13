# 识图链路：验证什么，不验证什么

## 原生协议与实现边界

- [Agnes 3.0 Flash 官方 Chat Completions](https://agnes-ai.com/zh-Hans/docs/agnes-30-flash)：`https://apihub.agnes-ai.com/v1/chat/completions`，模型 `agnes-3.0-flash`，Bearer，`messages` 中的 `text` 和 `image_url` 分块。文档图片例子为公网 URL，视频例子为 Data URI，**不是托管 JPEG Data URI 实测**。不为兼容把私人截图中转给公开图床，也不把开放权重 Preview 当作托管线上版本。
- [DeepSeek 官方视觉输入](https://api-docs.deepseek.com/guides/vision/)列出 `deepseek-flash` 与其旧视觉别名、JPEG Data URI；[Chat Completions](https://api-docs.deepseek.com/api/create-chat-completion/)定义终止原因和 JSON Output。原生图片接口与 OCR 工具不是一回事。普通文本模型不能因供应商品牌相同就被自动当成视觉模型。自定义兼容网关须用户单独启用图片能力并确认目的地。
- 两者使用 `stream:false`，返回完整回复后一次解析；不引入 SSE 半包执行或自造网络协议。`status/answer/question/analysis` 是 Lumi 要求返回的业务字段，不是供应商保证正确的字段。对已知 DeepSeek 视觉接口启用有文档的 JSON Output；Agnes 不强塞这一选项。不需要模型执行手机操作，因此不开放任意工具。
- 入口：`OverlayService.startCapture` 捕获一次授权 → `ScreenshotDecision` 路由 → `StudyEngine.startImages` 做批次、取消、重试和隔离 → `AnswerClient.solveImage` 处理 JPEG → `VisionWire` 原生 HTTP 请求和回执 → `AnswerParser.parseVision` 校验业务字段 → `History` 与 `OverlayPanel.ResultContent`。仅首次发送失败的单张图可以在同一目的地下手动重试。既有模型回执不再携带先前截图。
- 代码参照：[PAH v0.3 迁移契约](https://github.com/C666249/Personal-Agent-Harness/blob/233d8c836bcc4b2731f7de7f6aa9873d63db4c82/docs/adoption.md) 的 STUDY-01 分离用户标记、标准答案和推断；[FMV 发布契约](https://github.com/C666249/FMV/blob/add0851ee13f423c1d2bbe91f000f13aba7be743/design/app/release-and-preview-contract.md)、[连续动效](https://github.com/C666249/FMV/blob/add0851ee13f423c1d2bbe91f000f13aba7be743/design/shared/continuous-motion-contract.md)；[Nexa 163 图片回传处理](https://github.com/C666249/Nexa/blob/0f4ade1e5cf290770893c7757df2c1216d14c1a9/android/app/src/main/assets/nexa-agent.js#L609)。只适配本地需要的边界，不移植外部引擎，不修改这些仓库。

## 验收是分层的

1. **云端本地**：JDK 17、Gradle 8.11.1、SDK 35，`gradle --no-daemon :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest`。12 项离线 JVM 通过，单独在线用例默认跳过；`python3 -B tools/test_stable_channel.py` 2 项通过。它们验证行为和产物，不证明模型正确率。
2. **Android 16 AVD**：在 [Android 16 vision QA](https://github.com/C666249/LumiFloat/actions/workflows/android-vision-qa.yml) 使用全新的模拟器，测试进程启动后才绑定无障碍服务。用两张颜色、内容不同的合成屏幕实际点两次悬浮球，检查线上请求形成前的 JPEG 像素、次数、OCR 分支、显示顺序、历史回读和缓存清除。HTTPS 回包是测试替身；多次采样短时可见性不是 FPS 测量。失败时查 run 的仪测日志和截图，不能只看编译绿勾。禁止在个人装有数据的设备运行这份自动授权脚本。
3. **在线 Agnes**：仅在仓库所有者确认一次模型请求后，在受控 Environment `lumi-vision-test` 配置 Secret `AGNES_API_KEY`，从可信 main 手动触发 [one synthetic Agnes request](https://github.com/C666249/LumiFloat/actions/workflows/android-vision-live.yml)，勾选同意。凭据不进入 APK 或代码。JDK 生成带导航、时间和算式的单张 JPEG，不发用户截图、不写入正确答案。使用同一个生产模型名、端点、图片序列化与响应解析，检查算式、答案和非空解析。未设置、被跳过、网络失败、回包被截断或答案不符都不是验证成功；不自动重发。一道通过也不意味着所有题型都准。
4. **原签名与真机**：同一 main 提交的上两道执行门均成功后才允许正式签名工作流继续，还需历史签名证书、对应密钥和实际安装回归。核对手机的系统授权、后台恢复、夜间模式、长选项、数学图表、多题歧义、通知遮挡、取消、切换模型和失败重试。真实运行结果以具体 Actions 链接及手机验收为准。

## 0.5.10 候选记录（2026-12-13）

- 历史 Kotlin 回归：对上一步生成的 Debug 字节码运行 `bash tools/run_smokes.sh`，10 组通过（需 JDK 17、`GRADLE_HOME` 指向 Gradle 8.11.1）。首轮有一组 `SheetViewportSmoke` 仍预期高度 1/2，与 `SheetGestureSmoke`、[0.5.4 已确认规范](../RELEASE_NOTES_0.5.4.md) 及基线代码 3/5 矛盾。对齐 230–620 dp 限制，增加 25 种高度断言，保留原密度与连续性检查，未更改生产高度。
- [Android 16 测试分支通过记录](https://github.com/C666249/LumiFloat/actions/runs/49109225331)，[被测源码](https://github.com/C666249/LumiFloat/commit/faf4ee2fec7341efc00fbf6e1b9b9c6a25254fb3)。两次真实悬浮窗触摸均走 Android 无障碍截图。程序截获的两个 JPEG 具有对应的不同底色，检查结果 `Taps=2 frames=2 calls=2 OCR=0 history=2`。测试替身用颜色决定固定回复，屏幕文字与历史按答案 5 / 7、算式 2 + 3 / 8 − 1、解析依次核对；每个结果在短时间内采样 5 次。它不能判断模型是否读懂图片，也不是全面逐帧性能报告。
- 保留失败证据：[仪测启动后服务未绑定](https://github.com/C666249/LumiFloat/actions/runs/49107901660)、[首次点击后状态仍为空闲](https://github.com/C666249/LumiFloat/actions/runs/49108467326)、[窗口根生命周期缺失](https://github.com/C666249/LumiFloat/actions/runs/49108938263)。分别在全新测试设备内重绑服务，把悬浮球触摸归一到窗口根、修正应用缓存规范路径校验，并补齐 Compose 根生命周期。中间两个修正合并进同一候选，不能反推空闲问题的唯一原因。
- 以上记录限该 QA 提交，不能替代默认分支发布时对同一 SHA 的重新验收。此次未取用真实用户密钥，未验证线上 Agnes、原证书签发或实体手机。真机与正式发布以可核验的后续记录为准。
