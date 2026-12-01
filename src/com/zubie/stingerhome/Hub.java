package com.zubie.stingerhome;
import android.content.Context;
import android.content.SharedPreferences;
/** Compatibility shim so the copied VehicleSource can read calibration prefs. */
public final class Hub {
    private Hub() {}
    public static SharedPreferences prefs;
    public static void init(Context c) {
        if (prefs == null) prefs = c.getApplicationContext().getSharedPreferences("stingerhome", Context.MODE_PRIVATE);
    }
}
