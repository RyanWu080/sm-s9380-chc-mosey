package io.github.ryanwu080.sharelivecoexist;

import java.util.concurrent.FutureTask;

/** Run on the host JVM, without Android or Xposed. */
public final class GateTest {
    private static final Object[] MATCH = {"sepChinaPublic", "sepGlobal", false};

    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }

    public static void main(String[] args) throws Exception {
        RegionGate nearby = new RegionGate();
        VisibilityGate sync = new VisibilityGate();
        sync.onCapability(true);
        check(!sync.consume(MATCH), "no caller");
        sync.enter(false);
        sync.onCapability(true);
        check(!sync.consume(MATCH), "wrong switch branch");
        sync.exit();
        sync.enter(true);
        check(!sync.consume(MATCH), "no Nearby result");
        sync.onCapability(false);
        check(!sync.consume(MATCH), "Nearby unavailable");
        sync.exit();

        // Both entry and exit must run the same two checks in sequence.
        for (int pass = 0; pass < 2; ++pass) {
            sync.enter(true);
            nearby.enter();
            check(nearby.consume(MATCH), "original Nearby hook");
            check(!nearby.consume(MATCH), "Nearby check only once");
            nearby.exit();
            sync.onCapability(true);
            check(!sync.consume(new Object[]{"sepChinaPublic", "other", false}), "wrong prefix");
            check(!sync.consume(new Object[]{"sepChinaPublic", "sepGlobal", true}), "wrong flags");
            sync.enter(false);
            sync.onCapability(true);
            check(!sync.consume(MATCH), "unrelated nested call");
            sync.exit();
            FutureTask<Boolean> task = new FutureTask<>(() -> sync.consume(MATCH));
            new Thread(task).start();
            check(!task.get(), "other thread");
            check(!nearby.consume(MATCH) && sync.consume(MATCH), "visibility check");
            sync.onCapability(true);
            check(!sync.consume(MATCH), "only once per visibility update");
            sync.exit();
            check(!sync.consume(MATCH), "state cleared");
        }
        sync.enter(true);
        sync.onCapability(true);
        sync.exit();
        check(!sync.consume(MATCH), "early return");
        System.out.println("Gate tests passed");
    }
}
