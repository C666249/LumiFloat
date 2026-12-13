# LumiFloat Stable · 固定签名从 0.5.10 开始

**这是新签名线的首次安装，不是旧版覆盖包。** 包名仍为 `com.lumi.floatstudy`，首次正式版本 0.5.10 / 22。Android 不接受同包名、异签名的覆盖。旧版如有要保留的记录请先自行备份；卸载会清空本地历史和受系统保护的密钥，需要重新配置。不要为排错自动卸载。

[Stable 公共证书 SHA-256](signing/STABLE_CERT_SHA256)：
`e814018e0664e1af5d9fa564072be1d8ffd6c04a3339df1bb2b7121e950b4187`

后续只接受此证书、同包名、版本名与版本码均递增的正式资产。证书指纹不是 APK 文件摘要，也不是私钥。Debug、未签名候选、Beta、其他应用的签名均不可代替该身份。

[构建与发布](docs/GITHUB_ACTIONS_SIGNED_RELEASE.md) · [证书核验](docs/SIGNING_AND_RELEASE.md) · [应用内更新](docs/GITHUB_RELEASE_UPDATE.md)
