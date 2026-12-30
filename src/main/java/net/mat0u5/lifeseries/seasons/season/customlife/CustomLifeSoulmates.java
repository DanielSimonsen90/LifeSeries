package net.mat0u5.lifeseries.seasons.season.customlife;

import net.mat0u5.lifeseries.seasons.twist.TwistIds;
import net.mat0u5.lifeseries.seasons.season.SoulmateControl;
import com.google.gson.Gson;
import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.abilities.SummonAbility;
import net.mat0u5.lifeseries.seasons.season.doublelife.DoubleLife;
import net.mat0u5.lifeseries.seasons.season.doublelife.SoulmateBond;
import net.mat0u5.lifeseries.seasons.twist.SoulmatePairs;
import net.mat0u5.lifeseries.seasons.twist.Twist;
import net.mat0u5.lifeseries.seasons.twist.TwistActivationContext;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.mat0u5.lifeseries.utils.other.TaskScheduler;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** An independent Double Life health and life bond for the active Custom Life session. */
final class CustomLifeSoulmates implements Twist, SoulmateControl {
    static final String ID = TwistIds.SOULMATE_BOND;
    private static final Gson GSON = new Gson();
    private final CustomLife season;
    private final Map<UUID, UUID> pairs = new HashMap<>();
    private TwistActivationContext context;
    private long nextCheck;

    CustomLifeSoulmates(CustomLife season) {
        this.season = season;
    }

    @Override public String id() {
        return ID;
    }

    @Override public void activate(TwistActivationContext activation) {
        context = activation;
        season.soulmateBinding = this;
        context.own(() -> {
            context = null;
            season.soulmateBinding = null;
        });
    }

    private boolean running() {
        return context != null && context.valid() && context.clock().running();
    }

    @Override public void onSessionTick() {
        long now = context.clock().elapsedTicks();
        if (now < season.soulmateAssignmentSeconds() * 20L || now < nextCheck) return;
        nextCheck = now + 20;
        pairUp();
        SoulmatePairs.uniquePairs(pairs).forEach((first, second) -> {
            var player = PlayerUtils.getPlayer(first);
            var online = player != null ? player : PlayerUtils.getPlayer(second);
            if (online != null) synchronize(online);
        });
    }

    /** Forced pairs go first, then the rest are matched at random around the prevented ones. */
    private void pairUp() {
        var available = new ArrayList<>(LifeSeries.livesManager.getAlivePlayers());
        available.removeIf(player -> !eligible(player) || summonLinked(player) || pairs.containsKey(player.getUUID()));
        linkForced(available);
        Collections.shuffle(available);

        while (available.size() > 1) {
            var first = available.remove(0);
            var match = available
                    .stream()
                    .filter(candidate -> !prevented(first, candidate))
                    .findFirst();
            if (match.isEmpty()) continue;

            available.remove(match.get());
            link(first, match.get());
        }
    }

    private void linkForced(List<ServerPlayer> available) {
        var forced = DoubleLife.soulmatesForce.entrySet().iterator();

        while (forced.hasNext()) {
            var entry = forced.next();
            var first = PlayerUtils.getPlayer(entry.getKey());
            var second = PlayerUtils.getPlayer(entry.getValue());
            if (!available.contains(first) || !available.contains(second)) continue;

            available.remove(first);
            available.remove(second);
            link(first, second);
            forced.remove();
        }
    }

    private static boolean prevented(ServerPlayer first, ServerPlayer second) {
        return second.getUUID().equals(DoubleLife.soulmatesPrevent.get(first.getUUID()))
                || first.getUUID().equals(DoubleLife.soulmatesPrevent.get(second.getUUID()));
    }

    private void link(ServerPlayer first, ServerPlayer second) {
        SoulmatePairs.link(pairs, first.getUUID(), second.getUUID());
        first.sendSystemMessage(Component.literal("Your soulmate is " + second.getScoreboardName() + "."));
        second.sendSystemMessage(Component.literal("Your soulmate is " + first.getScoreboardName() + "."));
    }

    @Override public boolean hasSoulmate(ServerPlayer player) { return pairs.containsKey(player.getUUID()); }
    @Override public UUID getSoulmateUUID(UUID player) { return pairs.get(player); }
    @Override public Map<UUID, UUID> orderedSoulmates() { return SoulmatePairs.uniquePairs(pairs); }
    @Override public void resetAllSoulmates() { pairs.clear(); }
    @Override public void rollSoulmates() { pairUp(); }
    /** The twist checkpoint already saves the pairs. */
    @Override public void saveSoulmates() {}

