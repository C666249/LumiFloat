# LumiFloat v0.5.3 · Compact Chat / Lattice Thinking

## 功能变更

- 浮窗结果页改为简约聊天面板：一个整合答案 / 原题 / 解析的可滚动回答气泡，追问单独显示为对话；Markdown 富文本能力延续。
- 删除结果页中重新截图、粘贴题目、切换模型 / 设置密钥的文字按钮，以及输入框上“独立学习提问”等标签。
- 截图、粘贴改为输入框上方右侧的精简双图标胶囊，输入框高度减小；新话题以小加号保留。
- 工具台四块卡片和备用截图维持，只移除居中的“自由提问”条。
- AI 等待用 3×3 九点 Orbit Lattice（移植自用户提供的 LatticeLoader）；完成后九点依次转绿，旁边显示本次实际用时，计时使用 monotonic elapsedRealtime，不伪造缓存调用时间。
- 悬浮球长按再拖入底部红色关闭区时触发短振动，松手后关闭悬浮球服务；普通单击 / 双击 / 拖动不受影响，可从主 App 重新打开。
- 浮窗窗口尝试启用 FLAG_LAYOUT_IN_SCREEN，以便在允许的设备上更贴近底部边界；系统手势导航区域仍由安卓系统管理，部分机型不能强行绘制覆盖。

## 安装兼容性

- Stable `applicationId=com.lumi.floatstudy`，versionName=0.5.3 / versionCode=15，保持现有数据库、SharedPreferences、API Key 存储和签名要求。
- 未新增外部网络/动画 SDK；新增 VIBRATE 普通权限供关闭区短振动。
- Beta 单独安装，applicationId=com.lumi.floatstudy.beta，versionCode=9。
- 源码 ZIP 不能代替 APK 或真机验证；当前环境无 Android SDK，故未执行 assembleDebug，也没有使用 GitHub 云端构建。用已保存的原签名在 Android Studio 编译覆盖安装 Stable。

## 实机复验建议

1. 首页 / 学习通中截图或粘贴试题，确认答案/原题/解析顺序与 Markdown 富文本。
2. 继续追问 / 点加号新话题 / 切换模型，确认历史上下文是否正确及新话题隔离。
3. 在结果浮窗慢速拖曳并暂停不同高度、快速甩动、手动收起，检查键盘和底部边缘。
4. 长按后移动至底部：区域变红、有一次短震动，放开后球体消失；普通拖动和松手离开关闭区不得消失。
5. 普通 AI 请求观察九点动态和耗时；结束后九点转绿；缓存回答不应显示虚构的计算用时。
