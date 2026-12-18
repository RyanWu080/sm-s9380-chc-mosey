package io.github.ryanwu080.sharelivecoexist;

final class RegionGate {
    // The verified Nearby method starts with one specific region prefix test.
    private final ThreadLocal<Boolean> pending = new ThreadLocal<>();

    void enter() {
        pending.set(Boolean.TRUE);
    }

    boolean consume(Object[] args) {
        if (pending.get() != Boolean.TRUE) {
            return false;
        }
        pending.remove();
        return args.length == 3 && "sepChinaPublic".equals(args[0])
                && "sepGlobal".equals(args[1]) && Boolean.FALSE.equals(args[2]);
    }

    void exit() {
        pending.remove();
    }
}
