package net.mat0u5.lifeseries.seasons.twist;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;

/** Selection and timing rules shared by the legacy Wild Life rotation and Callback finale. */
public final class WildcardRotation {
    private WildcardRotation() {}

    public static <T> T choose(List<T> candidates, Predicate<T> excluded, T protectIfPossible, Random random) {
        List<T> eligible = new ArrayList<>(candidates);
        eligible.removeIf(excluded);
        if (eligible.isEmpty()) return null;
        if (protectIfPossible != null) {
            eligible.remove(protectIfPossible);
            if (eligible.isEmpty()) return protectIfPossible;
        }
        return eligible.get(random.nextInt(eligible.size()));
    }

    public static double allWildcardsThreshold(double turnOff, int length) {
        return turnOff - 6000.0 / length;
    }

    public static double finalRotationThreshold(double turnOff, int length) {
        return turnOff - 6600.0 / length;
    }

    public static int activeTarget(double progress, double allWildcardsThreshold) {
        double fraction = progress / allWildcardsThreshold;
        if (fraction < 0.25) return 1;
        if (fraction < 0.5) return 2;
        if (fraction < 0.75) return 3;
        return 4;
    }

    public static int activationInterval(int initial, double progress) {
        return (int) (initial * Math.max(0.5, 1.0 - progress));
    }

    public static int deactivationInterval(int initial, double progress, double turnOff) {
        double factor = 1 + (progress / turnOff) * 4;
        return (int) (initial * Math.max(1, Math.min(5, factor)));
    }
}
