# 排查与回滚

## 升级后检查相机和服务

在 DZL4 上，旧版通过 MMRS 添加一个库可能改变整个 `/vendor/lib64` 的枚举顺序。高通多摄初始化查找 `linearmapper` 时也会匹配 `nonlinearmapper`，选错库会在 `ChiMcxRoiTranslator::Initialize` 触发 CFI 检查失败。v1.1.0 仅在 Mosey 的私有挂载命名空间内提供库，保留原厂相机文件和系统安全设置。

在 Termux 执行以下检查。目录顺序必须用 `ls -1f` 查看。请以相机服务进程为准，应用本身可能看到另一套挂载。

```sh
su -c 'sh -s' <<'SH'
set -eu
p=$(pidof mosey_server)
c=$(pidof vendor.samsung.hardware.camera.provider-service_64)
service check com.google.android.moseyservice.IMoseyService/default
readlink "/proc/$p/ns/mnt" "/proc/$c/ns/mnt"
grep -m 1 libmosey_daemon_ffi.so "/proc/$p/maps"
ls -1f "/proc/$c/root/vendor/lib64" | grep linearmapper
if [ -e "/proc/$c/root/vendor/lib64/libmosey_daemon_ffi.so" ]; then
    echo "相机仍能看到旧版库"
fi
SH
```

预期 Binder 返回 `found`，两个挂载命名空间不同，Mosey 已映射库，无旧版库提示。DZL4 正常顺序为 `linearmapper.so` 在前、`nonlinearmapper.so` 在后。打开三星后置相机，反复切换焦段并重新进入预览，检查相机服务 PID 是否稳定，再做双向互传。

若旧挂载或旧进程仍在，先确认模块已更新为 1.1.0。若旧版 init 服务还在 RC 缓存里，可执行 `su -c '/data/adb/ksud initrc refresh'`。软重启无法清理时，待方便重新取得临时 Root 后完整重启并重新加载模块。若仍是反序，请检查其他向 `system/vendor/lib64` 添加文件的模块。不要手动卸载整个系统库目录。

## 路径 A · 国行 S 互传里找不到「与 Apple 设备分享」

保留国行 S 互传，确认已安装并在 LSPosed 启用「S 互传共存实验」，作用域只勾选 S 互传。强行停止 S 互传并重新打开，再核对[版本码和模块日志](../sharelive-coexist/)。若日志出现 `Skipped`，按同一行的提示检查版本或匹配结果。

## 路径 A · 连接 Windows 后无法分享，或 Apple 找不到三星

在已适配的国行 13.9.10.5 上，升级到 [S 互传共存 v1.1.0](../sharelive-coexist/)，停用独立的 Windows 测试模块。打开三星「接收」页再从 Apple 设备发起隔空投送。退出接收页后，可在 Termux 核对最近的可见范围变化。

```sh
su -c 'logcat -d -v time -s NearbySharing:I | grep "Visibility mode changed to" | tail -6'
```

进入时应切到 `EVERYONE`，退出后应恢复原设置。若原来已选「所有人」，可能没有切换记录。

## 路径 B · 海外版「快速分享」更新后变回「S 互传」

Galaxy Store 可能将海外版主程序覆盖为国行版。继续使用路径 B 时，重新安装海外版 Quick Share，并跳过该应用的 Galaxy Store 更新。若要保留国行版，可改用[路径 A 的修补模块](../sharelive-coexist/)。两条路径都需要通过 Google Play 更新 Quick Share extension。

## 服务和应用路径（两条路径共用）

确认型号、system 和 vendor 版本，并查看扩展的安装路径：

```sh
su -c 'getprop ro.product.vendor.model; getprop ro.system.build.version.incremental; getprop ro.vendor.build.version.incremental'
su -c 'pm path --user 0 com.google.android.mosey'
```

若在 Play 商店中搜不到 Quick Share extension，可在 Termux 直接打开详情页：

```sh
am start -a android.intent.action.VIEW -d 'market://details?id=com.google.android.mosey' -p com.android.vending
```

若服务未注册，在 Termux 查看本轮自动启动日志：

```sh
su -c 'service check com.google.android.moseyservice.IMoseyService/default; getprop init.svc.mosey_server; pidof mosey_server; logcat -d -s MoseyAutostart:I | tail -n 10'
su -c 'ls -lZ /proc/1/root/vendor/bin/mosey_server /proc/1/root/vendor/etc/vintf/manifest/manifest_mosey.xml'
```

