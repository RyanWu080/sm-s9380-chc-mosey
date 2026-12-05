#!/system/bin/sh
[ "$KSU_METAMODULE" = mmrs ] || abort "Install and activate Magic Mount-rs before installing this module."
[ "$(getprop ro.product.vendor.model)" = SM-S9380 ] || abort "Requires SM-S9380."
[ "$(getprop ro.vendor.build.version.incremental)" = S9380ZCUECZJ1 ] || abort "Vendor firmware differs from the analyzed CHC CZJ1 build."
[ "$(getprop ro.system.build.version.incremental)" = S9380ZCUECZJ1 ] || abort "System firmware differs from the analyzed CHC CZJ1 build."
/data/adb/ksud initrc --help >/dev/null 2>&1 || abort "This ksud lacks custom init RC support."
for part in vendor system_ext product; do
    [ -L "/system/$part" ] || abort "Unexpected /system/$part layout."
done
installed=/data/adb/modules/s9380_chc_mosey
for file in /vendor/bin/mosey_server /vendor/etc/init/mosey.rc /vendor/lib64/libmosey_daemon_ffi.so /vendor/etc/vintf/manifest/manifest_mosey.xml /product/etc/vintf/compatibility_matrix.xml /system_ext/priv-app/MoseyApp/MoseyApp.apk /system_ext/etc/permissions/privapp-permissions-com.google.android.mosey.xml /system_ext/etc/default-permissions/default-permissions-com.google.android.mosey.xml; do
    [ -e "$file" ] || continue
    # Allow this module's active, byte-identical base on an in-place update.
    grep -qx 'id=s9380_chc_mosey' "$installed/module.prop" &&
        cmp -s "$file" "$installed/system$file" &&
        cmp -s "$file" "$MODPATH/system$file" || abort "Conflicting file: $file"
done
(cd "$MODPATH" && sha256sum -c payload.sha256) || abort "Firmware payload checksum mismatch."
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
label_file system/vendor/lib64 2000 0755 vendor_file
label_file system/vendor/bin/mosey_server 2000 0755 mosey_server_exec
label_file system/vendor/lib64/libmosey_daemon_ffi.so 0 0644 vendor_file
label_file system/vendor/etc/vintf/manifest/manifest_mosey.xml 0 0644 vendor_configs_file
label_file system/system_ext/priv-app/MoseyApp 0 0755 system_file
set_perm "$MODPATH/initrc/mosey.rc" 0 0 0644
set_perm "$MODPATH/boot-completed.sh" 0 0 0755
set_perm "$MODPATH/autostart.sh" 0 0 0700
set_perm "$MODPATH/mosey-start" 0 0 0700
set_perm "$MODPATH/launch-session.sh" 0 0 0700
ui_print "- Original RC staged for KernelSU Next. Verify modules.rc before reboot."
