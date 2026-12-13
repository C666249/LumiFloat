## v0.5.10 · Stable 源码候选（versionCode 22）

- 基于 GitHub main `c34ae994158630ea76614b694a467867f5c6d5a6`；完整保留既有手势、Stable 包名、历史与 Android Keystore 存储。直传升级为按模型与 HTTPS 地址显式授权，单张失败的手动重试有时限；增加批量分享和取消清理。
- 识题仍按答案、题目、解析排序。去掉重复题干与延迟跳转。光点、快速吸边与切页减少闪动，不以此宣称真机流畅度。
- [协议与验证](docs/VISION_VALIDATION.md)、[变更](RELEASE_NOTES_0.5.10.md)、[发布条件](docs/GITHUB_ACTIONS_SIGNED_RELEASE.md)。Debug 构建与离线结果不能替代真实 Agnes 和新签名首装与后续覆盖。
- 0.5.10 建立新签名线，不能覆盖旧签名应用。签发前核对同源 Android 仪测、真实 Agnes 单张合成题和固定证书。[签发规范](SIGNING.md)。任何未验证环节不得声称已发布。

## v0.5.9 · source iteration (versionCode 21)
- Based on 0.5.8 online commit 63c98a470d3f5ed34c08e2b73d25f38871a6fd6f; preserve capture gestures, overlay, storage, app identity and original-key release pipeline.
- Direct image response now uses explicit status, required fields and normal finish reason; ambiguous/unreadable/uncertain/malformed replies fail without recording an answer. Retry sends the same screenshot instead of a placeholder text.
- Explicitly shared screenshots route directly when overlay permission and vision mode are available, otherwise preserve crop.
- Display true request state and label model inference; no simulated OCR or internal thought. Existing lattice retained.
- Version display and debug artifact names follow actual build version. CI and actual Agnes / device validation are separate; no claim of signed release until certificate match.
- FMV release-and-preview-contract, continuous-motion-contract and Personal Agent Harness v0.3 adoption STUDY-01: incremental native adaptation; not a full Harness runtime integration.

## 当前版本：v0.5.7（stable，源码交付）
- 工具台默认关闭的「自动识别题目」开关；开启后单击截图直接 OCR 提题并沿用旧解题链。
- 无障碍已授权但服务暂时断连时不再触发逐次录屏授权；荣耀系统实际禁用无法由应用自动重新开启。
- 包名和原有签名配置不变；未云端构建，等待真机验证。

## 当前版本：v0.5.6（仅悬浮球手势映射调整）
- 单击截图／双击最近聊天结果／长按松手粘贴题目；长按拖到底部删除保留。
- v0.5.5 的 AI/OCR/聊天数据链路及悬浮动画不变。
- 本机同签名构建，不进行云端 APK 构建。

## 当前版本：v0.5.5（源码交付，Android APK 未编译验证）
## v0.5.5
- 长按删除区仅在真实进入底部范围时显示；思考耗时与小星光合并，结果一出现即定位答案。

## 当前版本：v0.5.4（源码交付，未完整 Android 编译）
- 搜题请求链保持 v0.5.2 相关逻辑；仅 UI 和 Overlay 交互微调。
- 进入目标区红色+振动的 OEM 真机行为待核验。

## 当前版本 v0.5.3 Stable（versionCode 15）
- 结果页聊天布局/小号输入框/胶囊截图粘贴入口；九点思考动画/耗时；长按拖动关闭球体。
- Stable applicationId 与存储结构保持；仅本机签名才能覆盖升级。
- 未进行 Android 完整编译或真机校验，须在 Android Studio 进行。

## v0.5.2 · 学习问答

新增顶部 App 入口、结果页固定提问框、会话上下文追问和新话题模式；详细见 `RELEASE_NOTES_0.5.2.md`。保留 Stable 包名，需原签名本机构建。

# LumiFloat · 当前状态

## v0.5.0 Stable · Prism Competition Edition

- **Stable identity**：`applicationId=com.lumi.floatstudy`，`versionCode=12`，`versionName=0.5.0`。继续使用原 Stable 的同一签名构建，才能覆盖安装并保留历史记录/API Key。
- **平台/架构**：Kotlin + Jetpack Compose + WindowManager Overlay + ML Kit OCR + OpenAI-compatible AI client。`capture` / `core` / `overlay` / `ui` 分层未改变。
- **核心体验**：单击悬浮球截图，双击粘贴，长按工具台，拖动悬浮球吸边；结果/工具/粘贴/设置 Sheet 继续支持 1:1 跟手、任意高度驻留、快速下甩预览、快速上甩展开。
- **本轮完成**：建立 Lumi Prism 视觉系统；重构控制台、权限状态、手势说明、历史流、模型中心；重构 Overlay 工具矩阵、输入页、模型路由器和 Answer/Question/Explanation 结果层级；扩大关键触控热区；保留 FMV 状态形变与液态 Tab。
- **v0.4.4 稳定机制继续保留**：独立预挂载 102dp Preview Surface、双帧渲染交接、generation guard；完整主窗在最终收起交接前不执行末帧 WindowManager 缩放。
- **数据兼容**：`lumi_v1` SharedPreferences、Android Keystore alias `LumiApiKeyV1`、模型 JSON、历史/缓存读取路径未重命名。
- **本地已执行**：`tools/verify_project.py`、v0.4.4 结构回归、SheetPhysics/SheetViewportGeometry/SheetHandoff 独立 Kotlin smoke tests。
- **当前未验证**：此运行环境没有 Android SDK / Gradle wrapper JAR，未执行 `assembleDebug`；没有真实手机/OEM WindowManager 合成、IME、无障碍截图与 MediaProjection 实测，因此不能宣称真机完全无闪烁或零掉帧。
- **下一步真机重点**：快速反复收展、任意中间高度停驻、预览交接、输入法下收起、48dp 头部按钮、40dp 拖拽热区、不同尺寸屏幕的信息密度与高刷新率表现。