    @Override public void setSoulmate(ServerPlayer first, ServerPlayer second) {
        link(first, second);
        synchronize(first);
    }

    @Override public void forceSoulmates(ServerPlayer first, ServerPlayer second) {
        DoubleLife.soulmatesForce.put(first.getUUID(), second.getUUID());
    }

    @Override public void preventSoulmates(ServerPlayer first, ServerPlayer second) {
        DoubleLife.soulmatesPrevent.put(first.getUUID(), second.getUUID());
    }

    @Override public void resetSoulmate(ServerPlayer player) {
        var partner = pairs.remove(player.getUUID());
        if (partner != null) pairs.remove(partner);
    }

    private static boolean eligible(ServerPlayer player) {
        return player != null && player.isAlive() && !player.isSpectator() && !player.isCreative()
                && !((IPlayer) player).ls$isWatcher() && ((IPlayer) player).ls$isAlive();
    }

    private static boolean summonLinked(ServerPlayer player) {
        return SummonAbility.isSummoned(player.getUUID()) || SummonAbility.isAwaitingSummon(player);
    }

    private void synchronize(ServerPlayer player) {
        var members = new ArrayList<>(group(player));
        members.add(player);
        members.removeIf(member -> !eligible(member));
        if (members.size() < 2) return;

        float sharedHealth = members
                .stream()
                .map(ServerPlayer::getHealth)
                .min(Float::compare)
                .orElseThrow();
        for (var member : members) {
            if (member.getHealth() != sharedHealth) member.setHealth(sharedHealth);
        }
        if (!season.shareSoulmateLives()) return;

        if (members.stream().anyMatch(member -> ((IPlayer) member).ls$getLives() == null)) return;
        int sharedLives = members
                .stream()
                .mapToInt(member -> ((IPlayer) member).ls$getLives())
                .min()
                .orElseThrow();
        for (var member : members) {
            if (((IPlayer) member).ls$getLives() != sharedLives) ((IPlayer) member).ls$setLives(sharedLives);
        }
    }

    boolean deniesDamage(ServerPlayer player, DamageSource source) {
        return running() && !season.allowSoulmatePvp() && source.getEntity() instanceof ServerPlayer attacker
                && group(player).contains(attacker);
    }

    UUID partnerOf(UUID player) {
        return pairs.get(player);
    }

    /** The other online players bonded to this one: the soulmate and anyone either of them summoned. */
    private List<ServerPlayer> group(ServerPlayer player) {
        UUID root = SummonAbility.getUUIDOrSummonerUUID(player.getUUID());
        UUID partner = pairs.get(root);
        if (partner == null) return List.of();

        var members = new ArrayList<ServerPlayer>();
        for (UUID bonded : List.of(root, partner)) {
            members.add(PlayerUtils.getPlayer(bonded));
            members.add(SummonAbility.getSoulmate(bonded));
        }
        return members
                .stream()
                .filter(member -> member != null && member != player)
                .distinct()
                .toList();
    }

    void heal(ServerPlayer player, float amount) {
        if (!running() || amount <= 0) return;
        for (var member : group(player)) {
            if (eligible(member)) member.setHealth(Math.min(member.getMaxHealth(), member.getHealth() + amount));
        }
    }

    void damage(ServerPlayer player, DamageSource source, float amount) {
        if (!running() || amount <= 0 || source.is(DoubleLife.SOULMATE_DAMAGE)) return;
        if (group(player).isEmpty()) return;
        var activation = context;
        TaskScheduler.schedulePriorityTask(1, () -> {
            if (context == activation && running() && eligible(player)) synchronize(player);
        });
    }

    void death(ServerPlayer player, DamageSource source) {
        if (!running() || source.is(DoubleLife.SOULMATE_DAMAGE)) return;
        for (var member : group(player)) {
            if (eligible(member)) SoulmateBond.propagateDeath(player, member);
        }
    }

    @Override public String saveState() {
        return GSON.toJson(new State(nextCheck, Map.copyOf(pairs)));
    }

    @Override public void restoreState(String state) {
        var saved = GSON.fromJson(state, State.class);
        if (saved.nextCheck() < 0 || !SoulmatePairs.replace(Map.of(), saved.pairs()).links().equals(saved.pairs())) {
            throw new IllegalArgumentException("Invalid soulmate checkpoint");
        }
        nextCheck = saved.nextCheck();
        pairs.clear();
        pairs.putAll(saved.pairs());
    }

    private record State(long nextCheck, Map<UUID, UUID> pairs) {}
}
