package io.github.muxue1230.mi.api.unit;

/**
 * 温度工具。MI 内部一律用整数定点：单位 0.1 K（主规格 8.7）。
 * 例如 1500 °C = 17731（0.1 K）。
 */
public final class Temperature {
    /** 0 °C 对应的 0.1 K 值。 */
    public static final int ZERO_CELSIUS = 2732;
    /** 默认环境温度 20 °C。 */
    public static final int AMBIENT = ofCelsius(20);
    public static final int ABSOLUTE_ZERO = 0;

    private Temperature() {}

    public static int ofCelsius(double celsius) {
        return (int) Math.round(celsius * 10.0) + ZERO_CELSIUS;
    }

    public static int ofKelvin(double kelvin) {
        return (int) Math.round(kelvin * 10.0);
    }

    public static double toCelsius(int deciKelvin) {
        return (deciKelvin - ZERO_CELSIUS) / 10.0;
    }

    public static double toKelvin(int deciKelvin) {
        return deciKelvin / 10.0;
    }

    public static String format(int deciKelvin) {
        return String.format("%.1f °C", toCelsius(deciKelvin));
    }
}
