package net.mat0u5.lifeseries.seasons.season.customlife;

import com.google.gson.Gson;
import net.mat0u5.lifeseries.LifeSeries;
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
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** An independent Double Life health and life bond for the active Custom Life session. */
final class CustomLifeSoulmates implements Twist {
    static final String ID = "soulmate_bond";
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
        var available = new ArrayList<>(LifeSeries.livesManager.getAlivePlayers());
        available.removeIf(player -> !eligible(player) || pairs.containsKey(player.getUUID()));
        Collections.shuffle(available);
        for (int i = 1; i < available.size(); i += 2) {
            var first = available.get(i - 1);
            var second = available.get(i);
            SoulmatePairs.link(pairs, first.getUUID(), second.getUUID());
            first.sendSystemMessage(Component.literal("Your soulmate is " + second.getScoreboardName() + "."));
            second.sendSystemMessage(Component.literal("Your soulmate is " + first.getScoreboardName() + "."));
        }
        SoulmatePairs.uniquePairs(pairs).forEach((first, second) -> synchronize(PlayerUtils.getPlayer(first), PlayerUtils.getPlayer(second)));
    }

    private static boolean eligible(ServerPlayer player) {
        return player != null && player.isAlive() && !player.isSpectator() && !player.isCreative()
                && !((IPlayer) player).ls$isWatcher() && ((IPlayer) player).ls$isAlive();
    }

    private void synchronize(ServerPlayer first, ServerPlayer second) {
        if (!eligible(first) || !eligible(second)) return;
        float sharedHealth = Math.min(first.getHealth(), second.getHealth());
        if (first.getHealth() != sharedHealth) first.setHealth(sharedHealth);
        if (second.getHealth() != sharedHealth) second.setHealth(sharedHealth);
        if (!season.shareSoulmateLives()) return;
        var firstLives = ((IPlayer) first).ls$getLives();
        var secondLives = ((IPlayer) second).ls$getLives();
        if (firstLives == null || secondLives == null) return;
        int sharedLives = Math.min(firstLives, secondLives);
        if (firstLives != sharedLives) ((IPlayer) first).ls$setLives(sharedLives);
        if (secondLives != sharedLives) ((IPlayer) second).ls$setLives(sharedLives);
    }

    boolean deniesDamage(ServerPlayer player, DamageSource source) {
        return running() && !season.allowSoulmatePvp() && source.getEntity() instanceof ServerPlayer attacker
                && attacker.getUUID().equals(pairs.get(player.getUUID()));
    }

    private ServerPlayer partner(ServerPlayer player) {
        return Optional.ofNullable(pairs.get(player.getUUID())).map(PlayerUtils::getPlayer).orElse(null);
    }

    void heal(ServerPlayer player, float amount) {
        if (!running() || amount <= 0) return;
        var partner = partner(player);
        if (eligible(partner)) partner.setHealth(Math.min(partner.getMaxHealth(), partner.getHealth() + amount));
    }

    void damage(ServerPlayer player, DamageSource source, float amount) {
        if (!running() || amount <= 0 || source.is(DoubleLife.SOULMATE_DAMAGE)) return;
        var partner = partner(player);
        if (!eligible(partner)) return;
        var activation = context;
        TaskScheduler.schedulePriorityTask(1, () -> {
            if (context == activation && running() && eligible(player) && eligible(partner)) {
                synchronize(player, partner);
            }
        });
    }

    void death(ServerPlayer player, DamageSource source) {
        if (!running() || source.is(DoubleLife.SOULMATE_DAMAGE)) return;
        var partner = partner(player);
        if (eligible(partner)) SoulmateBond.propagateDeath(player, partner);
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
