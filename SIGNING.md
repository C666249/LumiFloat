# 0.5.10 · 当前签名流程

[实际发布入口](docs/GITHUB_ACTIONS_SIGNED_RELEASE.md) · [更新清单与系统安装器](docs/GITHUB_RELEASE_UPDATE.md)。下文为 0.5.7 首次导入的历史基线。

# Stable / Beta 签名与发布

本仓库导入的是 **LumiFloat 0.5.7 Stable 源码**，不是新的签名 APK。
Stable 包名 `com.lumi.floatstudy`，基线 `versionCode=19`、`versionName=0.5.7`。
即使已经有同名仓库或其他应用的密钥，也不视为本应用的签名证明。

遵循 [FMV 云端签名与渠道发布](https://github.com/C666249/FMV/blob/main/design/app/release-and-preview-contract.md)：

1. 从此前实际安装或发布的 **LumiFloat Stable APK** 读取签名证书 SHA-256（`apksigner verify --print-certs`）。只读 APK 即可获得公有指纹，不需要上传私钥。
2. 在受控环境核验候选旧密钥的公有证书与指纹完全一致。保留旧密钥的加密备份。**不生成替代旧 Stable 的新密钥，不复用其他 App、Beta、或 Actions 默认 Debug 密钥。**
3. 迁移签名时，把原密钥及口令存入受控的 GitHub Actions Environment Secrets，例如 `STABLE_KEYSTORE_B64`、`STABLE_KEYSTORE_PASSWORD`、`STABLE_KEY_PASSWORD`。源码、Git 历史、Pages、日志和公开附件不能包含这类内容；公有 SHA-256 指纹可以单独记录。
4. 正式发布须测试、构建和验证包名、签名、递增版本号、源码提交、APK 文件 SHA-256；分渠道使用独立 Release 标签和更新清单。只有资产可下载并比对通过后才更新正式渠道。用旧 APK 实测覆盖安装和数据保留，不要求先卸载。
5. 旧签名或旧 APK 未核验前，不启用 Stable 签发与更新入口。现有 Debug workflow 只供编译验证；它构建的 APK 不能承诺覆盖安装。

迁移来源的 ZIP SHA-256 为
`c1471af5ee3f4edbb49c0a2d57812a92b74e750c7775a4541acbe4c945494fc3`。
历史 `SHA256SUMS.txt` 保留为原源码交付记录；本次新增发布文档、Pages 及私钥忽略规则。
