package com.zubie.stingerhome;

/**
 * Range checks and unit conversion for outside temperature and 12V charge.
 * Kept free of Android types so the host tests can run on a plain JVM.
 */
final class VehicleMath {
    private VehicleMath() { }

    /** DATC stores an out-of-range ambient reading as 100000.0. */
    static final float INVALID_TEMP = 100000f;
    /** TemperatureDisplayState: 0xffff normal, 0xff invalid, 0xfe sensor error, 0 off. */
    static final int STATE_NORMAL = 0xffff;
    static final int STATE_INVALID = 0xff;
    static final int STATE_SENSOR_ERROR = 0xfe;
    static final int STATE_OFF = 0;

    static boolean validSoc(Double v) {
        return v != null && v >= 0 && v <= 100 && v != 255;
    }

    /**
     * getSocStatus is a status flag on some firmwares (0/1) and a percent on others.
     * Treat only 2..100 as a charge percent so a flag cannot show as 0% or 1%.
     */
    static boolean validSocStatus(Double v) {
        return v != null && v >= 2 && v <= 100;
    }

    static boolean validTempF(float f) {
        return !Float.isNaN(f) && f != INVALID_TEMP && f > -60f && f < 160f;
    }

    static boolean validTempC(float c) {
        return !Float.isNaN(c) && c != INVALID_TEMP && c > -50f && c < 70f;
    }

    /** 0xffff / 65535 is normal; 255, 0xfe and 0 mean the matching value is not usable. */
    static boolean stateUsable(Integer state) {
        if (state == null) return true;
        int s = state.intValue();
        if (s == STATE_NORMAL || s == -1) return true;
        if (s == STATE_INVALID || s == 255 || s == STATE_SENSOR_ERROR || s == STATE_OFF) return false;
        return true;
    }

    static Double toFahrenheit(float value, int unit) {
        if (unit == 1) { // DatcStatus / getTemperatureUnit: 1 = °C
            if (!validTempC(value)) return null;
            return Double.valueOf(value * 1.8 + 32.0);
        }
        if (unit == 2) { // DatcStatus / getTemperatureUnit: 2 = °F
            if (!validTempF(value)) return null;
            return Double.valueOf(value);
        }
        // Unknown unit: pick the scale that fits a plausible outside reading.
        if (validTempF(value) && value > 50f) return Double.valueOf(value);
        if (validTempC(value)) return Double.valueOf(value * 1.8 + 32.0);
        if (validTempF(value)) return Double.valueOf(value);
        return null;
    }

    /**
     * Prefer Fahrenheit on a US car (HMG-API: cluster shows °F; Celsius state is often 255).
     * Fall back to Celsius converted to °F.
     */
    static Double ambientF(Float f, Integer stateF, Float c, Integer stateC) {
        if (f != null && validTempF(f.floatValue()) && stateUsable(stateF))
            return Double.valueOf(f.floatValue());
        if (c != null && validTempC(c.floatValue()) && stateUsable(stateC))
            return Double.valueOf(c.floatValue() * 1.8 + 32.0);
        return null;
    }

    /** onOuterTempChanged unit: 0 = °C, 1 = °F. */
    static Double outerTempF(float temp, int unit) {
        if (unit == 1) {
            if (!validTempF(temp)) return null;
            return Double.valueOf(temp);
        }
        if (unit == 0) {
            if (!validTempC(temp)) return null;
            return Double.valueOf(temp * 1.8 + 32.0);
        }
        return toFahrenheit(temp, unit);
    }
}
