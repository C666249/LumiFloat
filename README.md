# LumiFloat 0.5.10 · 视觉识题

Android 悬浮学习助手。主页或悬浮工具台明确开启「视觉直传」后，单击悬浮球，读取当前屏幕并**只向授权目标发送这一张 JPEG**。不先跑 OCR，不必截完再去相册，不后台连续截图。可核对答案、识别题目与解析；也可选择自动 OCR、手动框选或相册批量分享。

[变更与使用方法](RELEASE_NOTES_0.5.10.md) · [协议与验证边界](docs/VISION_VALIDATION.md) · [隐私](PRIVACY.md) · [签名与云构建](docs/GITHUB_ACTIONS_SIGNED_RELEASE.md) · [应用内更新](docs/GITHUB_RELEASE_UPDATE.md)

**0.5.10（22）是新固定签名线的首版，不能直接覆盖旧签名或 Debug 安装。** 同包名旧版若有需要保留的内容，请先备份；卸载会清除本地历史和密钥。自这次首次安装起，后续同签名、更高版本的 Stable 才可在应用内覆盖更新。 [证书与安装说明](SIGNING.md)

源码版本不是正式签发证明。不要使用 CI Debug APK 覆盖或卸载原应用。以 [签名发布记录](https://github.com/C666249/LumiFloat/releases) 为准。

## 历史版本

- [0.5.9 · 识题回执与重试](RELEASE_NOTES_0.5.9.md)
- [0.5.8 · 视觉直传与更新基础](RELEASE_NOTES_0.5.8.md)
- [构建说明](BUILD.md)

## v0.5.7 历史更新
- 工具台新增「自动识别题目 · 免框选」开关，默认关闭；开启后单击直接整屏 OCR 识题，关闭继续手动框选。
- 无障碍启用状态与连接状态分离显示；服务暂时未连接不再误触发重复录屏授权。详见 `RELEASE_NOTES_0.5.7.md`。
- 悬浮球手势：单击截图、双击最近聊天、长按松手粘贴；长按拖入屏幕底部区域关闭。
- 保留既有 Stable/Beta 包名、AI 搜题及上下文处理。仅交源码。

## v0.5.4 快速说明
- 结果区每轮提问下方显示较小的九点思考计时；浮窗增至约屏幕 3/5。
- 长按悬浮球直至底部浅红删除区出现，再持续拖入，变红振动后松手关闭；静止长按松手打开工具台。
- 本版仅交源码。见 `RELEASE_NOTES_0.5.4.md`。

**v0.5.3：** 结果页使用紧凑聊天式布局和胶囊截图/粘贴入口；九点 LatticeLoader 状态及耗时；长按拖动悬浮球到底部关闭。详见 `RELEASE_NOTES_0.5.3.md`。

## 早期 Prism Competition Edition（历史记录）

**v0.5.2 新增：** 半屏顶部 App 入口，结果底部固定学习提问框，自动携带原题、答案、解析与最近多轮追问的上下文。支持自由提问和新话题隔离。`RELEASE_NOTES_0.5.2.md` 说明使用和边界。

**历史记录：v0.5.5 Stable。** LumiFloat 是一个 Android 原生悬浮学习助手：在当前学习 App 上方完成主动截图、OCR、AI 解题、答案解析、粘贴输入、模型切换与历史回看，不需要把用户反复带离题目现场。

## 这一版的设计目标

v0.5.0 不再把 Lumi 当成“功能设置页 + 悬浮弹窗”，而是作为一个完整产品重新组织。新的 **Lumi Prism** 视觉系统使用冷白珍珠材质、紫蓝极光、轻星尘、统一圆角与克制的弹性反馈；主 App、悬浮球、底部预览和答案 Sheet 使用同一套视觉与交互语言。

交互原则来自项目随附的 Apple Fluid App Design / Fluid Motion Vault 行为规范：直接操控时 1:1 跟手；弹簧只用于松手后的 settle；动画必须可中断；同一个对象在状态间保持身份；Reduced Motion 自动降级；视觉效果不替代状态语义。

## 核心使用方式

- **单击悬浮球**：优先使用已授权的无障碍主动截图；不可用时进入系统 MediaProjection 授权路径。
- **双击悬浮球**：直接打开最近聊天与当前答案面板。
- **长按悬浮球**：松手打开粘贴题目编辑面板。
- **拖动悬浮球**：移动并吸附屏幕边缘。
- **拖动 Sheet 顶部手柄**：位置 1:1 跟手；慢速松手保持任意高度；明确快速下甩才收成底部答案/工具预览，快速上甩回到完整工作高度。

## Prism 版主要变化

- 主控制台：品牌状态主视觉、权限就绪度、手势语言、当前任务状态。
- 历史：由普通列表重构为本机记忆流，强化题目/答案/模型层级。
- 模型中心：ACTIVE 状态、密钥状态、视觉能力、行为设置统一呈现。
- 悬浮工具台：四个高频动作采用 2×2 操作矩阵，系统截图作为备用通道单独放置。
- 结果：Answer / Question / Explanation 三段式结构，答案成为第一视觉焦点。
- 交互：保留 `FMV-STATUS-001` 状态形变和 `FMV-NAV-GOOEY-001` 液态选中对象语义；扩大手柄及右上控件触控范围。
- 性能：没有新增第三方动画/玻璃依赖，没有在 Overlay 上使用全屏实时模糊或 Shader。

## 构建与验证

以 [GitHub Actions](docs/GITHUB_ACTIONS_SIGNED_RELEASE.md) 为正式通道。当前开发和测试状态见 [PROJECT_STATE](PROJECT_STATE.md)，首次安装、后续同签名升级、真实联网和交互验收见 [SELF_TEST](SELF_TEST.md)。本地可复现：JDK 17、Android SDK 35、Gradle 8.11.1。

```sh
gradle --no-daemon :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
python3 -B tools/test_stable_channel.py
# GRADLE_HOME 指向 Gradle 8.11.1 安装目录，JAVA_HOME 指向 JDK 17
bash tools/run_smokes.sh
```

QA 分支的绿色记录只验证对应提交。主分支注册工作流、签名构建、Release 下载验证、手机覆盖安装是不同的步骤。不要把源码候选或 CI 的 Debug 包当作正式更新。
