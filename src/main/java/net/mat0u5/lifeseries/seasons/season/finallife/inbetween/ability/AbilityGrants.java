package net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Stores grants by their persistent owner, independently of the online player controlling them. */
final class AbilityGrants {
    private final Map<UUID, List<Ability>> grants = new HashMap<>();

    Map<UUID, List<Ability>> all() {
        return grants;
    }

    List<Ability> forOwner(UUID owner) {
        return grants.getOrDefault(owner, List.of());
    }

    Ability find(UUID owner, Abilities kind) {
        for (Ability ability : forOwner(owner)) {
            if (ability.ability() == kind) return ability;
        }
        return null;
    }

    void add(UUID owner, Ability ability) {
        List<Ability> owned = grants.computeIfAbsent(owner, ignored -> new ArrayList<>());
        assignTriggerSlot(owner, ability);
        owned.add(ability);
    }

    void clear(UUID owner) {
        grants.put(owner, new ArrayList<>());
    }

    void remove(UUID owner, Ability ability) {
        grants.get(owner).remove(ability);
    }

    void assignTriggerSlot(UUID owner, Ability ability) {
        if (!ability.hasKeyTrigger() || !ability.grant().equipped() || ability.getTriggerSlot() >= 0) return;
        Set<Integer> used = new HashSet<>();
        for (Ability other : forOwner(owner)) {
            if (other != ability) used.add(other.getTriggerSlot());
        }
        for (int slot = 0; slot < Ability.TRIGGER_KEYBIND_SLOTS; slot++) {
            if (!used.contains(slot)) {
                ability.setTriggerSlot(slot);
                return;
            }
        }
    }
}
