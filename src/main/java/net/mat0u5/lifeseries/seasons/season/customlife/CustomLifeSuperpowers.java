package net.mat0u5.lifeseries.seasons.season.customlife;

import net.mat0u5.lifeseries.seasons.twist.TwistIds;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.AbilityManager;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.Superpower;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.SuperpowerCooldownService;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.Superpowers;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.SuperpowersWildcard;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower.Wildheart;
import net.mat0u5.lifeseries.seasons.twist.Twist;
import net.mat0u5.lifeseries.seasons.twist.TwistActivationContext;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.mat0u5.lifeseries.utils.world.WorldTickRate;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Hands every living player a superpower through the Wild Life roll, and keeps it for this activation. */
final class CustomLifeSuperpowers implements Twist {
    static final String ID = TwistIds.SUPERPOWERS;
    private static final Gson GSON = new Gson();
    private final CustomLife season;
    private final Map<UUID, Assignment> remembered = new HashMap<>();
    private TwistActivationContext context;
    private long nextCheck;

    CustomLifeSuperpowers(CustomLife season) {
        this.season = season;
    }

    @Override public String id() { return ID; }

    @Override public void activate(TwistActivationContext activation) {
        context = activation;
        season.superpowers = this;
        context.own(() -> {
            season.superpowers = null;
            SuperpowersWildcard.resetAllSuperpowers();
            WorldTickRate.endTemporarySpeed();
        });
        // Takes the earned powers away first, so their holders get a rolled one
        AbilityManager.checkDisabledAbilities();
        if (context.clock().running()) assignMissing();
    }

    @Override public void onSessionTick() {
        long now = context.clock().elapsedTicks();
        if (now < nextCheck) return;
        nextCheck = now + 20;
        assignMissing();
    }

    @Override public void pause() {
        SuperpowersWildcard.suspendSuperpowers();
    }

    private void assignMissing() {
        List<ServerPlayer> unrolled = new ArrayList<>();
        for (ServerPlayer player : PlayerUtils.getAllFunctioningPlayers()) {
            if (!((IPlayer) player).ls$isAlive() || ((IPlayer) player).ls$isWatcher()) continue;
            else if (SuperpowersWildcard.hasPower(player)) continue;

            Assignment assignment = remembered.get(player.getUUID());
            if (assignment == null) unrolled.add(player);
            else restore(player, assignment);
        }
        if (!unrolled.isEmpty()) SuperpowersWildcard.rollRandomSuperpowers(unrolled);
    }

    private static void restore(ServerPlayer player, Assignment assignment) {
        Superpower power = SuperpowersWildcard.assignSuperpower(player, assignment.power());
        if (power != null) power.cooldown = SuperpowerCooldownService.deadline(assignment.cooldown());
        if (power instanceof Wildheart wildheart) wildheart.restore(assignment.wildheart());
    }

    @Override public String saveState() {
        var assignments = new HashMap<>(remembered);
        SuperpowersWildcard.assignments().forEach((player, power) -> assignments.put(player,
                new Assignment(power.getSuperpower(), SuperpowerCooldownService.remaining(power.cooldown),
                        power instanceof Wildheart wildheart ? wildheart.snapshot() : null)));
        return GSON.toJson(assignments);
    }

    @Override public void restoreState(String state) {
        Map<UUID, Assignment> saved = GSON.fromJson(state, new TypeToken<Map<UUID, Assignment>>() {}.getType());
        remembered.clear();
        remembered.putAll(saved);
    }

    private record Assignment(Superpowers power, long cooldown, Wildheart.Snapshot wildheart) {}
}
