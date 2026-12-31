# Quick Share + Link to Windows

[下载海外版独立 APK · v1.0.0](https://github.com/RyanWu080/sm-s9380-chc-mosey/releases/download/windows-global-v1.0.0/ShareLive-Windows-Global-v1.0.0.apk) · [English](#english) · [返回主项目](../README.md)

适用于三星海外版 Quick Share 已支持 Apple 分享，但连接 Windows 后无法使用的设备。国行「S 互传」请使用[国行共存模块](../sharelive-coexist/)，两者选一。

**预发布**　已用 SM-S9380 港版固件中的 Quick Share 13.8.52.3（`1385203205`）离线验证匹配逻辑。尚未在海外版手机上实测。其他版本仅在代码特征匹配时加载。

1. 安装 APK，在 LSPosed 或 Vector（传统 API 82）启用 **Quick Share + Link to Windows**，只勾选三星快速分享（`com.samsung.android.app.sharelive`）。
2. 强行停止快速分享再打开。保持「连接至 Windows」在线，分别测试发送和接收。搜索或传输期间 Wi-Fi 仍可能短暂断开。
3. 回退时停用模块，强行停止并重新打开快速分享，再卸载模块。

本模块只在三星快速分享主进程的 Windows 检查中处理 `ltw_connected` 的读取结果。系统设置、热点、投屏、多重控制和可见范围保持原样。模块不提供 Mosey 或地区解锁功能。

## English

[Download standalone APK](https://github.com/RyanWu080/sm-s9380-chc-mosey/releases/download/windows-global-v1.0.0/ShareLive-Windows-Global-v1.0.0.apk) for Samsung’s global Quick Share. Apple sharing must already work with Link to Windows disconnected. This module only removes the Link to Windows check in Quick Share. It does not add AirDrop support or change system settings.

**Pre-release.** The detector matched Samsung’s Hong Kong build 13.8.52.3 (`1385203205`) offline. On-device testing is pending. Other builds require a matching code pattern.

1. Enable **Quick Share + Link to Windows** in LSPosed or Vector (legacy API 82). Select only Samsung Quick Share (`com.samsung.android.app.sharelive`).
2. Force stop Quick Share, reopen it and test both directions with Link to Windows connected. Wi-Fi can still disconnect temporarily during discovery or transfer.
3. To roll back, disable the module and restart Quick Share before uninstalling the module.

## 日志与构建 / Logs and build

```sh
su -c 'logcat -d -v time -s ShareLiveGlobal:I | tail -12'
```

`Ready` 表示加载成功，`Ignored Link to Windows busy flag` 表示已命中 Windows 检查。若签名、版本特征或调用位置不匹配，模块会跳过或记录错误。

在仓库根目录使用 JDK 21、Android SDK Platform 36、Build Tools 36.0.0 和 Python 3.9+。

```powershell
Invoke-WebRequest https://api.xposed.info/de/robv/android/xposed/api/82/api-82.jar -OutFile sharelive-windows/api-82.jar
python sharelive-coexist/build.py --windows-only --jdk "$env:JAVA_HOME" --sdk "$env:ANDROID_HOME" --api sharelive-windows/api-82.jar --out sharelive-windows/ShareLive-Windows-Global-v1.0.0.apk
javac -d "$env:TEMP/sharelive-global" sharelive-windows/src/WindowsDex.java sharelive-windows/src/WindowsGate.java sharelive-windows/tests/WindowsTest.java
java -cp "$env:TEMP/sharelive-global" io.github.ryanwu080.sharelivewindows.global.WindowsTest
```

测试命令末尾可依次附上海外版和国行版基础 APK 的路径，分别验证匹配和跳过。自行构建的 APK 需要保留自己的签名密钥才能覆盖升级。
