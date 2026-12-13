# LumiFloat · GitHub Actions 构建与固定签名

仓库：`C666249/LumiFloat`。从 v0.5.8 开始采用 FMV-APP-RELEASE-001 的云端工作流。

## 两条流水线

1. `LumiFloat Android CI · Debug verification`：每次 `main` 的代码变更自动运行，或者 Actions 手动触发。编译 Debug、运行 JVM 单测、验证包名，上传测试 APK 及 SHA256。**Runner 每次可能使用不同 Debug 签名，绝不能用作 Stable 覆盖升级，也绝不能发布到正式更新频道。**
2. `LumiFloat Stable · Original-key signed release`：Actions 手动触发。必须事先提供原版签名密钥和当前已安装 APK 的签名指纹，**在构建前、构建后各比对一次**。若缺少签名信息、指纹不符、包名或版本有误即失败，不发布，不生成替代签名。

## 首次配置固定签名（仅仓库所有者操作）

先从手机中当前安装来源的 v0.5.7 APK / 原电脑中已安装成功的 v0.5.7 APK 获取公有证书 SHA-256；不要用其它 App、别的电脑新建的 debug.keystore 或随机生成的 JKS 取代它。

GitHub 仓库 → Settings → Environments → 新建 `lumi-stable-release`。在 Environment secrets 中配置：

- `STABLE_KEYSTORE_B64`：原始 keystore 文件的 Base64 文本（不是源码内容）。
- `STABLE_KEYSTORE_PASSWORD`：原 keystore 的 store password。
- `STABLE_KEY_ALIAS`：原签名 key alias；如果确实是 Android Studio 自带 debug keystore，通常为 `androiddebugkey`。
- `STABLE_KEY_PASSWORD`：原 key password。

在该 Environment 的 Variables 中配置 `STABLE_CERT_SHA256`：由原已安装 APK 经 `apksigner verify --print-certs` 得到的 **Signer #1 certificate SHA-256 digest**。公有证书指纹不属于私钥；仍必须来自真实安装包。

建议对 `lumi-stable-release` Environment 开启 required reviewers（仓库和账号允许时）。签名材料不在 Git、聊天、ZIP、Actions Artifact 或公开网页中保存；不要向 ChatGPT、Dot 等助手发送密码和 keystore。

## 执行

1. 先确保 Android CI 绿色，代码已在 `main` 且 app 的 `versionCode` 严格递增。
2. Actions → `LumiFloat Stable · Original-key signed release` → `Run workflow`。
3. 第一次可把 `publish` 选 **false**：只生成已验证原签名的 Release APK Artifact。对比证书和旧 APK，并在真机覆盖安装测试保留数据。
4. 验证后把 `publish` 选 **true**。相同标签已存在时拒绝覆盖，创建 Github Release 并上传 `LumiFloat-Stable-Vx.y.z-Release.apk` 与 `SHA256SUMS.txt`，App 内更新会读取 latest Release。
5. 下载实际发布 APK，再次独立核对 APK SHA-256 与证书。新版本在手机上通过系统安装器确认覆盖，检查 API Key、题目历史和无障碍设置。

**如果此前 v0.5.7 来自你原电脑的 Android Studio Debug 构建**，必须找到并固定那台电脑真正使用的 debug.keystore。把该原始文件作为云端 Release 的 key 是可以的，因为 Android 的更新身份证是证书，不是 APK 文件名或构建类型。没有原钥匙就无法制作可无损覆盖的云端 APK；CI Debug 构建仍可运行，但不能安装覆盖。

## 验收边界

Actions 成功编译不等于视觉模型在线接口已测试；签名验证通过不等于手机已完成安装；Release 创建成功不等于 App 已完成升级。上述三者必须分别验收。
