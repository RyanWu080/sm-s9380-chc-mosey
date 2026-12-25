#!/system/bin/sh
set -eu
work=$(dirname "$0")
cd "$work"
work=$PWD
iface=com.google.android.moseyservice.IMoseyService/default
if pidof mosey_server >/dev/null || service check "$iface" | grep -q ": found"; then
    echo "Mosey is already active; skipping duplicate launch."
    service check "$iface"
    exit 0
fi
[ "$(getenforce)" = Enforcing ] || { echo "Expected SELinux Enforcing"; exit 1; }
ls -lZ /vendor/bin/mosey_server "$work/lib64/libmosey_daemon_ffi.so"
parent_ns=$(readlink /proc/self/ns/mnt)
nohup /data/adb/ksu/bin/busybox unshare -m --propagation private \
    /system/bin/sh "$work/private-start.sh" "$parent_ns" </dev/null >"$work/start.log" 2>&1 &
pid=$!
echo "Session directory: $work"
echo "Launcher PID: $pid"
for i in 1 2 3 4 5; do
    sleep 1
    if [ ! -d "/proc/$pid" ]; then break; fi
    if [ "$(readlink "/proc/$pid/exe")" = /vendor/bin/mosey_server ]; then
        if service check "$iface" | grep -q ": found"; then break; fi
    fi
done
cat "$work/start.log"
service check "$iface"
if [ "$(readlink "/proc/$pid/exe" 2>/dev/null || true)" != /vendor/bin/mosey_server ]; then
    echo "The expected vendor process did not stay up."
    logcat -b all -d -t 1400 | grep -iE "mosey|CANNOT LINK EXECUTABLE" | tail -n 24 || true
    exit 1
fi
ctx=$(cat "/proc/$pid/attr/current" | tr -d '\000')
echo "SELinux: $ctx"
grep -E "^(Uid|Gid|Groups|CapEff):" "/proc/$pid/status"
if [ "$ctx" != u:r:mosey_server:s0 ] ||
   [ "$(readlink "/proc/$pid/ns/mnt")" = "$parent_ns" ] ||
   ! grep -Fq " /vendor/lib64/libmosey_daemon_ffi.so" "/proc/$pid/maps" ||
   ! grep -Eq "^Uid:[[:space:]]+1000[[:space:]]+1000[[:space:]]+1000[[:space:]]+1000$" "/proc/$pid/status" ||
   ! grep -Eq "^Gid:[[:space:]]+1000[[:space:]]+1000[[:space:]]+1000[[:space:]]+1000$" "/proc/$pid/status" ||
   ! grep -Eq "^Groups:.*[[:space:]]3003([[:space:]]|$)" "/proc/$pid/status" ||
   ! grep -Eq "^CapEff:[[:space:]]+0*3000$" "/proc/$pid/status"; then
    echo "Unexpected credentials, namespace or library mapping. Stopping this instance."
    kill "$pid"
    exit 1
fi
echo "To stop this instance:"
echo "su -c '[ \"\$(readlink /proc/$pid/exe)\" = /vendor/bin/mosey_server ] && kill $pid'"
