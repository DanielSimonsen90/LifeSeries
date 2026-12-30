package net.mat0u5.lifeseries.seasons.season.customlife;

import net.mat0u5.lifeseries.seasons.twist.TwistIds;
import net.mat0u5.lifeseries.network.packets.simple.SimplePackets;
import net.mat0u5.lifeseries.seasons.season.wildlife.WildLifeConfig;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.Hunger;
import net.mat0u5.lifeseries.seasons.twist.Twist;
import net.mat0u5.lifeseries.seasons.twist.TwistActivationContext;
import net.mat0u5.matlib.utils.other.RegistryUtils;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Adds the Wild Life food roll and an activation-owned Hunger effect. */
final class CustomLifeHunger implements Twist {
    static final String ID = TwistIds.HUNGER;
    private final CustomLife season;
    private final Set<Item> excluded = new HashSet<>();
    private final Map<UUID, MobEffectInstance> effects = new HashMap<>();
    private TwistActivationContext context;
    private int seed = ThreadLocalRandom.current().nextInt();
    private boolean running;

    CustomLifeHunger(CustomLife season) {
        this.season = season;
    }

    @Override public String id() { return ID; }

    @Override public void activate(TwistActivationContext activation) {
        context = activation;
        for (String id : WildLifeConfig.get().WILDCARD_HUNGER_NON_EDIBLE_ITEMS.get()) {
            excluded.addAll(RegistryUtils.resolveItems(id));
        }
        season.hunger = this;
        context.own(() -> {
            pause();
            season.hunger = null;
        });
        resume();
    }

    @Override public void resume() {
        running = true;
        SimplePackets.HUNGER_NON_EDIBLE.sendToAllClients(WildLifeConfig.get().WILDCARD_HUNGER_NON_EDIBLE_ITEMS.get());
        SimplePackets.ACTIVE_WILDCARDS.sendToAllClients(List.of(ID));
    }

    @Override public void pause() {
        running = false;
        PlayerUtils.getAllPlayers().forEach(this::release);
        SimplePackets.ACTIVE_WILDCARDS.sendToAllClients(List.of());
    }

    @Override public void onSessionTick() {
        if (context.clock().elapsedTicks() % 20 != 0) return;
        int amplifier = Hunger.HUNGER_EFFECT_LEVEL.get() - 1;
        if (amplifier < 0) return;
        for (var player : PlayerUtils.getAllFunctioningPlayers()) {
            if (player.hasEffect(MobEffects.HUNGER)) continue;
            var effect = new MobEffectInstance(MobEffects.HUNGER, 20, amplifier, false, false, false);
            if (player.addEffect(effect)) effects.put(player.getUUID(), effect);
        }
    }

    void release(ServerPlayer player) {
        var effect = effects.remove(player.getUUID());
        if (effect != null && effect == player.getEffect(MobEffects.HUNGER)
                && effect.getAmplifier() == Hunger.HUNGER_EFFECT_LEVEL.get() - 1 && effect.getDuration() <= 20) {
            player.removeEffect(MobEffects.HUNGER);
        }
    }

    boolean active() { return running; }

    void reroll() {
        seed++;
        Hunger.updateInventories();
    }

    boolean canChange(Item item) { return running && !excluded.contains(item) && !Hunger.bannedFoodItems.contains(item); }

    int foodVersion() {
        long interval = Math.max(20, 20L * WildLifeConfig.get().WILDCARD_HUNGER_RANDOMIZE_INTERVAL.get());
        return seed + (int) (context.clock().elapsedTicks() / interval);
    }

    @Override public String saveState() { return Integer.toString(seed); }

    @Override public void restoreState(String data) { seed = Integer.parseInt(data); }
}
