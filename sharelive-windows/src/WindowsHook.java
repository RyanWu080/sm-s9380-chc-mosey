package io.github.ryanwu080.sharelivewindows.global;

import android.app.Application;
import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.provider.Settings;
import android.util.Log;

import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

public final class WindowsHook implements IXposedHookLoadPackage {
    private static final String TAG = "ShareLiveGlobal";
    private static final String APP = "com.samsung.android.app.sharelive";
    private static final String CERT =
            "34df0e7a9f1cf1892e45c056b4973cd81ccf148a4050d11aea4ac5a65f900a42";

    private static byte[] certificate() {
        byte[] bytes = new byte[32];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) Integer.parseInt(CERT.substring(i * 2, i * 2 + 2), 16);
        }
        return bytes;
    }

    @Override
    public void handleLoadPackage(LoadPackageParam pkg) {
        if (!APP.equals(pkg.packageName) || !APP.equals(pkg.processName)
                || pkg.appInfo == null || pkg.appInfo.sourceDir == null) return;
        AtomicBoolean once = new AtomicBoolean();
        XposedHelpers.findAndHookMethod(Application.class, "attach", Context.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                Context context = (Context) p.args[0];
                if (!APP.equals(context.getPackageName()) || !once.compareAndSet(false, true)) return;
                try {
                    PackageManager pm = context.getPackageManager();
                    PackageInfo info = pm.getPackageInfo(APP, 0);
                    if (info.applicationInfo == null
                            || !pkg.appInfo.sourceDir.equals(info.applicationInfo.sourceDir)
                            || !pm.hasSigningCertificate(APP, certificate(), PackageManager.CERT_INPUT_SHA256)) {
                        Log.w(TAG, "Skipped: package or Samsung signing certificate mismatch");
                        return;
                    }
                    WindowsDex.Target hit = WindowsDex.resolve(pkg.appInfo.sourceDir);
                    if (hit == null) {
                        Log.w(TAG, "Skipped: no supported global Windows check in " + info.getLongVersionCode());
                        return;
                    }
                    Method caller = Class.forName(hit.owner, false, pkg.classLoader).getDeclaredMethod(hit.method);
                    if (caller.getReturnType() != Object.class && caller.getReturnType() != boolean.class) {
                        Log.w(TAG, "Skipped: unexpected Windows check signature");
                        return;
                    }
                    install(caller);
                    Log.i(TAG, "Ready: " + info.getLongVersionCode() + " " + hit.owner + "." + hit.method);
                } catch (Throwable error) {
                    Log.e(TAG, "Setup failed", error);
                }
            }
        });
    }

    static void install(Method caller) throws ReflectiveOperationException {
        Method read = Settings.System.class.getDeclaredMethod("getInt",
                ContentResolver.class, String.class, int.class);
        try {
            XposedBridge.class.getMethod("deoptimizeMethod", Member.class).invoke(null, caller);
        } catch (ReflectiveOperationException | RuntimeException unavailable) {
            Log.w(TAG, "Caller deoptimization unavailable");
        }
        WindowsGate gate = new WindowsGate();
        XposedBridge.hookMethod(caller, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                gate.enter();
            }

            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                gate.exit();
            }
        });
        // Process-local read only. Preserve other checks in the same Samsung method.
        XposedBridge.hookMethod(read, new XC_MethodHook() {
            private final AtomicBoolean logged = new AtomicBoolean();

            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                if (!p.hasThrowable() && gate.shouldIgnore(p.args[1], p.args[2], p.getResult())) {
                    p.setResult(0);
                    if (logged.compareAndSet(false, true)) Log.i(TAG, "Ignored Link to Windows busy flag");
                }
            }
        });
    }
}
