# Galaxy S25 Ultra 国行 Quick Share 与 AirDrop 互传

**保留国行 Quick Share（「S 互传」），搭配 Mosey ZIP 和 LSPosed 模块 APK 即可，无需安装海外版 Quick Share。** 本项目已在国行 SM-S9380 与 iPad（iPadOS 16.0）之间实测原生双向传输，手机重启后仍可正常传输。

[下载 Mosey ZIP](https://github.com/RyanWu080/sm-s9380-chc-mosey/releases/download/v1.0.0/SM-S9380-CHC-CZJ1-Mosey-MMRS-v1.0.0.zip) · [下载 LSPosed 模块 APK](https://github.com/RyanWu080/sm-s9380-chc-mosey/releases/download/v1.0.0/ShareLive-Coexist-v1.0.0.apk) · [排查与回滚](docs/troubleshooting.md) · [从原厂文件构建](docs/build.md)

## 安装

适用于 SM-S9380 国行 CHC，system 和 vendor 均为 `S9380ZCUECZJ1`。需启用 KernelSU Next、MMRS 和支持传统 Xposed API 82 的 LSPosed，解除 GMS 国行限制并确保 Google Play 可用。

当前 APK 适配国行 S 互传 **13.9.10.5** 和 **13.8.52.3** 的指定版本码。[查看版本要求与模块日志](sharelive-coexist/)

1. **安装 Mosey ZIP**。在 KernelSU Next 管理器安装 ZIP。临时 Root 用户使用管理器的**模块软重启**。在 Termux 执行 `su -c 'service check com.google.android.moseyservice.IMoseyService/default'`，看到 `found` 即可继续。
2. **启用 LSPosed 模块**。安装上方 APK，在 LSPosed 中启用「S 互传共存实验」，作用域只勾选 **S 互传**（`com.samsung.android.app.sharelive`）。强行停止 S 互传后重新打开。
3. **更新 Google 扩展**。在 Google Play 更新 **Quick Share extension**（`com.google.android.mosey`）。基础版曾出现接收停在 0% 的问题。若无法直接更新，请见[应用路径排查](docs/troubleshooting.md)。
4. **授予扩展全部权限**。进入 **Quick Share extension → 应用权限**，允许「读取应用程序列表」和「附近的设备」。「位置信息」选 **「始终允许」** 并开启 **「使用精确位置」**。「照片和视频」选 **「始终全部允许」**。权限页应显示「未拒绝任何权限」。
5. 打开国行「S 互传」设置，开启 **「与 Apple 设备分享」**。

## 双向验证

- **三星 → iPad**　iPad 隔空投送选「所有人（10 分钟）」，三星从相册用 S 互传发送一张图，在 iPad 接受并打开。
- **iPad → 三星**　三星停留在 S 互传接收页，iPad 从照片选择「分享 → 隔空投送」，在三星接受并打开。
