#!/system/bin/sh
[ "$KSU_METAMODULE" = mmrs ] || abort "Install and activate Magic Mount-rs before installing this module."
[ "$(getprop ro.product.vendor.model)" = SM-S9380 ] || abort "Requires SM-S9380."
case "$(getprop ro.vendor.build.version.incremental):$(getprop ro.system.build.version.incremental)" in
    S9380ZCUECZJ1:S9380ZCUECZJ1|S9380ZCUFDZL4:S9380ZCUFDZL4) ;;
    *) abort "Requires matching CHC CZJ1 or DZL4 system and vendor." ;;
esac
[ -x /data/adb/ksu/bin/busybox ] || abort "KernelSU BusyBox is required."
/data/adb/ksu/bin/busybox unshare -m --propagation private /system/bin/true || abort "Private mount namespaces are unavailable."
for part in vendor system_ext product; do
    [ -L "/system/$part" ] || abort "Unexpected /system/$part layout."
done
installed=/data/adb/modules/s9380_chc_mosey
(cd "$MODPATH" && sha256sum -c payload.sha256) || abort "Firmware payload checksum mismatch."
[ ! -e "$MODPATH/system/vendor/lib64" ] || abort "Unexpected vendor/lib64 directory. Install into a clean staging directory."
for file in /vendor/bin/mosey_server /vendor/etc/init/mosey.rc /vendor/lib64/libmosey_daemon_ffi.so /vendor/etc/vintf/manifest/manifest_mosey.xml /product/etc/vintf/compatibility_matrix.xml /system_ext/priv-app/MoseyApp/MoseyApp.apk /system_ext/etc/permissions/privapp-permissions-com.google.android.mosey.xml /system_ext/etc/default-permissions/default-permissions-com.google.android.mosey.xml; do
    [ -e "$file" ] || continue
    grep -qx 'id=s9380_chc_mosey' "$installed/module.prop" &&
        cmp -s "$file" "$installed/system$file" || abort "Conflicting file: $file"
    # Match the legacy public library against the new private copy.
    source="$MODPATH/system$file"
    if [ "$file" = /vendor/lib64/libmosey_daemon_ffi.so ]; then
        source="$MODPATH/lib64/libmosey_daemon_ffi.so"
    fi
    cmp -s "$file" "$source" || abort "Conflicting file: $file"
done
label_file() {
    file=$MODPATH/$1
    chown "0:$2" "$file" && chmod "$3" "$file" && chcon "u:object_r:$4:s0" "$file" || abort "Cannot set original metadata on $1"
}
set_perm_recursive "$MODPATH/system" 0 0 0755 0644 u:object_r:system_file:s0
label_file system/vendor 2000 0755 vendor_file
label_file system/vendor/bin 2000 0751 vendor_file
label_file system/vendor/etc 2000 0755 vendor_configs_file
label_file system/vendor/etc/vintf 2000 0755 vendor_configs_file
label_file system/vendor/etc/vintf/manifest 2000 0755 vendor_configs_file
label_file system/vendor/bin/mosey_server 2000 0755 mosey_server_exec
label_file lib64 0 0755 vendor_file
# This shared object contains Mosey code. Restrict it to the daemon type.
label_file lib64/libmosey_daemon_ffi.so 0 0644 mosey_server_exec
label_file system/vendor/etc/vintf/manifest/manifest_mosey.xml 0 0644 vendor_configs_file
label_file system/system_ext/priv-app/MoseyApp 0 0755 system_file
set_perm "$MODPATH/private-start.sh" 0 0 0700
set_perm "$MODPATH/boot-completed.sh" 0 0 0755
set_perm "$MODPATH/autostart.sh" 0 0 0700
set_perm "$MODPATH/mosey-start" 0 0 0700
set_perm "$MODPATH/launch-session.sh" 0 0 0700
ui_print "- Mosey uses a private library mount. No global vendor/lib64 overlay."
if [ -f "$installed/initrc/mosey.rc" ]; then
    ui_print "- Upgrading legacy Mosey. Apply the module update and check for stale mounts."
fi
