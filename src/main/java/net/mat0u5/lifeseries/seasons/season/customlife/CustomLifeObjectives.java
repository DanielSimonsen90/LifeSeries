package net.mat0u5.lifeseries.seasons.season.customlife;

import net.mat0u5.lifeseries.seasons.twist.TwistIds;
import com.google.gson.Gson;
import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.seasons.boogeyman.Boogeyman;
import net.mat0u5.lifeseries.seasons.boogeyman.BoogeymanManager.BoogeymanRollType;
import net.mat0u5.lifeseries.seasons.secretsociety.SocietyMember;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeObjectiveActivation;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeObjectiveActivation.Objective;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile;
import net.mat0u5.lifeseries.seasons.twist.Twist;
import net.mat0u5.lifeseries.seasons.twist.TwistActivationContext;
import net.mat0u5.lifeseries.seasons.twist.TwistOwnership;
import net.mat0u5.lifeseries.seasons.twist.TwistSelection;
import net.mat0u5.matlib.utils.other.Time;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

final class CustomLifeObjectives {
    static final String BOOGEYMAN = TwistIds.BOOGEYMAN;
    static final String SOCIETY = TwistIds.SECRET_SOCIETY;
    private static final Gson GSON = new Gson();

    private CustomLifeObjectives() {}

    static CustomLifeProfile effectiveProfile(CustomLifeProfile profile) {
        var enabled = EnumSet.noneOf(Objective.class);
        var ownership = new LinkedHashMap<>(profile.selection().ownership());
        if (ownership.get(BOOGEYMAN) == TwistOwnership.PERSISTENT) enabled.add(Objective.BOOGEYMAN);
        if (ownership.get(SOCIETY) == TwistOwnership.PERSISTENT) enabled.add(Objective.SECRET_SOCIETY);

        var settings = profile.settings().getOrDefault(BOOGEYMAN, Map.of());
        var mode = settings.get("activation_mode") instanceof CustomLifeProfile.Text text
                ? CustomLifeObjectiveActivation.Mode.valueOf(text.value().toUpperCase(Locale.ROOT))
                : CustomLifeObjectiveActivation.Mode.EXECUTOR_CHOICE;
        Objective choice = settings.get("choice") instanceof CustomLifeProfile.Text text
                ? Objective.valueOf(text.value().toUpperCase(Locale.ROOT)) : null;
        if (mode == CustomLifeObjectiveActivation.Mode.EXCLUSIVE && choice == null && enabled.size() > 1) {
            choice = Objective.BOOGEYMAN;
        }

        if (mode == CustomLifeObjectiveActivation.Mode.EXECUTOR_CHOICE && choice == null) {
            enabled.clear();
        }
        var active = CustomLifeObjectiveActivation.resolve(mode, enabled, choice);
        if (!active.contains(Objective.BOOGEYMAN)) ownership.put(BOOGEYMAN, TwistOwnership.DISABLED);
        if (!active.contains(Objective.SECRET_SOCIETY)) ownership.put(SOCIETY, TwistOwnership.DISABLED);
        return new CustomLifeProfile(profile.schemaVersion(), profile.id(), new TwistSelection(ownership),
                profile.rotation(), profile.settings());
    }

    static Twist boogeyman(CustomLife season) {
        var manager = season.boogeymanManager;
        return new ObjectiveBinding<BoogeyState>(BOOGEYMAN, BoogeyState.class) {
            @Override void enable(boolean enabled) { LifeSeries.seasonConfig.BOOGEYMAN.set(enabled); }
            @Override void clear() { manager.resetBoogeymen(); }
            @Override long due() { return Time.minutes(manager.BOOGEYMAN_CHOOSE_MINUTE.get()).getTicks(); }
            @Override void fire() {
                if (!manager.boogeymanChosen) {
                    manager.boogeymenChooseRandom(new ArrayList<>(season.livesManager.getAlivePlayers()),
                            BoogeymanRollType.NORMAL);
                }
            }

            @Override BoogeyState snapshot(boolean fired) {
                return new BoogeyState(fired, manager.boogeymanChosen, List.copyOf(manager.rolledPlayers),
                        manager.boogeymen.stream().map(BoogeyEntry::new).toList());
            }

            @Override boolean recover(BoogeyState saved) {
                manager.boogeymanChosen = saved.chosen();
                manager.rolledPlayers = new ArrayList<>(saved.rolled());
                manager.boogeymen = new ArrayList<>(saved.entries().stream().map(BoogeyEntry::restore).toList());
                for (Boogeyman boogeyman : manager.boogeymen) {
                    var player = boogeyman.getPlayer();
                    if (player != null) manager.onPlayerFinishJoining(player);
                }
                return saved.fired();
            }
        };
    }

