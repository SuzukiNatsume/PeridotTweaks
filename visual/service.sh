#!/system/bin/sh
MODDIR=${0%/*}
cd "$MODDIR" || exit 1
while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 3; done
echo $$ > watcher.pid
/system/bin/sh "$MODDIR/apply.sh" || log -t PeridotVisual "Initial sync failed"
exec /data/adb/ksu/bin/busybox inotifyd "$MODDIR/apply.sh" /data/system/users/0:yw
