# 构建和发布 Mosey

## GitHub Actions

[构建工作流](../.github/workflows/mosey.yml)只生成 Mosey 模块 ZIP。ShareLive-Coexist APK 按[单独的构建说明](../sharelive-coexist/)签名打包，使用 `sharelive-vX.Y.Z` 标签单独发布。[海外版 Windows 独立模块](../sharelive-windows/)使用同一脚本的 `--windows-only` 参数和 `windows-global-vX.Y.Z` 标签。发布 APK 时使用 `--latest=false`，让最新版下载入口继续指向 Mosey ZIP。

- **试构建**　打开 [Build and release Mosey](https://github.com/RyanWu080/sm-s9380-chc-mosey/actions/workflows/mosey.yml)，选择 **Run workflow**。下载运行页面的 `mosey-module`，解压外层归档后可得到模块 ZIP 和 `SHA256SUMS`。手动运行不会创建 Release。
- **正式发布**　修改 [module.prop](../autostart/module.prop) 中的 `version` 并递增 `versionCode`，提交改动。推送与版本一致的新标签，工作流构建成功后会发布同名 GitHub Release。以 1.1.1 为例，执行以下命令前应已提交 `version=1.1.1` 和 `versionCode=5`。

```sh
git push origin main
git tag v1.1.1
git push origin v1.1.1
```

普通分支推送不会发布。只有新建的 `v主版本.次版本.修订号` 标签触发发布，版本不一致会中止。工作流不会覆盖已有 Release。发布使用 GitHub Actions 提供的临时令牌，仅发布任务具备仓库内容写权限。

工作流从 [v1.0.0 Release](https://github.com/RyanWu080/sm-s9380-chc-mosey/releases/tag/v1.0.0) 下载原始模块，先核对完整 ZIP 的 SHA-256，再按清单校验需要的组件。请保留这个历史附件。依赖丢失或校验失败时，工作流会停止。启动器由 Zig 0.14.1 从仓库内的 C 源码交叉编译。

## 本地构建

原厂组件取自 SM-S9380 港版 OZS 固件 `S9380ZHSDCZH1`。

需要 Python 3.8 或更高版本。已有旧版的用户可以将原始 `SM-S9380-CHC-CZJ1-Mosey-MMRS-v1.0.0.zip` 或 v0.1 ZIP 放入 `firmware/`，无需解压。构建器只提取清单内的原厂文件，逐项校验哈希，不复用旧版启动脚本。

也可以将港版固件解出的三个分区分别放入 `firmware/vendor_a/`、`firmware/system_ext_a/`、`firmware/product_a/`。文件清单和对应哈希见 [firmware.sha256](../autostart/firmware.sha256)；其中 `initrc/mosey.rc` 取自 `vendor_a/etc/init/mosey.rc`。其余条目将 `system/<分区>/` 映射到 `<分区>_a/`。

```sh
python autostart/build.py firmware dist
```

构建器先按清单校验原厂文件，再打包并校验 ZIP。清单记录输入布局，输出包不含 `initrc/` 或 `system/vendor/lib64/`。原厂 `mosey_server` 和动态库的字节保持不变。库放在模块自己的 `lib64/` 下，仅在 [Mosey 启动进程](../autostart/private-start.sh)内只读挂载到 `/vendor/lib64`。该进程看不到原目录中的其他厂商库，更新原厂组件时须重新验证依赖。原厂 RC 无法提供私有挂载，v1.1.0 使用 `boot-completed.sh` 启动服务。最后一个使用该命名空间的进程退出后，系统回收私有挂载。

本地默认使用仓库内的 ARM64 启动器。如需与 Actions 一样从[启动器源码](../autostart/mosey-start.c)编译，可在装有 Zig 0.14.1 的环境执行以下命令。

```sh
zig cc -target aarch64-linux-musl -Os -static -s -Wl,-z,max-page-size=16384 autostart/mosey-start.c -o mosey-start-arm64
python autostart/build.py firmware dist --launcher mosey-start-arm64
```

v1.1.0 正式版 ZIP 的 SHA-256 为

```text
a576c113d231dad1cd643cfe4e23467ecf0a25df9ecf8f3c369b9cfbc555a5cf
```

## 参考

- [Magic Mount-rs](https://github.com/Tools-cx-app/meta-magic_mount-rs)
- [KernelSU Next](https://github.com/KernelSU-Next/KernelSU-Next)
- [InstallerX Revived 讨论存档](https://www.hottg.com/installerx_revived/b634.html)
- [S23 Ultra 移植技术参考](https://github.com/dtechterminal/s23-ultra-tweaks)
- [测试设备使用的 GMS 解限模块](https://github.com/piwric77/unlock_cn_gms_ksu)
