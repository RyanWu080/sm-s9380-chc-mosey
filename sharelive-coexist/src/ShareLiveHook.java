package io.github.ryanwu080.sharelivecoexist;

import android.app.Application;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.util.Log;

import java.io.FileInputStream;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.atomic.AtomicBoolean;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

public final class ShareLiveHook implements IXposedHookLoadPackage {
    private static final String TAG = "ShareLiveCoexist";
    private static final String TARGET = "com.samsung.android.app.sharelive";
    private static final long FIRMWARE_VERSION = 1385203214L;
    private static final long STORE_VERSION = 1391005214L;
    private static final String SAMSUNG_CERT =
            "34df0e7a9f1cf1892e45c056b4973cd81ccf148a4050d11aea4ac5a65f900a42";
    private static final String STORE_SHA256 =
            "7b775f03a88c20231ad75de5a0cc5bec3ed5e9a37138091644345d38010716ec";
    private static final String SHA256 =
            "0016105bd2bff24d426d6ee80d34680b357f4ca2aaf873df3e45673af9cd682c";

    @Override
    public void handleLoadPackage(LoadPackageParam loaded) {
        if (!TARGET.equals(loaded.packageName) || !TARGET.equals(loaded.processName)
                || loaded.appInfo == null) {
            return;
        }
        AtomicBoolean attempted = new AtomicBoolean();
        XposedHelpers.findAndHookMethod(Application.class, "attach", Context.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                Context context = (Context) param.args[0];
                if (!TARGET.equals(context.getPackageName()) || !attempted.compareAndSet(false, true)) {
                    return;
                }
                try {
                    PackageManager packages = context.getPackageManager();
                    PackageInfo info = packages.getPackageInfo(TARGET, 0);
                    long version = info.getLongVersionCode();
                    if (!TARGET.equals(info.packageName)
                            || !loaded.appInfo.sourceDir.equals(info.applicationInfo.sourceDir)
                            || (version != FIRMWARE_VERSION && version != STORE_VERSION)) {
                        Log.w(TAG, "Skipped: unsupported ShareLive APK, versionCode=" + version);
                        return;
                    }
                    ShareLiveDex.Targets targets;
                    if (version == FIRMWARE_VERSION) {
                        if (!SHA256.equals(digest(loaded.appInfo.sourceDir))) {
                            Log.w(TAG, "Skipped: firmware APK hash mismatch");
                            return;
                        }
                        targets = new ShareLiveDex.Targets("sf.f", "f", "e", "n00.n", "Z");
                    } else {
                        if (!packages.hasSigningCertificate(TARGET, certificateDigest(),
                                PackageManager.CERT_INPUT_SHA256)) {
                            Log.w(TAG, "Skipped: Samsung certificate mismatch");
                            return;
                        }
                        targets = ShareLiveDex.resolve(loaded.appInfo.sourceDir);
                        if (targets == null) {
                            Log.w(TAG, "Skipped: Nearby pattern not found in " + version);
                            return;
                        }
                    }
                    VisibilityGate visibility = new VisibilityGate();
                    install(loaded.classLoader, targets, version, visibility);
                    if (version == STORE_VERSION) {
                        installStoreExtras(loaded.classLoader, loaded.appInfo.sourceDir, visibility);
                    }
                } catch (Throwable error) {
                    Log.e(TAG, "Hook setup failed", error);
                }
            }
        });
    }

    private static byte[] certificateDigest() {
        byte[] bytes = new byte[32];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) Integer.parseInt(SAMSUNG_CERT.substring(2 * i, 2 * i + 2), 16);
        }
        return bytes;
    }

    private static String digest(String path) throws IOException, NoSuchAlgorithmException {
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        byte[] buffer = new byte[65536];
        try (FileInputStream input = new FileInputStream(path)) {
            int count;
            while ((count = input.read(buffer)) != -1) {
                sha.update(buffer, 0, count);
            }
        }
        StringBuilder hex = new StringBuilder(64);
        for (byte b : sha.digest()) {
            hex.append(Character.forDigit((b & 0xff) >>> 4, 16));
            hex.append(Character.forDigit(b & 15, 16));
        }
        return hex.toString();
    }

    private static void install(ClassLoader loader, ShareLiveDex.Targets targets, long version,
                                VisibilityGate visibility) throws ReflectiveOperationException {
        Class<?> capability = Class.forName(targets.capabilityClass, false, loader);
        Method nearby = capability.getDeclaredMethod(targets.nearby);
        Method mosey = capability.getDeclaredMethod(targets.mosey);
        Method prefix = Class.forName(targets.prefixClass, false, loader)
                .getDeclaredMethod(targets.prefix, String.class, String.class, boolean.class);
        if (nearby.getReturnType() != boolean.class || mosey.getReturnType() != boolean.class
                || prefix.getReturnType() != boolean.class || !Modifier.isStatic(prefix.getModifiers())) {
            throw new NoSuchMethodException("Unexpected ShareLive method signatures");
        }

        // Force the two callers to execute their method calls even with precompiled Samsung OAT.
        deoptimize(nearby);
        deoptimize(mosey);
        RegionGate gate = new RegionGate();
        XposedBridge.hookMethod(mosey, new ResultLogger("Mosey"));
        XposedBridge.hookMethod(nearby, new ResultLogger("Nearby") {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                gate.enter();
            }

            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                gate.exit();
                visibility.onCapability(!param.hasThrowable() && Boolean.TRUE.equals(param.getResult()));
                super.afterHookedMethod(param);
            }
        });
        XposedBridge.hookMethod(prefix, new XC_MethodHook() {
            private final AtomicBoolean reported = new AtomicBoolean();

            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (gate.consume(param.args)) {
                    param.setResult(Boolean.TRUE);
                    if (reported.compareAndSet(false, true)) {
                        Log.i(TAG, "Matched Nearby region check");
                    }
                } else if (visibility.consume(param.args)) {
                    param.setResult(Boolean.TRUE);
                    Log.i(TAG, "Allowed Nearby visibility sync");
                }
            }
        });
        Log.i(TAG, "Ready: CHC " + version + " " + targets.capabilityClass + "." + targets.nearby
                + " -> " + targets.prefixClass + "." + targets.prefix);
    }

    // The base Nearby hook is already installed. Only this exact APK has the
    // verified cg.f2.c() callers and ap.g.get() switch layout used below.
    private static void installStoreExtras(ClassLoader loader, String path, VisibilityGate visibility) {
        try {
            if (!STORE_SHA256.equals(digest(path))) {
                Log.w(TAG, "Skipped Windows and visibility fixes: unverified store APK");
                return;
            }
            Method check = Class.forName("cg.f2", false, loader).getDeclaredMethod("c");
            Method caller = Class.forName("ck.h", false, loader).getDeclaredMethod("call");
            Method get = Class.forName("ap.g", false, loader).getDeclaredMethod("get");
            Field branch = get.getDeclaringClass().getDeclaredField("p");
            if (check.getReturnType() != boolean.class || Modifier.isStatic(check.getModifiers())
                    || caller.getReturnType() != Object.class || Modifier.isStatic(caller.getModifiers())
                    || get.getReturnType() != Object.class || Modifier.isStatic(get.getModifiers())
                    || branch.getType() != int.class || Modifier.isStatic(branch.getModifiers())) {
                throw new NoSuchMethodException("Unexpected ShareLive store methods");
            }
            branch.setAccessible(true);
            deoptimize(get);
            deoptimize(caller);
            // Keep Samsung's normal visibility value, timer and restore path.
            XposedBridge.hookMethod(get, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws IllegalAccessException {
                    visibility.enter(branch.getInt(param.thisObject) == 2);
                }

                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    visibility.exit();
                }
            });
            Log.i(TAG, "Visibility sync ready");
            XposedBridge.hookMethod(check, new XC_MethodHook() {
                private final AtomicBoolean reported = new AtomicBoolean();

                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (!param.hasThrowable() && Boolean.TRUE.equals(param.getResult())) {
                        param.setResult(Boolean.FALSE);
                        if (reported.compareAndSet(false, true)) {
                            Log.i(TAG, "Ignored Link to Windows busy flag");
                        }
                    }
                }
            });
            Log.i(TAG, "Windows check ready");
        } catch (Throwable error) {
            Log.e(TAG, "Store hook setup incomplete", error);
        }
    }

    private static void deoptimize(Method caller) {
        try {
            XposedBridge.class.getMethod("deoptimizeMethod", Member.class).invoke(null, caller);
        } catch (ReflectiveOperationException | RuntimeException e) {
            Log.w(TAG, "Deoptimization unavailable for " + caller.getName());
        }
    }

    private static class ResultLogger extends XC_MethodHook {
        private final String label;
        private String previous;

        ResultLogger(String label) {
            this.label = label;
        }

        @Override
        protected synchronized void afterHookedMethod(MethodHookParam param) {
            String result = param.hasThrowable() ? "exception" : String.valueOf(param.getResult());
            if (!result.equals(previous)) {
                previous = result;
                Log.i(TAG, label + "=" + result);
            }
        }
    }
}