PID 1 看不到文件时，先核对模块与 MMRS 是否已经挂载。临时 Root 需要先由原有方式取得。启动钩子检查 VINTF 声明，必要时刷新缓存，再通过 KernelSU BusyBox 进入私有挂载命名空间。v1.1.0 不登记 init 服务，`init.svc.mosey_server` 通常为空。若启动失败，请查看模块目录下的 `autostart.log` 和 `start.log`。Binder 已经返回 `found` 时脚本会直接结束。

如果系统包管理器记录了基础 APK，但设置或 GMS 报 `MoseyApp.apk: No such file or directory`，且 Play 未能直接更新，可在该 CZJ1 设备上使用以下已验证的步骤。它将原厂基础 APK 作为系统应用更新安装到数据分区。请保留已经工作的新版本。

```sh
su -c '
set -e
base=/system_ext/priv-app/MoseyApp/MoseyApp.apk
test "$(pm path --user 0 com.google.android.mosey)" = "package:$base"
apk=/proc/1/root$base
echo "95325a90c33a700b5da9919d1ccee3f70e05be6e7bf9fdbf1764778167b34eaa  $apk" | sha256sum -c -
pm install -r -S "$(stat -Lc %s "$apk")" < "$apk"
pm path --user 0 com.google.android.mosey
'
```

出现 `Success` 和 `/data/app/` 路径后再通过 Google Play 更新扩展。报告测试结果时，附机型、系统版本、Mosey 版本、Apple 系统版本和两个方向的传输结果即可。

## 撤销应用更新与模块

- **路径 A**　在 LSPosed 关闭「S 互传共存实验」，强行停止并重新打开 S 互传，再卸载修补 APK。
- **路径 B**　如已启用 [Quick Share + Link to Windows](../sharelive-windows/)，先在框架中停用并重开快速分享，再卸载该模块。如果海外版以系统应用更新的形式安装，可在三星「快速分享」的应用信息中选择「卸载更新」恢复内置国行版。此操作可能重置分享设置。

如需一并移除 Mosey，两条路径都按以下步骤操作。

1. 先记下原有权限以及当前活动版本：`su -c 'dumpsys package com.google.android.mosey | grep -m 1 versionName='`。如果移植前已经单独安装过 Mosey，保留当时的安装包，便于恢复原版本。
2. **仅在准备恢复基础版本时**，保持模块挂载，在系统仍识别基础 APK 时执行以下命令。此操作会移除更新，可能重置应用数据，并影响使用该包的其他用户。正常升级模块时保留 Play 更新。

   ```sh
   su -c 'pm uninstall-system-updates com.google.android.mosey'
   su -c 'pm path --user 0 com.google.android.mosey'
   ```

3. 在 KernelSU Next 中禁用或卸载 `s9380_chc_mosey`，按设备支持的模块启动周期应用改动。临时 Root 使用管理器明确提供的软重启。保留其他模块共用的 MMRS、GMS 解限和 RC 缓存。若下次启动的缓存仍含 Mosey 条目，可用 `su -c '/data/adb/ksud initrc refresh'` 重新生成。
4. 在 Termux 检查清理结果：

   ```sh
   su -c 'sh -s' <<'SH'
   service check com.google.android.moseyservice.IMoseyService/default
   pidof mosey_server || echo "无服务进程"
   pm path --user 0 com.google.android.mosey
   for dir in /data/adb/modules/s9380_chc_mosey /data/adb/modules_update/s9380_chc_mosey; do
     [ ! -d "$dir" ] || echo "模块目录仍存在 $dir"
   done
   for path in /vendor/bin/mosey_server /vendor/lib64/libmosey_daemon_ffi.so /vendor/etc/vintf/manifest/manifest_mosey.xml /product/etc/vintf/compatibility_matrix.xml /system_ext/priv-app/MoseyApp/MoseyApp.apk /system_ext/etc/permissions/privapp-permissions-com.google.android.mosey.xml /system_ext/etc/default-permissions/default-permissions-com.google.android.mosey.xml; do
     [ ! -e "/proc/1/root$path" ] || echo "仍可见 $path"
   done
   SH
   ```

   在原先无 Mosey 的 CHC 环境中，完整撤除后预期 Binder 显示 `not found`，无进程、模块目录和挂载文件，主用户包路径为空。如果文件已撤下、原会话守护进程仍在，请先退出分享页，按启动器输出的带进程校验的停止命令结束对应实例。历史 PID 不能复用。最后按原先记录恢复手动修改的权限，并复测原有三星或 Windows 快速分享。
