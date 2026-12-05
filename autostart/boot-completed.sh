#!/system/bin/sh
moddir=${0%/*}
exec /system/bin/nsenter -t 1 -m /system/bin/sh "$moddir/autostart.sh" "$moddir"
