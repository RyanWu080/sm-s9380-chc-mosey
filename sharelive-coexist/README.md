# Mosey 补充模块 · S 互传共存实验

[下载 LSPosed 模块 APK](https://github.com/RyanWu080/sm-s9380-chc-mosey/releases/download/v1.0.0/ShareLive-Coexist-v1.0.0.apk) · [返回 Mosey 安装指南](../README.md)

面向 Galaxy S25 Ultra（SM-S9380，CHC）的 LSPosed 模块。通过调整国行 S 互传的地区判断，尝试在保留国内互传联盟的同时启用 Google Quick Share 和 Apple AirDrop。

**验证进度**　已完成本地方法定位测试。Google 账号发现、Apple 双向传输和国内互传联盟能否在同一安装下共存，仍需真机验证。

## 使用条件

- 已启用支持传统 Xposed API 82 的 LSPosed，Google Play 服务可用。
- 保留国行 S 互传，按 [Mosey 安装指南](../README.md) 第 2、3 步安装 ZIP 并更新 Quick Share extension。按第 4 步授予扩展全部权限，启用本模块后再打开「与 Apple 设备分享」。
- 以下两个版本之外的 S 互传会自动跳过修补。

| 国行 S 互传 | 版本码 | 匹配方式 |
|---|---|---|
| 13.9.10.5 | `1391005214` | 校验三星签名并动态查找方法。尚未取得该版 APK，需查看手机日志确认匹配结果。 |
| 13.8.52.3 | `1385203214` | 校验 CZJ1 原厂 APK 的 SHA-256，使用已核对的方法。 |

## 安装与回滚

1. 安装模块 APK，在 LSPosed 中启用「S 互传共存实验」，作用域只勾选 **S 互传**（`com.samsung.android.app.sharelive`）。
2. 在应用信息中强行停止 S 互传，再从快捷面板打开。也可在 Termux 中执行以下命令结束进程。

   ```sh
   su -c 'am force-stop --user 0 com.samsung.android.app.sharelive'
   ```

回滚时在 LSPosed 关闭模块，再次结束并打开 S 互传。

## 验证

打开 S 互传设置和接收页后，在 Termux 查看当前进程的日志。

```sh
su -c 'p=$(pidof -s com.samsung.android.app.sharelive); if [ -n "$p" ]; then logcat -d --pid="$p" -v time -s ShareLiveCoexist:V; else echo "请先打开 S 互传"; fi'
```

`Ready` 表示模块已加载，`Matched` 表示命中地区比较。`Nearby=true` 和 `Mosey=true` 是三星的功能检查结果。`Skipped` 后会显示跳过原因。

请在同一安装下分别用 Google「您的设备」、Apple 隔空投送及国产手机的厂商互传双向收发图片，确认双方都能打开。反馈时请附机型、系统版本、S 互传版本码和上述模块日志。

<details>
<summary>实现与本地构建</summary>

模块仅作用于三星分享主进程。商店版本会根据地区比较、GMS 包名、Nearby 与 Mosey 日志及调用关系确认方法，只处理该次 Nearby 能力检查首次执行且参数精确匹配的前缀比较。GMS 版本、用户环境、Mosey 签名和安装状态继续由原程序判断。授权、可见性同步等其他地区分支仍有可能影响实测。

在 Windows 上使用 Python 3.9+、JDK 21、Android SDK Platform 36 和 Build Tools 36.0.0。在源码目录执行以下 PowerShell 命令，按本机实际路径设置 SDK 和 JDK。

```powershell
$sdk = $env:ANDROID_HOME
$jdk = $env:JAVA_HOME
Invoke-WebRequest 'https://api.xposed.info/de/robv/android/xposed/api/82/api-82.jar' -OutFile api-82.jar
python build.py --sdk $sdk --jdk $jdk --api api-82.jar --out ShareLive-Coexist-v1.0.0.apk
```

构建脚本校验 API JAR 的 SHA-256，并将其仅用作编译依赖。首次构建会在用户目录 `.android/sharelive-coexist` 生成独立签名密钥及口令文件，请私下保留以便后续覆盖安装。自行生成的密钥与发布版签名不同。

</details>
