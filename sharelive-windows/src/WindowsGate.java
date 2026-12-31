package io.github.ryanwu080.sharelivewindows.global;

/** A setting override can only run inside the matched call on the same thread. */
final class WindowsGate {
    private final ThreadLocal<Integer> depth = new ThreadLocal<>();

    void enter() {
        Integer n = depth.get();
        depth.set(n == null ? 1 : n + 1);
    }

    void exit() {
        Integer n = depth.get();
        if (n == null || n <= 1) depth.remove();
        else depth.set(n - 1);
    }

    boolean shouldIgnore(Object key, Object fallback, Object result) {
        return WindowsDex.KEY.equals(key) && Integer.valueOf(0).equals(fallback)
                && result instanceof Integer && ((Integer) result) != 0 && depth.get() != null;
    }
}
