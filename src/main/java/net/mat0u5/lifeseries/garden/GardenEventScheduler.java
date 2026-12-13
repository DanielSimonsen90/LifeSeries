package net.mat0u5.lifeseries.garden;

import java.util.*;
import java.util.function.Consumer;

/** Server-thread scheduler; caller advances only during the native running session. */
public final class GardenEventScheduler {
    private final Set<String> activated = new HashSet<>();
    private long offsetTicks;
    public void tick(long elapsedTicks, List<GardenEventConfig.Phase> phases, Consumer<String> activate) {
        for(var phase:phases) {
            if(elapsedTicks+offsetTicks < phase.minute*1200L) break;
            fire(phase,activate);
        }
    }
    public boolean next(long elapsedTicks,List<GardenEventConfig.Phase> phases,Consumer<String> activate) {
        for(var phase:phases) {
            if(phase.activate.stream().allMatch(id->activated.contains(GardenEventConfig.normalize(id)))) continue;
            offsetTicks=phase.minute*1200L-elapsedTicks;
            fire(phase,activate); return true;
        }
        return false;
    }
    private void fire(GardenEventConfig.Phase phase,Consumer<String> activate) {
        for(String raw:phase.activate) {
            String id=GardenEventConfig.normalize(raw);
            if(activated.contains(id)) continue;
            activate.accept(id);
            activated.add(id);
        }
    }
    public Set<String> activated() { return Set.copyOf(activated); }
}
