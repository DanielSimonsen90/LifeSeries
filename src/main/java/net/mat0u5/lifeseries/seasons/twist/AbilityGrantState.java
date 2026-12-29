package net.mat0u5.lifeseries.seasons.twist;

import java.util.EnumSet;
import java.util.Set;

/**
 * Why a player holds one ability and whether it is equipped.
 * A new state is an equipped Owned grant, which matches abilities saved before trials existed.
 * The holder should drop the ability once {@link #held()} is false.
 */
public final class AbilityGrantState {
    private final Set<TrialSource> trials = EnumSet.noneOf(TrialSource.class);
    private boolean owned = true;
    private boolean equipped = true;

    public boolean owned() { return owned; }
    public boolean equipped() { return equipped; }
    public boolean held() { return owned || !trials.isEmpty(); }
    public Set<TrialSource> trials() { return Set.copyOf(trials); }

    public void own() { owned = true; }
    public void equip(boolean value) { equipped = value; }
    public void addTrial(TrialSource source) { trials.add(source); }
    public boolean endTrial(TrialSource source) { return trials.remove(source); }

    public void trialOnly(TrialSource source) {
        owned = false;
        addTrial(source);
    }

    public void restore(boolean savedOwned, boolean savedEquipped, Set<TrialSource> savedTrials) {
        owned = savedOwned;
        equipped = savedEquipped;
        trials.clear();
        trials.addAll(savedTrials);
    }
}
