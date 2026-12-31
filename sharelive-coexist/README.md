# S 互传共存 v1.1.0

[下载修补 APK](https://github.com/RyanWu080/sm-s9380-chc-mosey/releases/download/sharelive-v1.1.0/ShareLive-Coexist-v1.1.0.apk) · [返回 Mosey 安装指南](../README.md)

适用于保留国行「S 互传」的路径 A。海外版「快速分享」无需此模块。仅需解除 Windows 限制时可选用[海外版独立模块](../sharelive-windows/)。两条路径都需要 Mosey 和已更新、已授权的 Quick Share extension。

| 国行 S 互传 | 版本码 | 支持范围 |
|---|---|---|
| 13.9.10.5 | `1391005214` | Google Quick Share 和 Apple 分享入口。已核对的商店 APK 另支持 Windows 共存与接收可见范围同步。 |
| 13.8.52.3 | `1385203214` | 保留 CZJ1 原厂版本的 Google Quick Share 和 Apple 分享入口修补。 |

## 安装与升级

1. 如装过独立的「快速分享与 Windows 共存测试」test1 或 test2，先在框架中停用它。升级成功后可卸载这个测试模块。
2. 安装上方 APK。原「S 互传共存实验」可直接覆盖升级，无需重装 Mosey。
3. 在 LSPosed 或 Vector（传统 API 82）启用「S 互传共存实验」，作用域仅选 **S 互传**（`com.samsung.android.app.sharelive`）。强行停止 S 互传，再从快捷面板打开。

## 验证与回退

保持「连接至 Windows」在线，打开三星接收页，用 Apple 设备从照片发起隔空投送。接收页开启时，附近的人可发现手机。退出后确认可见范围恢复，再测试反向传输。传输期间 Wi-Fi 可能短暂断开。

在 Termux 查看本次进程的模块日志。

```sh
su -c 'p=$(pidof -s com.samsung.android.app.sharelive); if [ -n "$p" ]; then logcat -d --pid="$p" -v time -s ShareLiveCoexist:V; else echo "请先打开 S 互传"; fi'
```

- `Nearby=true` 和 `Mosey=true` 表示三星的功能检查通过。
- `Ignored Link to Windows busy flag` 表示已跳过 Windows 占用检查。热点、投屏等检查照常生效。
- `Allowed Nearby visibility sync` 表示已执行同步分支。收发结果以实际传输为准。
- `Skipped` 表示当前 APK 或方法不匹配，按同一行提示核对。Galaxy Store 更新后请重新确认版本。

回退前退出接收页，确认可见范围已恢复。在框架中停用共存模块，强行停止并重新打开 S 互传。

<details>
<summary>实现与本地构建</summary>

只处理三星分享主进程。13.9.10.5 先校验三星签名并动态匹配 Nearby 判断。两项新增修补只用于 SHA-256 为 `7b775f03a88c20231ad75de5a0cc5bec3ed5e9a37138091644345d38010716ec` 的基础 APK。模块保留系统连接状态，由三星原有逻辑选择接收可见范围和恢复时间。13.8.52.3 继续校验原厂 APK 的 SHA-256。

在 Windows 上使用 Python 3.9+、JDK 21、Android SDK Platform 36 和 Build Tools 36.0.0。在源码目录执行以下 PowerShell 命令，按本机实际路径设置 SDK 和 JDK。

```powershell
$sdk = $env:ANDROID_HOME
$jdk = $env:JAVA_HOME
Invoke-WebRequest 'https://api.xposed.info/de/robv/android/xposed/api/82/api-82.jar' -OutFile api-82.jar
python build.py --sdk $sdk --jdk $jdk --api api-82.jar --out ShareLive-Coexist-v1.1.0.apk
```

构建脚本校验 API JAR 的 SHA-256，并将其仅用作编译依赖。首次构建会在用户目录 `.android/sharelive-coexist` 生成独立签名密钥及口令文件，请私下保留以便后续覆盖安装。自行生成的密钥与发布版签名不同。

独立运行地区判断与可见范围同步测试。

```powershell
javac -d "$env:TEMP/sharelive-check" src/RegionGate.java src/VisibilityGate.java tests/GateTest.java
java -cp "$env:TEMP/sharelive-check" io.github.ryanwu080.sharelivecoexist.GateTest
```

</details>
