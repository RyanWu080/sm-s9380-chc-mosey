#!/system/bin/sh
# Run only in the launcher's private mount namespace, then exec in place.
set -eu
cd "${0%/*}"
current=$(readlink /proc/self/ns/mnt)
[ -n "${1:-}" ] && [ "$current" != "$1" ] &&
    [ "$current" != "$(readlink /proc/1/ns/mnt)" ] ||
    { echo "Refusing a non-private mount namespace"; exit 1; }
# Do not bind if propagation is shared or mountinfo could not be inspected.
if grep -q ' shared:' /proc/self/mountinfo; then
    echo "Mount propagation is still shared"
    exit 1
else
    [ "$?" -eq 1 ] || exit 1
fi
lib=libmosey_daemon_ffi.so
[ -f "lib64/$lib" ] && [ ! -L lib64 ] && [ ! -L "lib64/$lib" ] || exit 1
bb=/data/adb/ksu/bin/busybox
"$bb" mount --bind "$PWD/lib64" /vendor/lib64
"$bb" mount -o remount,bind,ro /vendor/lib64 /vendor/lib64
[ "/vendor/lib64/$lib" -ef "lib64/$lib" ] || exit 1
exec ./mosey-start
