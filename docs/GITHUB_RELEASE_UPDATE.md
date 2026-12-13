# 应用内升级与验收

入口为 Lumi 首页 → 应用内更新。**0.5.10（22）是新固定签名线的首版，不能直接覆盖旧签名或 Debug 安装。** 同包名旧版若有需要保留的内容，请先备份；卸载会清除本地历史和密钥。自这次首次安装起，后续同签名、更高版本的 Stable 才可在应用内覆盖更新。

1. `GET https://api.github.com/repos/C666249/LumiFloat/releases/latest` 定位已发布的版本。可在空闲状态编辑来源，修改后必须重新检查。没有公开 Release、仅有 Debug 或网络失败，不显示“已是最新”。
2. 只接受正式 `vX.Y.Z` 的唯一 `stable-update.json` 和 `LumiFloat-Stable-VX.Y.Z-Release.apk`，下载地址必须精确指向同一仓库、同一标签。TLS 跳转限制为 GitHub 发布资产 CDN。清单声明 schema、repository、channel、packageName、sourceBranch、sourceCommit、版本名/码、tag、apkUrl、字节数、sha256 与 certSha256。以 `tools/stable_channel.py` 为生成参考，不接受没有 APK 摘要的清单。
3. 基于收到的字节显示一位小数进度；私有缓存、250 MiB 上限。要求清单摘要、实际字节/长度、APK 包名、版本名、递增版本码和当前安装签名证书全部吻合；GitHub 提供摘要时也必须一致。客户端验证清单里的提交格式，Tag 与提交的实际绑定在发布工作流核对。不能把 GitHub 元数据当作私钥签名证明。
4. 点击「安装更新」时重新校验文件、包名、版本、签名。Android 要求在「安装未知应用」中授权时按提示授权，返回后再次点击。通过 Android PackageInstaller 写入期间再次核验摘要，fsync 后删除缓存，未提交会话放弃；系统确认前只显示“已交给系统”，不是安装成功。失败或取消可重新检查。进程中断后在下次启动或检查更新时清理残留。
5. 实测至少包括：非本仓库地址、伪造来源、清单不全、哈希不符、同长度文件被替换、签名/版本/包名不符、安装取消、未授权、弱网中断、覆盖安装后核对 Key 和历史数据。当前 JVM 测试仅覆盖格式/身份/字节校验，不替代真正的 APK 签名覆盖与系统安装器测试。

[固定签名与 Actions 配置](GITHUB_ACTIONS_SIGNED_RELEASE.md) · [视觉问答验证](VISION_VALIDATION.md)
