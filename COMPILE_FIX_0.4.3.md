# v0.4.3 本地编译修复

本次仅在 `OverlayPanel.kt` 增加 `import androidx.compose.ui.graphics.graphicsLayer`，解决两处 `.graphicsLayer { alpha = ... }` 未解析引用引发的 8 条连锁 Kotlin 编译错误。

- **不改包名**：`com.lumi.floatstudy`
- **不改版本**：`versionName=0.4.3` / `versionCode=10`
- **不改签名配置、依赖或 UI 业务逻辑**。
- 建议使用单文件热修复：覆盖原工程中的同路径 Kotlin 文件，直接重新 Build APK，通常无需重新 Gradle 同步。
- 已进行专项静态检查，但当前无 Android SDK，尚未执行整套 Android 编译或手机测试。
