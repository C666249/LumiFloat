# Lumi 项目专属工作流

1. 开始工作前依次读：`App开发规范与交付标准.md`、本文件、`DELIVERY_RULE.txt`、`PROJECT_STATE.md`、`README.md` 和实际 Kotlin 源码。
2. 严格保持三个层级分离：`capture` (系统 MediaProjection + 裁剪)、`core` (ML Kit / AI / 历史 / Key)、`overlay`/`ui` (WindowManager + Compose)。
3. Android OS 权限为真实约束：不绕过 `FLAG_SECURE`，不伪造无障碍身份；MediaProjection 按新版系统规则征得逐会话同意。只有获得用户焦点时才主动读取剪贴板。
4. API 请求永远不硬编码密钥；在模型配置里 HTTPS 接入，保持可取消和报错，不自动从免费模型转向付费模型。提交裁剪原图前用户须主动启用。
5. 设计以随项目外部共享的 Apple Fluid App Design 4.0.0 与 Fluid Motion Vault 2.2.2 的行为原则为依据：状态语义先行、对象身份连续、降低动效适配、可靠触控目标。不要把技能压缩包或有额外授权限制的第三方源代码直接打进项目。
6. 每轮变更先修业务路径，接着优化动效，再做权限失败 / 网络故障 / 误触 / 取消 / 退回场景的回归。完成前在有安卓 SDK 环境真实 `testDebugUnitTest` 和 `assembleDebug`，有手机后再做真机权限和交互测评。
7. 每轮更新状态、变更日志、验证结果，分别独立交付 Stable/Beta 源码包；本轮为 Stable 源码更新，编译请复用已安装版本对应的签名；不同的云端临时 Debug keystore 与本机 keystore 不可互换。


## v0.2.0 新增强约束
- 单击截图经系统 MediaProjection 授权（唯一允许的短暂透明 Activity），后续裁剪、OCR 反馈、结果均在 TYPE_APPLICATION_OVERLAY 内完成。
- 长按工具台、双击粘贴、快速选模型不打开新 Activity；普通 X 不能 delete/re-add WindowManager 面板，不使用窗体动画或菜单 FLAG_SECURE。
- 在现有 Activity 强行调度到前台会破坏宿主应用的连续体验，应列为严重交互回归。
- 采用高对比浅色界面，流体动效节制，正文优先可读性；新图标保持 Stable/Beta 身份区别。
- APK 输出名必须含项目、版本和渠道，不再使用 app-debug.apk；GitHub artifact 路径同步检查。

## v0.3.0 体验与权限强约束
- Android 11+ 优先经用户单独知情授权的无障碍截图；只在主动点击时截图，不读取其他 App 无障碍文本，不自动监控。不可自动弹出 MediaProjection：备用只在菜单明确点击时启用。
- 结果 sheet 全展态最多约屏幕一半；向下拖动抓手露出可读答案预览，速度感知吸附+可打断的弹簧，点击预览回到半屏。收缩时复用现有 WindowManager surface。
- 首页无手动输入测试或虚构解题演示入口；悬浮台仍允许正式粘贴/编辑。
- Gooey/Rubber Tab 保持即时选择、无 Android 灰色矩形 Ripple 或多页 Crossfade 盖层，减少动效以提升阅读对比度。
