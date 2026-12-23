#!/system/bin/sh
set_perm "$MODPATH/apply.sh" 0 0 0755
set_perm "$MODPATH/service.sh" 0 0 0755
/system/bin/sh "$MODPATH/apply.sh" || abort "Unable to read Peridot Tweaks settings"
ui_print "Installing Peridot Tweaks APK"
stage=$(mktemp -d /data/local/tmp/peridot.XXXXXX) || abort "Cannot create staging directory"
apk="$stage/PeridotTweaks.apk"
chmod 755 "$stage"
cp "$MODPATH/PeridotTweaks.apk" "$apk" && chmod 644 "$apk" && pm install -r "$apk" || {
    rm -f "$apk"
    rmdir "$stage"
    abort "APK installation failed. Check the signing certificate."
}
rm -f "$apk"
rmdir "$stage"
ui_print "Enable Peridot Tweaks in LSPosed and check the recommended scope."
