package io.github.ryanwu080.sharelivecoexist;

// Per-call state. Never choose the visibility value or override the user's timer.
final class VisibilityGate {
    private static final class Frame {
        final Frame parent;
        final boolean visibility;
        boolean allowed;
        boolean used;
        Frame(Frame parent, boolean visibility) {
            this.parent = parent;
            this.visibility = visibility;
        }
    }
    private final ThreadLocal<Frame> stack = new ThreadLocal<>();

    void enter(boolean visibility) {
        stack.set(new Frame(stack.get(), visibility));
    }
    void onCapability(boolean available) {
        Frame top = stack.get();
        if (top != null && top.visibility && !top.used) top.allowed = available;
    }
    boolean consume(Object[] args) {
        if (args == null || args.length != 3 || !"sepChinaPublic".equals(args[0])
                || !"sepGlobal".equals(args[1]) || !Boolean.FALSE.equals(args[2])) return false;
        Frame top = stack.get();
        if (top == null || !top.allowed || top.used) return false;
        top.used = true;
        return true;
    }
    void exit() {
        Frame top = stack.get();
        if (top == null || top.parent == null) stack.remove();
        else stack.set(top.parent);
    }
}
