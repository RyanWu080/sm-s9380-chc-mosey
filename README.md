# 国行 Galaxy S25 Ultra 与 Apple 设备互传

在 **SM-S9380（CHC）** 上安装 Mosey，用三星 Quick Share 与 Apple 设备的 AirDrop 互发文件。

**固件**　system 和 vendor 须同为 `S9380ZCUECZJ1` 或同为 `S9380ZCUFDZL4`。

**环境**　已启用 KernelSU Next 和 Magic Mount-rs（MMRS），已解除 GMS 国行限制，Google Play 可用。

## 安装

1. **安装 Mosey**　用 KernelSU Next 安装[最新版模块 ZIP](https://github.com/RyanWu080/sm-s9380-chc-mosey/releases/latest)，重启生效。临时 Root 用「模块软重启」。升级可直接覆盖，保留扩展和修补 APK，并[检查旧挂载是否已撤下](docs/troubleshooting.md#升级后检查相机和服务)。
2. **选择一种分享方式**
   - **A · 保留国行「S 互传」**　安装 [S 互传共存 v1.1.0](https://github.com/RyanWu080/sm-s9380-chc-mosey/releases/download/sharelive-v1.1.0/ShareLive-Coexist-v1.1.0.apk)，在 LSPosed 或 Vector 中启用「S 互传共存实验」，只勾选「S 互传」。强行停止 S 互传后重新打开。[适配版本与升级说明](sharelive-coexist/)
   - **B · 换用海外版「快速分享」**　用三星海外版 Quick Share APK（`com.samsung.android.app.sharelive`）覆盖安装。常规使用无需 LSPosed。跳过 Galaxy Store 对该应用的更新，以免换回国行版。若「连接至 Windows」阻止 Apple 分享，可选装 [海外版 Windows 共存模块](sharelive-windows/)，需要 LSPosed 或 Vector。
3. **开启互传**　在 [Google Play](https://play.google.com/store/apps/details?id=com.google.android.mosey) 更新 **Quick Share extension**。允许读取应用列表、访问附近设备和全部照片与视频，始终允许精确定位。打开分享设置，开启「与 Apple 设备分享」。

**从测试版升级**　国行 13.9.10.5 的 Windows 共存与接收可见范围同步已合入共存 APK。请停用独立的「快速分享与 Windows 共存测试」，覆盖安装新版共存 APK，无需重装 Mosey。

**测试**　Apple 设备将隔空投送设为「所有人（10 分钟）」，三星打开 Quick Share 接收页，双方各发一张照片。

[排查与回滚](docs/troubleshooting.md) · [构建与发布](docs/build.md)
