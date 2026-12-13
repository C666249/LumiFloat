# LumiFloat v0.5.8 起 · 固定签名与长期覆盖升级

> **先核对当前已安装 APK 的证书，再设置签名。** 同一 `applicationId` 只是必要条件，Android 覆盖安装还必须使用原签名证书，并且 `versionCode` 递增。不能生成新钥匙后声称可以无损覆盖旧版。

## 现有安装：务必先查是哪把钥匙

1. 用原来成功构建 v0.5.7 的 **同一台电脑 / 同一 Android Studio 配置**。如果原来安装的是 Debug APK，通常签名是 `~/.android/debug.keystore`（Windows 为 `%USERPROFILE%\.android\debug.keystore`）。Android Studio 自动生成的 Debug 密钥因机器而异，**不要重建、删除或借用其他人的 debug.keystore**。
2. 若原来安装的是自行签名的 Release APK，找到你原来的 `.jks`、`.keystore` 或 `.p12`，不要生成替代品。
3. 使用 Android SDK 的 `apksigner verify --print-certs 已安装版本.apk`，记下 `Signer #1 certificate SHA-256 digest`。对将要发布的 `Release.apk` 执行相同命令，**SHA-256 必须完全一致**。
4. 如果你只有手机安装包但没有原签名私钥，可读取证书来比对，但**无法从 APK 提取原私钥**；必须找回原来的签名文件。不能承诺用新密钥覆盖原有安装。

## Android Studio 复用原私钥（推荐）

本工程不会在 Git、APK、ZIP 或 GitHub Actions 中内置私钥。以下值只在本机提供：

| Gradle 变量 | 内容 |
|---|---|
| `LUMI_STORE_FILE` | 已有 keystore 的**绝对路径** |
| `LUMI_STORE_PASSWORD` | 原 keystore 密码 |
| `LUMI_KEY_ALIAS` | 原密钥别名 |
| `LUMI_KEY_PASSWORD` | 原别名的密钥密码 |

**用系统环境变量**提供这些值，或写入**电脑本地**的 `~/.gradle/gradle.properties`（Windows `%USERPROFILE%\.gradle\gradle.properties`，切勿放项目目录或提交）：

```properties
LUMI_STORE_FILE=C:/Users/your-account/.lumi-signing/original.jks
LUMI_STORE_PASSWORD=YOUR_OWN_SECRET
LUMI_KEY_ALIAS=YOUR_EXISTING_ALIAS
LUMI_KEY_PASSWORD=YOUR_OWN_SECRET
```

配置后运行 `gradlew.bat :app:assembleRelease`。仓库内 `app/build.gradle.kts` 使用这四个参数签署 **Release**，并在缺失参数/文件时阻止交付。Debug 构建仍采用 Android Studio Debug 签名，不会因为 Release 参数而自动改变。

**如果历史 v0.5.7 用的是 Debug 签名**：可以安全地备份那份 debug.keystore 并作为这个 Release 签名配置的原始 keystore（别名通常 `androiddebugkey`）；Android 看的是证书签名是否一致而非 buildType。再次强调：该文件必须是**原来那台电脑上确实用于安装的同一个文件**，并使用对应原密码。建议将它另存为离线加密备份，并测一次证书指纹。

**首次从零建立新产品** 才生成新 release key，此步骤不适用于已有安装包的无损升级。不要把私人签名文件与密码一起上传 GitHub、发送给 Dot/Work 或放进 Actions secrets 未经确认。

## 版本和包名

- Stable 始终 `com.lumi.floatstudy`。当前源码 v0.5.9 对应 `versionCode=21`；下一版必须大于 21。
- Beta 始终 `com.lumi.floatstudy.beta`；与 Stable 独立安装与独立历史。Beta v0.5.8 对应 `versionCode=14`。
- 先 `testDebugUnitTest`，再从本机签名构建、比对 SHA-256、真机覆盖升级。切勿为了排查签名卸载旧版：原有 AES-GCM 保护的 API Key 可能随 Android Keystore 清除。

## GitHub Release 发布规范

1. Dot 建好仓库后，主分支存**源码**。不要上传密钥、用户 API Key、缓存截图或未脱敏的真实题目。
2. 每次 Git tag：`v0.5.8`、`v0.5.9`……。发布同名非 prerelease GitHub Release。
3. 只把由上述**固定私钥签署**的 `LumiFloat-Stable-V0.5.8-Release.apk` 上传为 Release 资产。Beta 也可以同一 Release 添加匹配 Beta 包名和签名的 `LumiFloat-Beta-V0.5.8-Release.apk`。
4. 完成后打开 Lumi 首页 → **应用内更新** → 检查更新。应用会从 `GitHub Releases/latest` 查找版本和正式 APK，并下载、校验后调用系统安装器。不能静默覆盖安装，也不会绕过 Android 安装确认。
5. 应用更新器默认仓库 `C666249/LumiFloat`，可以点「来源」改为 Dot 建立的实际仓库名。**公开 Release 不需要将 GitHub PAT 放进 APK；私有仓库默认不能用于此无凭据更新方案。**
6. 更新器比对包名、`versionCode` 与系统当前 APK 的签名证书；有 SHA-256 asset digest 时额外校验下载哈希。校验失败绝不发起系统安装。

## 后续不可动的约束

- 不更换 Stable / Beta 的 applicationId、原始签名、持久化存储命名。
- 只在真实需要时迁移数据库及 API Key；不为了 UI 变化清空历史。
- GitHub Actions 正式发布仅使用历史原签名，经证书指纹门禁后签署。普通 Debug CI APK 不可用于覆盖旧版；参考 docs/GITHUB_ACTIONS_SIGNED_RELEASE.md。