    static Twist society(CustomLife season) {
        var manager = season.secretSociety;
        return new ObjectiveBinding<SocietyState>(SOCIETY, SocietyState.class) {
            @Override void enable(boolean enabled) {
                season.setSocietyContext(enabled ? context() : null);
                LifeSeries.seasonConfig.SECRET_SOCIETY.set(enabled);
            }
            @Override void clear() { manager.forceEndSociety(); }
            @Override long due() { return Time.minutes(manager.START_TIME.get()).getTicks(); }
            @Override void fresh() {
                manager.societyEnded = false;
                manager.societyStarted = false;
            }
            @Override void fire() {
                if (!manager.societyStarted && !manager.societyEnded) manager.startSociety(null);
            }

            @Override SocietyState snapshot(boolean fired) {
                return new SocietyState(fired, manager.societyStarted, manager.societyEnded, manager.timer.getMicros(),
                        manager.secretWord, manager.members.stream().map(MemberEntry::new).toList());
            }

            @Override boolean recover(SocietyState saved) {
                manager.societyStarted = saved.started();
                manager.societyEnded = saved.ended();
                manager.timer = Time.micros(saved.timer());
                manager.secretWord = saved.word();
                manager.members = new ArrayList<>(saved.members().stream().map(MemberEntry::restore).toList());
                manager.getMembers().forEach(player -> player.addTag("society_member"));
                return saved.fired();
            }
        };
    }

    private abstract static class ObjectiveBinding<S> implements Twist {
        private final String id;
        private final Class<S> type;
        private long deadline;
        private boolean fired;
        private S restored;
        private TwistActivationContext context;

        ObjectiveBinding(String id, Class<S> type) {
            this.id = id;
            this.type = type;
        }

        @Override public String id() { return id; }

        @Override
        public void activate(TwistActivationContext context) {
            this.context = context;
            deadline = due();
            enable(true);
            if (restored != null) {
                fired = recover(restored);
                restored = null;
            } else {
                fresh();
            }
        }

        @Override
        public void onSessionTick() {
            if (fired || context.clock().elapsedTicks() < deadline) return;
            fire();
            fired = true;
        }

        @Override
        public void deactivate() {
            try { clear(); }
            finally { enable(false); }
        }

        @Override public String saveState() { return GSON.toJson(snapshot(fired)); }

        @Override public void restoreState(String state) { restored = GSON.fromJson(state, type); }

        final TwistActivationContext context() { return context; }
        void fresh() {}
        abstract void enable(boolean enabled);
        abstract void clear();
        abstract long due();
        abstract void fire();
        abstract S snapshot(boolean fired);
        abstract boolean recover(S saved);
    }

    private record BoogeyState(boolean fired, boolean chosen, List<UUID> rolled, List<BoogeyEntry> entries) {}
    private record SocietyState(boolean fired, boolean started, boolean ended, long timer,
                                String word, List<MemberEntry> members) {}

    private record BoogeyEntry(UUID id, String name, boolean cured, boolean failed, boolean died,
                               int kills, long elapsed) {
        BoogeyEntry(Boogeyman value) {
            this(value.uuid, value.name, value.cured, value.failed, value.died, value.killsNeeded,
                    value.timeBoogeyman.getMicros());
        }

        Boogeyman restore() {
            var value = new Boogeyman(id, name);
            value.cured = cured;
            value.failed = failed;
            value.died = died;
            value.killsNeeded = kills;
            value.timeBoogeyman = Time.micros(elapsed);
            return value;
        }
    }

    private record MemberEntry(UUID id, boolean initiated) {
        MemberEntry(SocietyMember value) { this(value.uuid, value.initiated); }

        SocietyMember restore() {
            var member = new SocietyMember(id);
            member.initiated = initiated;
            return member;
        }
    }
}
