package net.mat0u5.lifeseries.seasons.twist;

import java.util.EnumSet;
import java.util.Set;

/** Resolves the managed objective group; independent objectives are never mutually exclusive. */
public final class CustomLifeObjectiveActivation {
    public enum Mode { EXCLUSIVE, COMBINED, EXECUTOR_CHOICE }
    public enum Objective { BOOGEYMAN, SECRET_SOCIETY, SECRET_TASKS }

    private CustomLifeObjectiveActivation() {}

    /**
     * In exclusive mode the session scheduler supplies the selected objective. In executor-choice
     * mode it supplies the authorized executor's selection. While a choice is pending, only
     * independent objectives can start.
     */
    public static Set<Objective> resolve(Mode mode, Set<Objective> enabled, Objective choice) {
        EnumSet<Objective> active = EnumSet.noneOf(Objective.class);
        active.addAll(enabled);
        if (mode == Mode.COMBINED) return Set.copyOf(active);
        active.remove(Objective.SECRET_TASKS);
        if (choice != null && !active.contains(choice)) {
            throw new IllegalArgumentException("Objective is not eligible for this selection: " + choice);
        }
        if (active.size() > 1 || choice != null) {
            active.clear();
            if (choice != null) active.add(choice);
        }
        if (enabled.contains(Objective.SECRET_TASKS)) active.add(Objective.SECRET_TASKS);
        return Set.copyOf(active);
    }
}
