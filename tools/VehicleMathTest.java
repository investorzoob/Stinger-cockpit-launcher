package com.zubie.stingerhome;

/** Host tests for outside-temp and 12V range checks. Run with tools/run_tests.sh. */
public final class VehicleMathTest {
    private static int fails;

    public static void main(String[] args) {
        // Live Stinger dumpsys: 15.0 C / 59.0 F, state 65535 (0xffff normal)
        eq("live F", 59.0, VehicleMath.ambientF(59.0f, 65535, 15.0f, 65535));
        eq("live C fallback", 59.0, VehicleMath.ambientF(null, 255, 15.0f, 65535));
        eq("reject invalid F state, use C", 59.0, VehicleMath.ambientF(59.0f, 255, 15.0f, 65535));
        eq("reject 100000 sentinel", null, VehicleMath.ambientF(100000f, 65535, 100000f, 65535));
        eq("onOuterTempChanged F", 59.0, VehicleMath.outerTempF(59.0f, 1));
        eq("onOuterTempChanged C", 59.0, VehicleMath.outerTempF(15.0f, 0));

        yes("soc 86", VehicleMath.validSoc(86.0));
        yes("soc 0", VehicleMath.validSoc(0.0));
        yes("soc 100", VehicleMath.validSoc(100.0));
        no("soc 255", VehicleMath.validSoc(255.0));
        no("soc -1", VehicleMath.validSoc(-1.0));
        no("soc null", VehicleMath.validSoc(null));
        no("socStatus flag 1", VehicleMath.validSocStatus(1.0));
        yes("socStatus 72", VehicleMath.validSocStatus(72.0));

        if (fails > 0) {
            System.err.println(fails + " failed");
            System.exit(1);
        }
        System.out.println("VehicleMathTest ok");
    }

    private static void eq(String name, Double expect, Double got) {
        boolean ok = expect == null ? got == null : got != null && Math.abs(expect - got) < 0.05;
        if (!ok) {
            fails++;
            System.err.println("FAIL " + name + ": expected " + expect + " got " + got);
        }
    }

    private static void yes(String name, boolean v) { if (!v) { fails++; System.err.println("FAIL " + name); } }
    private static void no(String name, boolean v) { if (v) { fails++; System.err.println("FAIL " + name); } }
}
