# LumiFloat v0.5.1 · Markdown Result Rendering

本版本仅调整搜题结果文本输出，不修改悬浮窗手势、截图链路、模型管理、页面结构或视觉系统。

- `答案` 与 `解析` 改为 Compose 原生 Markdown 富文本渲染，不再直接显示 `**`、`*`、反引号等原始标记。
- 支持标题、粗体、斜体、粗斜体、删除线、有序/无序列表、引用、行内代码、代码块、链接文本与分隔线。
- 保留 Lumi Prism 原有卡片、字号、颜色和展开动画，不引入 WebView 或新的第三方 Markdown 依赖。
- 调整模型输出格式提示，允许在 JSON 的 `answer` / `analysis` 字段中使用 Markdown，但禁止在 JSON 外包代码围栏。
- Stable 包名保持 `com.lumi.floatstudy`；versionCode 13 / versionName 0.5.1。
