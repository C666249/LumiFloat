# 0.5.10 · 构建入口

**0.5.10（22）是新固定签名线的首版，不能直接覆盖旧签名或 Debug 安装。** 同包名旧版若有需要保留的内容，请先备份；卸载会清除本地历史和密钥。自这次首次安装起，后续同签名、更高版本的 Stable 才可在应用内覆盖更新。

请优先查看 [Actions 与固定签名](docs/GITHUB_ACTIONS_SIGNED_RELEASE.md)、[验证条件](docs/VISION_VALIDATION.md) 和 [0.5.10 说明](RELEASE_NOTES_0.5.10.md)。以下为早期版本的独立留档。旧版直传开关的默认值不是 0.5.10 的授权记录。

# v0.5.8 构建补充

- **保留签名**：用与你现有安装包一致的原始 keystore。Release 配置见 `docs/SIGNING_AND_RELEASE.md`。没有原签名密钥时，不能承诺可覆盖安装。
- **App 内更新**：需实际创建公开仓库、发布 Release tag 和原签名 APK；详见 `docs/GITHUB_RELEASE_UPDATE.md`。
- **本地构建**：Android Studio / JDK17 / SDK35，使用本机 Gradle 8.11.1 同步。未在当前环境完成 Android APK 编译。
- **视觉路径**：默认 Agnes 3.0 Flash（可识图）+ 工具台「视觉直传」开启。测试若网关拒绝图片，关闭它改用旧 OCR／框选。

---

# Lumi v0.5.0 · Android Studio 本机构建

1. 解压源码 ZIP，Android Studio 打开**含 `settings.gradle.kts` 的 `LumiFloat` 目录**。
2. 使用 JDK 17+、Android SDK 35，并让 Android Studio / 本机 Gradle 完成依赖同步。项目目标 Gradle 为 8.11.1、AGP 8.9.2、Kotlin 2.1.20。
3. 如果源码包中没有 `gradle-wrapper.jar`，这是当前离线基线的既有交付方式：可让已安装的 Gradle 8.11.1 执行 `gradle wrapper --gradle-version 8.11.1`，或在 Android Studio 使用本机 Gradle 同步后生成 wrapper。不要从不可信来源复制 wrapper JAR。
4. Stable Debug 默认输出名：`LumiFloat-Stable-V0.5.0-Debug.apk`。
5. **覆盖升级最重要：** 新 APK 必须继续使用与你手机现有 Stable 相同的签名，包名保持 `com.lumi.floatstudy`，本版 `versionCode=12`。签名不一致时不要为了测试直接卸载旧版，否则本机 API Key / 历史记录可能丢失。
6. 本轮明确不使用 GitHub/云端构建。当前执行环境缺 Android SDK/Gradle wrapper JAR，所以交付状态是“源码静态回归 + 独立 Kotlin 手势/几何测试通过”，不是“APK 已编译通过”。

## 本地检查

```text
python tools/verify_project.py
python tools/verify_v051.py
```

随后在 Android Studio 执行 Gradle Sync、`testDebugUnitTest`、`assembleDebug`。若出现 Compose API 编译错误，以实际错误行反馈即可继续修正。

## 真机重点

见 `SELF_TEST.md` 顶部 v0.5.0 清单，尤其验证：任意高度驻留、快速上下甩动、收起 Preview Surface 交接、输入法、不同屏幕宽度、无障碍截图与 MediaProjection 备用流程。


## v0.5.2 Stable（本机原签名升级）

使用原先成功构建 v0.5.1 的 Android Studio / 本地 signingConfig。applicationId 保持 `com.lumi.floatstudy`，versionCode=14，versionName=0.5.2。若之前使用 Debug 签名，请继续使用同一台机器的 `debug.keystore`；若旧版使用 Release keystore，则使用完全相同的 Release key。不要卸载旧版去解决签名冲突，否则可能丢失本机历史和加密密钥。

本轮未通过云端编译，也未提供 APK；只交付 Android Studio 源码。
