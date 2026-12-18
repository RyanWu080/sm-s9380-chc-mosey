# Galaxy S25 Ultra 国行 Quick Share 与 AirDrop 互传

国行 SM-S9380 保留 CHC 固件，实测可通过三星「快速分享」与 iPad（iPadOS 16.0）原生隔空投送双向收发文件，手机重启后仍可正常传输。

**[下载 v1.0.0 模块 ZIP](https://github.com/RyanWu080/sm-s9380-chc-mosey/releases/download/v1.0.0/SM-S9380-CHC-CZJ1-Mosey-MMRS-v1.0.0.zip)** · [排查与回滚](docs/troubleshooting.md) · [从原厂文件构建](docs/build.md)

## 安装（海外版快速分享，已实测）

适用于 system 和 vendor 均为 `S9380ZCUECZJ1` 的 SM-S9380。实测环境为 KernelSU Next 临时 Root、已启用 MMRS、SELinux Enforcing，已解除 GMS 国行限制且 Google Play 可用。

1. **手动安装三星海外版「快速分享」（必做）。** 用海外版 Quick Share APK（`com.samsung.android.app.sharelive`，实测取自 APKMirror）覆盖国行「S 互传」。在该 CHC 配置上，只有海外版提供 Google 账号和「与 Apple 设备分享」选项。
2. 在 KernelSU Next 管理器安装上方模块 ZIP。临时 Root 用户使用管理器的**模块软重启**。在 Termux 执行 `su -c 'service check com.google.android.moseyservice.IMoseyService/default'`，看到 `found` 即可继续。
3. 在 **Google Play** 更新 **Quick Share extension**（`com.google.android.mosey`）。基础版曾出现接收停在 0% 的问题。若无法直接更新，请见[应用路径排查](docs/troubleshooting.md)。
4. 在三星「快速分享」设置中开启「与 Apple 设备分享」。进入 **Quick Share extension → 应用权限**，允许「读取应用程序列表」和「附近的设备」。「位置信息」选 **「始终允许」** 并开启 **「使用精确位置」**。「照片和视频」选 **「始终全部允许」**。实测四项全部开启后，权限页显示「未拒绝任何权限」，不再弹出权限提示。

## 双向验证

- **三星 → iPad**：iPad 隔空投送选「所有人（10 分钟）」，三星从相册用快速分享发送一张图，在 iPad 接受并打开。
- **iPad → 三星**：三星停留在快速分享接收页，iPad 从照片选择「分享 → 隔空投送」，在三星接受并打开。

## 补充：国行 S 互传共存实验

希望保留国内互传联盟的用户，可搭配 Mosey 试用 [LSPosed 补充模块](sharelive-coexist/)。这条路线保留国行「S 互传」，跳过上方第 1 步。Google Quick Share、AirDrop 与互传联盟共存仍待真机验证。

## 待办

- [ ] [海外版「快速分享」自动更新](https://github.com/RyanWu080/sm-s9380-chc-mosey/issues/1)。Galaxy Store 更新可能覆盖回国行版，目前可跳过该应用的商店更新。Google Play 中的 Mosey 扩展应继续更新。
