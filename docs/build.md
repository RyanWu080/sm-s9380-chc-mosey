# 从原厂文件构建

原厂组件取自 SM-S9380 港版 OZS 固件 `S9380ZHSDCZH1`。

需要 Python 3.8 或更高版本。将港版固件解出的三个分区分别放入 `firmware/vendor_a/`、`firmware/system_ext_a/`、`firmware/product_a/`。文件清单和对应哈希见 [firmware.sha256](../autostart/firmware.sha256)；其中 `initrc/mosey.rc` 取自 `vendor_a/etc/init/mosey.rc`。其余条目将 `system/<分区>/` 映射到 `<分区>_a/`。

```sh
python autostart/build.py firmware dist
```

构建器先校验原厂文件，再打包并校验 ZIP。仓库内提供[会话启动器源码](../autostart/mosey-start.c)和该发行包使用的 ARM64 启动器。安装包 SHA-256：

```text
463ba1c11ac170bd1d87b766cc71fe52db147ebe659d92566f320a4bd19d7df4
```

## 参考

- [Magic Mount-rs](https://github.com/Tools-cx-app/meta-magic_mount-rs)
- [KernelSU Next](https://github.com/KernelSU-Next/KernelSU-Next)
- [InstallerX Revived 讨论存档](https://www.hottg.com/installerx_revived/b634.html)
- [S23 Ultra 移植技术参考](https://github.com/dtechterminal/s23-ultra-tweaks)
- [测试设备使用的 GMS 解限模块](https://github.com/piwric77/unlock_cn_gms_ksu)
