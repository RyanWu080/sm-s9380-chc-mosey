# 从原厂文件构建

原厂组件取自 SM-S9380 港版 OZS 固件 `S9380ZHSDCZH1`。

需要 Python 3.8 或更高版本。已有旧版的用户可以将原始 `SM-S9380-CHC-CZJ1-Mosey-MMRS-v1.0.0.zip` 或 v0.1 ZIP 放入 `firmware/`，无需解压。构建器只提取清单内的原厂文件，逐项校验哈希，不复用旧版启动脚本。

也可以将港版固件解出的三个分区分别放入 `firmware/vendor_a/`、`firmware/system_ext_a/`、`firmware/product_a/`。文件清单和对应哈希见 [firmware.sha256](../autostart/firmware.sha256)；其中 `initrc/mosey.rc` 取自 `vendor_a/etc/init/mosey.rc`。其余条目将 `system/<分区>/` 映射到 `<分区>_a/`。

```sh
python autostart/build.py firmware dist
```

构建器先按清单校验原厂文件，再打包并校验 ZIP。清单记录输入布局，输出包不含 `initrc/` 或 `system/vendor/lib64/`。原厂 `mosey_server` 和动态库的字节保持不变。库放在模块自己的 `lib64/` 下，仅在 [Mosey 启动进程](../autostart/private-start.sh)内只读挂载到 `/vendor/lib64`。该进程看不到原目录中的其他厂商库，更新原厂组件时须重新验证依赖。原厂 RC 无法提供私有挂载，v1.1.0 使用 `boot-completed.sh` 启动服务。最后一个使用该命名空间的进程退出后，系统回收私有挂载。

仓库内提供[会话启动器源码](../autostart/mosey-start.c)和该发行包使用的 ARM64 启动器。安装包 SHA-256：

```text
a576c113d231dad1cd643cfe4e23467ecf0a25df9ecf8f3c369b9cfbc555a5cf
```

## 参考

- [Magic Mount-rs](https://github.com/Tools-cx-app/meta-magic_mount-rs)
- [KernelSU Next](https://github.com/KernelSU-Next/KernelSU-Next)
- [InstallerX Revived 讨论存档](https://www.hottg.com/installerx_revived/b634.html)
- [S23 Ultra 移植技术参考](https://github.com/dtechterminal/s23-ultra-tweaks)
- [测试设备使用的 GMS 解限模块](https://github.com/piwric77/unlock_cn_gms_ksu)
