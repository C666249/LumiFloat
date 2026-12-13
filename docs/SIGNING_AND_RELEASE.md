# 固定身份与分离签发

0.5.10（22）建立全新的 LumiFloat Stable 签名，公开指纹见 [固定证书](../signing/STABLE_CERT_SHA256)。旧版与它不存在签名承接关系。首次安装和后续升级的区别见 [安装说明](../SIGNING.md)。

- 只在受控签名环境或配置好的受保护 GitHub Environment 使用这一把专用私钥。私钥和口令分开保管；应另做安全备份，不得进入仓库、日志、CI 候选、网页表单或 Release。若遗失或指纹不符，暂停发布，不重新生成。
- 证书核对：对已签 APK 执行 `apksigner verify --verbose --print-certs 文件.apk`，要求完整性通过且只有一个 Signer，SHA-256 与公开指纹完全一致；`aapt dump badging 文件.apk` 核对包名、版本、非 Debug。核查 APK 文件 SHA-256 时不能拿证书指纹比。
- 0.5.10 之后核对首个正式标签下的证书文件和上一个 Stable 的 `stable-update.json`。不能只把仓库变量改成另一把密钥继续发布。保护 main 和发布标签，不改写历史。新签名线首次安装完成后才谈得上同签名覆盖。

[两条可用流程与发布检查](GITHUB_ACTIONS_SIGNED_RELEASE.md)
