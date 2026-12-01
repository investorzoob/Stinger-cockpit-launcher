#!/system/bin/sh
# NEMESIS Manager Launch ([app.0]). No package=/component= in NEMESIS.data
# so NEMESIS does not pm uninstall the app on an update.
export PATH=/sbin:/vendor/bin:/system/sbin:/system/bin:/system/xbin
if ! pm path com.zubie.stingerhome 2>/dev/null | grep -q "^package:"; then
    echo "Stinger Cockpit isn't installed: reinstall the package"
    exit 1
fi
am start -n com.zubie.stingerhome/.MainActivity >/dev/null 2>&1 || { echo "couldn't open Stinger Cockpit"; exit 1; }
exit 0
