#!/system/bin/sh
set -eu
moddir=$1
umask 077
iface=com.google.android.moseyservice.IMoseyService/default
bound() { service check "$iface" | grep -q ': found'; }
report() { log -t MoseyAutostart "$*"; }
fail() { report "$*"; exit 1; }
enabled() { [ ! -e "$moddir/disable" ] && [ ! -e "$moddir/remove" ]; }

enabled || exit 0
bound && exit 0
case "$(getprop ro.vendor.build.version.incremental):$(getprop ro.system.build.version.incremental)" in
    S9380ZCUECZJ1:S9380ZCUECZJ1|S9380ZCUFDZL4:S9380ZCUFDZL4) ;;
    *) fail "Unexpected system/vendor pair" ;;
esac
[ "$(getenforce)" = Enforcing ] || fail "Expected SELinux Enforcing"

# Only one boot hook is installed. Serialize overlapping hook invocations.
lock=/dev/.s9380_chc_mosey_start
mkdir "$lock" 2>/dev/null || { report "Another startup holds $lock"; exit 0; }
trap 'rmdir "$lock"' EXIT
trap 'exit 1' HUP INT TERM
tries=0
while :; do
    enabled || exit 0
    bound && exit 0
    sm=$(pidof servicemanager || true)
    if [ -n "$sm" ] && [ "$(getprop apex.all.ready)" = true ] &&
       [ -r "/proc/$sm/root/vendor/etc/vintf/manifest/manifest_mosey.xml" ] &&
       [ -x /vendor/bin/mosey_server ] && [ -r "$moddir/lib64/libmosey_daemon_ffi.so" ]; then break; fi
    tries=$((tries + 1))
    [ "$tries" -lt 30 ] || fail "Mosey mounts or service manager unavailable"
    sleep 1
done

# Only refresh a known false isDeclared result.
declared() { service call manager 9 s16 "$iface"; }
case "$(declared)" in
    *'00000000 00000001'*) ;;
    *'00000000 00000000'*)
        info="/proc/$sm/root/apex/apex-info-list.xml"
        [ -f "$info" ] && touch -c -m "$info" || fail "Unable to refresh VINTF cache"
        case "$(declared)" in *'00000000 00000001'*) ;; *) fail "Mosey HAL still undeclared";; esac ;;
    *) fail "Unexpected service manager reply";;
esac
enabled || exit 0
bound && exit 0
case "$(getprop init.svc.mosey_server)" in
    ''|stopped) ;;
    *) fail "Legacy init service active. Refresh the module RC cache and restart." ;;
esac
if ! pidof mosey_server >/dev/null; then
    /system/bin/sh "$moddir/launch-session.sh" >"$moddir/autostart.log" 2>&1 ||
        fail "Session start failed; see autostart.log"
fi
for attempt in 1 2 3 4 5; do
    if bound; then report "Mosey Binder registered"; exit 0; fi
    sleep 1
done
fail "Mosey Binder did not register"
