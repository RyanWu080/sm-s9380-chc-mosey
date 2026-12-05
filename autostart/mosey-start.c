#define _GNU_SOURCE
#include <errno.h>
#include <fcntl.h>
#include <grp.h>
#include <linux/capability.h>
#include <stdio.h>
#include <stdlib.h>
#include <sys/prctl.h>
#include <sys/syscall.h>
#include <unistd.h>

/* One-shot launcher for the TGY vendor executable under an existing root session. */
static const char server[] = "/vendor/bin/mosey_server";
static const char domain[] = "u:r:mosey_server:s0";

static void fail(const char *stage) {
    perror(stage);
    exit(EXIT_FAILURE);
}

int main(void) {
    if (geteuid() != 0) {
        fputs("Run from an existing root shell.\n", stderr);
        return EXIT_FAILURE;
    }

    /* Set the label for the next exec; all setup still runs in the caller's domain. */
    int attr = open("/proc/self/attr/exec", O_WRONLY | O_CLOEXEC);
    if (attr < 0) fail("open next-exec context");
    ssize_t written = write(attr, domain, sizeof(domain));
    if (written < 0) fail("set next-exec context");
    if (written != sizeof(domain)) {
        fputs("Incomplete SELinux context write\n", stderr);
        return EXIT_FAILURE;
    }
    if (close(attr) < 0) fail("close next-exec context");

    const gid_t groups[] = {3003};  /* primary group system, supplemental group inet */
    if (prctl(PR_SET_KEEPCAPS, 1L, 0L, 0L, 0L) < 0) fail("keep capabilities");
    if (setgroups(1, groups) < 0) fail("supplemental inet group");
    if (setresgid(1000, 1000, 1000) < 0) fail("system gid");
    if (setresuid(1000, 1000, 1000) < 0) fail("system uid");

    struct __user_cap_header_struct header = { _LINUX_CAPABILITY_VERSION_3, 0 };
    struct __user_cap_data_struct caps[2] = {0};
    unsigned mask = (1U << CAP_NET_ADMIN) | (1U << CAP_NET_RAW);
    caps[0].effective = caps[0].permitted = caps[0].inheritable = mask;
    if (syscall(SYS_capset, &header, caps) < 0) fail("limit capabilities");
    if (prctl(PR_CAP_AMBIENT, PR_CAP_AMBIENT_RAISE, CAP_NET_ADMIN, 0L, 0L) < 0)
        fail("ambient NET_ADMIN");
    if (prctl(PR_CAP_AMBIENT, PR_CAP_AMBIENT_RAISE, CAP_NET_RAW, 0L, 0L) < 0)
        fail("ambient NET_RAW");

    /* Use the Android linker and its vendor namespace with a clean environment. */
    char *const args[] = {(char *)server, NULL};
    char *const env[] = {"PATH=/system/bin:/vendor/bin", "ANDROID_ROOT=/system",
                         "ANDROID_DATA=/data", NULL};
    execve(server, args, env);
    fail("exec /vendor/bin/mosey_server");
}
