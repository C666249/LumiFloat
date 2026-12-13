# LumiFloat v0.4.2 编译修复说明

本次仅修复 `app/src/main/java/com/lumi/floatstudy/ui/Visuals.kt` 的一处 Compose API 参数名：

```diff
- start = tail, end = Offset(x,y), width = 1.25.dp.toPx(),
+ start = tail, end = Offset(x,y), strokeWidth = 1.25.dp.toPx(),
```

- 用 VisualsHotfix ZIP：解压后复制 `app` 文件夹到已有 **v0.4.2** 工程，允许同名文件覆盖。
- 用完整源码 ZIP：直接使用 `LumiFloat` 内工程。若原工程已设置本地签名，不要覆盖本机 keystore 或修改签名配置。
- 版本名 0.4.2、versionCode 9、Stable 包名保持不变。
- 本轮没有云端构建或真机测试，请在原 Android Studio 环境重新 Build APK。
