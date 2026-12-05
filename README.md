# Galaxy S25 Ultra 国行 Quick Share 与 AirDrop 互传

在 CHC 固件上手动安装三星海外版「快速分享」，配合同型号港版固件中的 Mosey 组件，让 Galaxy 通过原生隔空投送收发文件。已在一台 SM-S9380 与一台 iPad（iPadOS 16.0）之间完成双向传输。

**[下载首个公开版本 v1.0.0](https://github.com/RyanWu080/sm-s9380-chc-mosey/releases/tag/v1.0.0)** · [排查与回滚](docs/troubleshooting.md)

## 适用范围

| 项目 | 本次实测 |
| --- | --- |
| 手机与国行固件 | Galaxy S25 Ultra，SM-S9380，system 和 vendor 均为 `S9380ZCUECZJ1` |
| 港版组件来源 | 同型号含 TGY 的 OZS 固件 `S9380ZHSDCZH1` |
| 环境 | KernelSU Next 临时 Root、已启用 Magic Mount-rs（MMRS）、SELinux Enforcing |
| 原有配置 | 三星快速分享、Google Play 可用；测试机此前已安装 GMS 国行解限模块 |
| 模块启动 | 清除旧服务后按模块启动流程复测，观察到新进程、已注册的 Binder 和基础 APK |
| Apple 设备 | iPad 双向实测；iPhone、Mac 和完整重启后的启动行为待验证 |

本模块 ID 为 `s9380_chc_mosey`。MMRS 挂载 7 个原厂文件，KernelSU Next 处理原厂 init RC。手机使用原有 Wi-Fi 驱动和 CSC。模块携带的基础 APK 与 Google Play 提供的应用更新分开管理。

## 安装

1. **确认机型和固件。** 在 Termux 执行以下命令，三行应依次为 `SM-S9380`、`S9380ZCUECZJ1`、`S9380ZCUECZJ1`。

   ```sh
   su -c 'getprop ro.product.vendor.model; getprop ro.system.build.version.incremental; getprop ro.vendor.build.version.incremental'
   ```

2. **手动安装三星海外版「快速分享」（必做）。** 实测机从 APKMirror 获取三星发布的海外版 Quick Share APK（`com.samsung.android.app.sharelive`），在手机上安装，覆盖国行「S 互传」。模块 ZIP 不包含这款三星主程序。在本机的 CHC 配置中，只有海外版提供 Google 账号和「与 Apple 设备分享」选项。

3. **在 KernelSU Next 管理器安装 Release 里的模块 ZIP。** 先确认 MMRS 已启用。临时 Root 用户按当前 Root 环境支持的方式执行**模块软重启**，保留临时 Root。回到 Termux 核对服务和应用路径：

   ```sh
   su -c 'service check com.google.android.moseyservice.IMoseyService/default; pidof mosey_server; pm path --user 0 com.google.android.mosey'
   ```

   预期依次看到 `found`、进程 PID 和 APK 路径。此时即可继续，无需手动启动服务。

4. **在 Google Play 更新 Quick Share extension**（`com.google.android.mosey`）。基础版 `1.0.897402606` 曾出现三星发送正常、iPad 发往三星在点接受后停在 0% 的情况。经 Play 更新后双向成功。可用以下命令打开商店页：

   ```sh
   am start -a android.intent.action.VIEW -d 'market://details?id=com.google.android.mosey' -p com.android.vending
   ```

   若 Play 无法直接更新基础包，参见[应用路径排查](docs/troubleshooting.md)。已成功传输的现场曾先将同签名的基础 APK 安装到数据分区，再由 Play 更新；从基础包直接更新的完整过程尚缺独立记录。

5. **测试两个方向。** 打开海外版「快速分享」的设置，确认能看到 Google 账号，然后开启「与 Apple 设备分享」。如提示缺少权限，点「设置」进入 Mosey 权限页；实测设备允许附近设备并将位置设为「始终允许」后，提示消失。
   - 三星 → iPad：将 iPad 隔空投送设为「所有人」（如有时限，选 10 分钟），三星从相册分享一张图，在 iPad 接受并打开。
   - iPad → 三星：三星停留在快速分享接收页；iPad 从照片点「分享 → 隔空投送」，选择三星，在三星接受并打开图片。

## 海外版「快速分享」与自动更新

三星主程序的包名为 `com.samsung.android.app.sharelive`。本次对比的 CHC 和 TGY 基础 APK 均显示版本 `13.8.52.3`，国行「S 互传」版本码为 `1385203214`，港版「快速分享」为 `1385203205`。Galaxy Store 的更新可能重新安装国行版本。手动安装海外版后，可在商店提供单应用开关时关闭该应用自动更新。**Google Play 中的 Mosey 扩展应继续更新。**

- [ ] [验证 CHC 海外版「快速分享」自动更新](https://github.com/RyanWu080/sm-s9380-chc-mosey/issues/1)。
- [ ] 补充 iPhone、Mac 及持久 Root 完整重启的独立实测。

## 从原厂文件构建

需要 Python 3.8 或更高版本。将港版固件解出的三个分区分别放入 `firmware/vendor_a/`、`firmware/system_ext_a/`、`firmware/product_a/`。文件清单和对应哈希见 [firmware.sha256](autostart/firmware.sha256)；其中 `initrc/mosey.rc` 取自 `vendor_a/etc/init/mosey.rc`。其余条目将 `system/<分区>/` 映射到 `<分区>_a/`。

```sh
python autostart/build.py firmware dist
```

构建器先校验原厂文件，再打包并校验 ZIP。仓库内提供[会话启动器源码](autostart/mosey-start.c)和该发行包使用的 ARM64 启动器。安装包 SHA-256：

```text
463ba1c11ac170bd1d87b766cc71fe52db147ebe659d92566f320a4bd19d7df4
```

## 参考

- [Magic Mount-rs](https://github.com/Tools-cx-app/meta-magic_mount-rs)
- [KernelSU Next](https://github.com/KernelSU-Next/KernelSU-Next)
- [InstallerX Revived 讨论存档](https://www.hottg.com/installerx_revived/b634.html)
- [S23 Ultra 移植技术参考](https://github.com/dtechterminal/s23-ultra-tweaks)
- [测试设备使用的 GMS 解限模块](https://github.com/piwric77/unlock_cn_gms_ksu)
