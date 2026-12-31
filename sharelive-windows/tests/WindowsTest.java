package io.github.ryanwu080.sharelivewindows.global;

import java.util.concurrent.FutureTask;

public final class WindowsTest {
    private static void require(boolean value) {
        if (!value) throw new AssertionError();
    }

    public static void main(String[] args) throws Exception {
        WindowsGate gate = new WindowsGate();
        String key = WindowsDex.KEY;
        require(!gate.shouldIgnore(key, 0, 1));
        gate.enter();
        require(gate.shouldIgnore(key, 0, 1));
        require(!gate.shouldIgnore("input_sharing_started", 0, 1));
        require(!gate.shouldIgnore("hwrs_storageshare_running", 0, 1));
        require(!gate.shouldIgnore(key, 1, 1));
        require(!gate.shouldIgnore(key, 0, 0));
        require(!gate.shouldIgnore(key, 0, null));
        gate.enter();
        gate.exit();
        require(gate.shouldIgnore(key, 0, 1));
        FutureTask<Boolean> remote = new FutureTask<>(() -> gate.shouldIgnore(key, 0, 1));
        new Thread(remote).start();
        require(!remote.get());
        gate.exit();
        require(!gate.shouldIgnore(key, 0, 1));
        System.out.println("Windows gate tests passed");
        if (args.length > 0) {
            WindowsDex.Target hit = WindowsDex.resolve(args[0]);
            require(hit != null);
            System.out.println("Global: " + hit.owner + "." + hit.method);
        }
        if (args.length > 1) {
            require(WindowsDex.resolve(args[1]) == null);
            System.out.println("CHC skipped");
        }
    }
}
