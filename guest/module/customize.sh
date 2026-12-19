# Sourced by Magisk. Fail closed outside the intended Android guest.
[ "$BOOTMODE" = true ] || abort "Install from Magisk in the running VM only."
[ "$API" = 35 ] && [ "$ARCH" = arm64 ] || abort "Requires Android 15 ARM64."
[ "$MAGISK_VER_CODE" -ge 30700 ] || abort "Requires Magisk 30.7 or newer."
[ -f /system/etc/vmos-logd-profile ] && [ -f /vendor/etc/init/vmos-audio.rc ] || abort "VMOS+ guest markers missing. Do not install on a physical phone."
[ -s "$MODPATH/system/app/DreamOSHome/DreamOSHome.apk" ] || abort "Missing DreamOS Home."
ui_print "DreamOS Home • restart the guest and open DreamOS."
ui_print "The current launcher remains available."
