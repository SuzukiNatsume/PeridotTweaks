#!/system/bin/sh
# Android persists Secure settings via an atomic rename.
case "${3-}" in ""|settings_secure.xml) ;; *) exit 0 ;; esac
cd "${0%/*}" || exit 1
[ ! -f disable ] && [ ! -f remove ] || exit 0
read_flag() {
    value=$(settings --user 0 get secure "$1") || return 1
    case "$value" in 0) echo 0 ;; 1|null) echo 1 ;; *) return 1 ;; esac
}
blur=$(read_flag peridot_app_blur) || exit 1
font=$(read_flag peridot_font_animation) || exit 1
master=$(settings --user 0 get secure peridot_visual_master) || exit 1
if [ "$font" = 1 ]; then anim=enable; else anim=disable; fi
if [ "$master" = 0 ]; then blur=0; anim=disable; fi
props="ro.launcher.blur.appLaunch=$blur
ro.miui.ui.font.animation=$anim"
if [ "$(cat system.prop)" != "$props" ]; then
    printf '%s\n' "$props" > system.prop.tmp && chmod 644 system.prop.tmp &&
        mv -f system.prop.tmp system.prop || exit 1
fi
apply_prop() {
    [ "$(getprop "$1")" = "$2" ] || /data/adb/ksu/bin/resetprop -n "$1" "$2"
}
apply_prop ro.launcher.blur.appLaunch "$blur"
apply_prop ro.miui.ui.font.animation "$anim"
