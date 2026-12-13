# GitHub 应用内升级：功能边界与验收

**入口**：Lumi 首页控制台底部 → 应用内更新。

- 更新源 `C666249/LumiFloat` 为**预设目标名**，不是对当前仓库已经存在的承诺。可以通过右侧「来源」编辑 `owner/repo`。
- `GET https://api.github.com/repos/{owner}/{repo}/releases/latest` 查找公开、非草稿、非预发布 Release；未建仓库或私有仓库时明确报告。
- 只接受最新版本中具有 `Stable`/`Beta` 标识、非 `Debug`、`.apk` 后缀的 Release APK；只接受 `https://github.com/.../releases/download/...` 地址。
- 下载流式写入私有 `cache/updates/`，有长度与 250 MB 安全限制，显示实际百分比；检查 GitHub `sha256:` 资产摘要（如提供）；检查 Android 包名、版本码、实际签名指纹是否与安装版本一致。
- 安装通过 Android 系统的安装器完成，可能需要用户对本 App 授权安装未知应用；无静默安装、无自动卸载、无跳过用户确认。
- 下载或校验失败只提示真实原因，不能把网络层成功说成安装成功。

## 必须真机验证

- 仓库尚未建立、仓库私有、没有 Release、只有 Debug APK、离线与限流：明确报错。
- 正常 Release 下载 0→100%，下载中后台/前台切换、弱网中断；失败后可重试。
- 旧包/相同版本、错误包名/错误签名 APK：必须拒绝交给系统安装。
- 正确签名、版本更高的 APK：系统安装界面出现，用户确认后覆盖，保留历史、API Key 和无障碍设置。
- 荣耀 MagicOS 的未知来源授权、通知及安装完成后返回 App 的行为。

代码未经过真实 GitHub Release 和实体设备安装验证，验证后才能宣称更新链路完整通过。
