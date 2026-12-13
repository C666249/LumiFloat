# LumiFloat · Android Actions 与签发

[固定证书从 0.5.10 / 22 开始](../SIGNING.md)。无论选择哪条路径，Debug 和未签名 APK 都不可安装或发布到更新渠道。不要上传私人密钥给聊天、代码、网页表单或未签名构建环境。

## 路径 A：Actions 构建，受控环境签名

1. 当前 main 的 [Android 16 QA](../.github/workflows/android-vision-qa.yml) 成功后自动触发 [未签名构建](../.github/workflows/android-unsigned-candidate.yml)，也可手动运行。后者再次检查当前 main 和同一提交的 QA，只读权限，不接触签名或模型密钥，不发 Release。使用 release 构建类型，输出 `*-UNSIGNED-CANDIDATE.apk`、`candidate.json` 与校验表；不是 Debug 包。
2. 从该成功运行的 GitHub 资产记录核对 ZIP 的 SHA-256，解压后执行 `sha256sum -c SHA256SUMS.txt`。逐项核对候选记录中仓库、main 完整提交、构建 run/attempt、QA run、包名、版本、文件大小及 SHA-256、[预期签名](../signing/STABLE_CERT_SHA256)。分支有新提交就停止重核。核验 [独立在线测试](VISION_VALIDATION.md) 的被测源码与当前提交一致；有变化应先重新实测。未签名构建成功**不**代表真实模型已验证。
3. 在受控环境单独用专用密钥签署该 APK；不传私钥给 Actions。SDK 35 先做 `zipalign -c -P 16 4`，再用 apksigner 进行 v2/v3 签名（minSdk 26，不签 v1/v4），不得修改其他内容。已签包按 `LumiFloat-Stable-V0.5.10-Release.apk` 规则放入空的 `out`。核对 APK 条目、包名、版本、非调试状态与单签名，见 [核验要求](SIGNING_AND_RELEASE.md)。
4. 只将独立读取的公有指纹赋给 CERT。以首版为例，仓库根目录执行以下命令；后续版本必须传入 `--previous 上版正式清单路径`，并与首版标签中的证书比对。摘要必须在签名之后计算。

```sh
python3 -B tools/stable_channel.py out C666249/LumiFloat "$SOURCE_SHA" 0.5.10 22 "$CERT"
(cd out && sha256sum LumiFloat-Stable-V0.5.10-Release.apk stable-update.json > SHA256SUMS.txt && sha256sum -c SHA256SUMS.txt)
```

5. 仅上传正式 APK、`stable-update.json`、`SHA256SUMS.txt` 到新标签的 Release 草稿。核对目标提交、重新下载三件并逐字节比对。确认无旧标签冲突、main 未改变后发布为 latest，再回读提交、公开渠道清单和正式 APK，并复核摘要与签名。不上传未签名资产。手机安装和数据保留仍需实测。

## 路径 B：已安全配置环境后的托管签发

[固定签发](../.github/workflows/android-stable-release.yml) 只在 main 通过同一 SHA 的 Android QA **和** [Agnes 真实测试工作流](../.github/workflows/android-vision-live.yml) 后才继续；独立在线试验不替代托管门禁。手动触发 `LumiFloat Stable · Pinned-key signed release`。默认不公开；确认发布才选 publish。使用受保护环境 `lumi-stable-release` 的四项 Secrets（`STABLE_KEYSTORE_B64`、`STABLE_KEYSTORE_PASSWORD`、`STABLE_KEY_ALIAS`、`STABLE_KEY_PASSWORD`）及变量 `STABLE_CERT_SHA256`。公有指纹、环境变量、签署证书、成包唯一证书必须一致。别无安全配置途径时用路径 A，绝不生成替代密钥或回退 Debug。
