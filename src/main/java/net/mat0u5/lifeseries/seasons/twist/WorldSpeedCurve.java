package net.mat0u5.lifeseries.seasons.twist;

/** Tick-rate and daylight compensation rules used by Time Dilation. */
public final class WorldSpeedCurve {
    private WorldSpeedCurve() {}

    public static float rateAt(float progress, float minimum, float normal, float maximum) {
        float rate = progress < 0.5f
                ? minimum + (normal - minimum) * (progress * 2)
                : normal + (maximum - normal) * (progress * 2 - 1);
        return Math.min(rate, maximum);
    }

    public static float daylightCompensation(float serverRate) {
        return (serverRate - 20) / 2.0f;
    }

    public static boolean shouldRestoreDefault(boolean timeDilation, int timeControlTicks, float currentRate) {
        return !timeDilation && timeControlTicks <= 0 && currentRate != 20;
    }
}
