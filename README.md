# Galaxy S25 Ultra 国行 Quick Share 与 AirDrop 互传

保留国行 CHC 固件，三星 Quick Share 可与 Apple 设备原生隔空投送。已在 SM-S9380 与 iPad（iPadOS 16.0）之间实测双向传输，手机重启后仍可正常使用。

**两条安装路径任选其一。** 两条都需要 Mosey ZIP 和 Google Play 上的 Quick Share extension，只有路径 A 需要 LSPosed。

## 1. 安装 Mosey（两条路径共用）

适用于 system 和 vendor 均为 `S9380ZCUECZJ1` 的 SM-S9380。需启用 KernelSU Next 和 MMRS，解除 GMS 国行限制并确保 Google Play 可用。

在 KernelSU Next 管理器安装 [Mosey ZIP](https://github.com/RyanWu080/sm-s9380-chc-mosey/releases/download/v1.0.0/SM-S9380-CHC-CZJ1-Mosey-MMRS-v1.0.0.zip)。临时 Root 用户使用管理器的**模块软重启**。在 Termux 执行以下命令，看到 `found` 后继续。

```sh
su -c 'service check com.google.android.moseyservice.IMoseyService/default'
```

## 2. 选择 Quick Share 安装路径

### 路径 A · 保留国行「S 互传」，安装应用修补模块

1. 确认 LSPosed 支持传统 Xposed API 82，国行 S 互传为 **13.9.10.5** 或 **13.8.52.3** 的[适配版本](sharelive-coexist/)。
2. 安装 [ShareLive-Coexist 修补 APK](https://github.com/RyanWu080/sm-s9380-chc-mosey/releases/download/v1.0.0/ShareLive-Coexist-v1.0.0.apk)，在 LSPosed 启用「S 互传共存实验」，作用域只勾选 **S 互传**。
3. 强行停止 S 互传后重新打开，直接进入第 3 节。

### 路径 B · 手动安装海外版「快速分享」

用三星海外版 Quick Share APK（`com.samsung.android.app.sharelive`，实测取自 APKMirror）覆盖国行「S 互传」。此路径无需 LSPosed 或修补 APK。Galaxy Store 更新可能将主程序换回国行版，建议跳过该应用的商店更新。

## 3. 更新扩展并授权（两条路径共用）

1. 在 **Google Play** 更新 **Quick Share extension**（`com.google.android.mosey`）。基础版曾出现接收停在 0% 的问题。若无法直接更新，请见[应用路径排查](docs/troubleshooting.md)。
2. 进入 **Quick Share extension → 应用权限**，允许「读取应用程序列表」和「附近的设备」。「位置信息」选 **「始终允许」** 并开启 **「使用精确位置」**。「照片和视频」选 **「始终全部允许」**。权限页应显示「未拒绝任何权限」。
3. 打开「S 互传」或「快速分享」设置，开启 **「与 Apple 设备分享」**。

## 双向验证

- **三星 → iPad**　iPad 隔空投送选「所有人（10 分钟）」，三星从相册通过 Quick Share 发送一张图，在 iPad 接受并打开。
- **iPad → 三星**　三星停留在 Quick Share 接收页，iPad 从照片选择「分享 → 隔空投送」，在三星接受并打开。

[排查与回滚](docs/troubleshooting.md) · [从原厂文件构建](docs/build.md)
