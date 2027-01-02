package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower;

import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.garden.GardenEventService;
import net.mat0u5.lifeseries.seasons.season.wildlife.WildLifeConfig;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.*;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.mat0u5.lifeseries.utils.other.TaskScheduler;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.*;

public final class Wildheart extends Superpower {
    private enum Ability {
        FREEDOM("Mahonia's Freedom"),
        ESCAPE("Ninus' Escape"),
        GUARD("Ruddie & Bailey's Instinct"),
        HEAL("Veterinarian's Touch");

        final String label;
        Ability(String label) { this.label = label; }
        int cost() {
            WildLifeConfig config = WildLifeConfig.get();
            return Math.max(1, Math.min(100, switch (this) {
                case FREEDOM -> config.SUPERPOWER_WILDHEART_FREEDOM_COST.get();
                case ESCAPE -> config.SUPERPOWER_WILDHEART_ESCAPE_COST.get();
                case GUARD -> config.SUPERPOWER_WILDHEART_GUARD_COST.get();
                case HEAL -> config.SUPERPOWER_WILDHEART_HEAL_COST.get();
            }));
        }
    }

    // Only successful consumption of recognized animal-care items earns repeatable credit.
    // Discovery is credited separately, once per species, on interaction.
    private static final Set<Item> CARE_ITEMS = Set.of(
            Items.WHEAT, Items.WHEAT_SEEDS, Items.BEETROOT_SEEDS, Items.MELON_SEEDS,
            Items.PUMPKIN_SEEDS, Items.CARROT, Items.POTATO, Items.BEETROOT,
            Items.GOLDEN_CARROT, Items.GOLDEN_APPLE, Items.APPLE, Items.SUGAR, Items.HAY_BLOCK,
            Items.BONE, Items.COD, Items.SALMON, Items.TROPICAL_FISH,
            Items.BEEF, Items.COOKED_BEEF, Items.CHICKEN, Items.COOKED_CHICKEN,
            Items.PORKCHOP, Items.COOKED_PORKCHOP, Items.MUTTON, Items.COOKED_MUTTON,
            Items.RABBIT, Items.COOKED_RABBIT, Items.ROTTEN_FLESH,
            Items.SWEET_BERRIES, Items.GLOW_BERRIES, Items.BAMBOO, Items.SEAGRASS,
            Items.KELP, Items.SLIME_BALL, Items.SPIDER_EYE, Items.DANDELION,
            Items.POPPY, Items.BLUE_ORCHID, Items.ALLIUM, Items.AZURE_BLUET,
            Items.RED_TULIP, Items.ORANGE_TULIP, Items.WHITE_TULIP, Items.PINK_TULIP,
            Items.OXEYE_DAISY, Items.CORNFLOWER, Items.LILY_OF_THE_VALLEY,
            Items.CACTUS, Items.MELON_SLICE);

    private int energy;
    private Ability selected = Ability.FREEDOM;
    private final Set<String> discovered = new HashSet<>();
    private final Map<UUID, Long> lastCare = new HashMap<>();
    private final Set<UUID> pending = new HashSet<>();
    private final Deque<Gain> repeatGains = new ArrayDeque<>();
    private final List<OwnedEffect> ownedEffects = new ArrayList<>();
    private long nextFeedback, nextTravel, nextFinale, noticeUntil;
    private long generation;
    private String notice = "";
    private UUID horseId;
    private Object horseLevel;
    private Vec3 horsePosition;
    private double horseDistance;

    private record Gain(long when, int amount) {}
    private record OwnedEffect(MobEffectInstance instance, int amplifier, int maxDuration) {}
    public record RecentGain(long ageMillis, int amount) {}
    public record Snapshot(int energy, Set<String> discovered, String selected,
                           List<RecentGain> recentGains, Map<UUID, Long> careCooldowns) {}

    public Wildheart(ServerPlayer player) {
        super(player);
        energy = Math.max(0, Math.min(100, WildLifeConfig.get().SUPERPOWER_WILDHEART_INITIAL.get()));
    }

    @Override public Superpowers getSuperpower() { return Superpowers.WILDHEART; }
    @Override public int getCooldownMillis() {
        return 1000 * Math.max(0, Math.min(3600, WildLifeConfig.get().SUPERPOWER_WILDHEART_COOLDOWN.get()));
    }

    private boolean eligible(ServerPlayer player) {
        return player != null && player.isAlive() && !player.isSpectator() && !player.isCreative()
                && !PlayerUtils.isFakePlayer(player) && ((IPlayer) player).ls$isAlive()
                && !((IPlayer) player).ls$isWatcher()
                && (LifeSeries.currentSession == null || !LifeSeries.currentSession.statusPaused())
                && !(Mimicry.DISABLE_OTHER_POWER.get() && SuperpowerCooldownService.now() < stolenUntil);
    }

    private static boolean animal(Entity entity) {
        if (!(entity instanceof Mob mob) || !mob.isAlive()) return false;
        //? if <= 1.21.11 {
        //if (mob.getTags().contains("garden_summon") || mob.getTags().contains("garden_dungeon_summon")) return false;
        //?} else {
        if (mob.entityTags().contains("garden_summon") || mob.entityTags().contains("garden_dungeon_summon")) return false;
        //?}
        return mob.getType().getCategory() == MobCategory.CREATURE
                || mob.getType().getCategory() == MobCategory.WATER_CREATURE
                || mob.getType().getCategory() == MobCategory.WATER_AMBIENT
                || mob.getType().getCategory() == MobCategory.UNDERGROUND_WATER_CREATURE
                || mob.getType().getCategory() == MobCategory.AXOLOTLS
                || mob.getType().getCategory() == MobCategory.AMBIENT;
    }

    private void discover(Entity entity) {
        String species = entity.getType().toString();
        if (discovered.add(species)) {
            int amount = gain(WildLifeConfig.get().SUPERPOWER_WILDHEART_DISCOVERY.get());
            announce("New species! +" + amount + " Bond");
        }
    }

    /** Called before vanilla finishes the interaction; observe its consumption without cancelling it. */
    public void onAnimalInteraction(ServerPlayer player, InteractionHand hand, Entity entity) {
        if (player != getPlayer() || !eligible(player) || !animal(entity)) return;
        discover(entity);
        ItemStack stack = player.getItemInHand(hand);
        if (stack.isEmpty() || !CARE_ITEMS.contains(stack.getItem())) return;
        UUID id = entity.getUUID();
        long now = SuperpowerCooldownService.now();
        if (now < lastCare.getOrDefault(id, 0L) || !pending.add(id)) return;
        int originalCount = stack.getCount();
        long interactionGeneration = generation;
        TaskScheduler.scheduleTask(1, () -> {
            if (generation != interactionGeneration) return;
            pending.remove(id);
            if (!eligible(player) || getPlayer() != player
                    || SuperpowersWildcard.getSuperpowerInstance(player) != this
                    || !animal(entity) || stack.getCount() >= originalCount) return;
            lastCare.put(id, SuperpowerCooldownService.deadline(30000));
            int amount = repeatGain(WildLifeConfig.get().SUPERPOWER_WILDHEART_CARE.get());
            if (amount > 0) announce("Animal care +" + amount + " Bond");
        });
    }

    private int gain(int amount) {
        int added = Math.min(100 - energy, Math.max(0, amount));
        energy += added;
        return added;
    }

    private int repeatGain(int amount) {
        long now = SuperpowerCooldownService.now();
        while (!repeatGains.isEmpty() && now - repeatGains.peekFirst().when() >= 60000) repeatGains.removeFirst();
        int used = repeatGains.stream().mapToInt(Gain::amount).sum();
        int cap = Math.max(0, Math.min(100, WildLifeConfig.get().SUPERPOWER_WILDHEART_REPEAT_CAP.get()));
        int added = gain(Math.min(amount, Math.max(0, cap - used)));
        if (added > 0) repeatGains.addLast(new Gain(now, added));
        return added;
    }

    private void travel(ServerPlayer player) {
        Entity mount = player.getVehicle();
        if (mount == null || !animal(mount) || !(mount.getType() == EntityTypes.HORSE
                || mount.getType() == EntityTypes.DONKEY || mount.getType() == EntityTypes.MULE)) {
            resetTravel();
            return;
        }
        Vec3 position = mount.position();
        if (!mount.getUUID().equals(horseId) || horseLevel != mount.level() || horsePosition == null) {
            horseId = mount.getUUID();
            horseLevel = mount.level();
            horsePosition = position;
            horseDistance = 0;
            discover(mount);
            return;
        }
        double distance = new Vec3(position.x - horsePosition.x, 0, position.z - horsePosition.z).length();
        horsePosition = position;
        // Discard implausible movement, including teleportation; standing still gives nothing.
        if (distance > 24) { horseDistance = 0; return; }
        horseDistance += distance;
        if (horseDistance >= 40) {
            horseDistance -= 40;
            int amount = repeatGain(WildLifeConfig.get().SUPERPOWER_WILDHEART_TRAVEL.get());
            if (amount > 0) announce("Horseback adventure +" + amount + " Bond");
        }
    }

    private void resetTravel() {
        horseId = null;
        horseLevel = null;
        horsePosition = null;
        horseDistance = 0;
    }

    @Override public void tick() {
        ServerPlayer player = getPlayer();
        long now = SuperpowerCooldownService.now();
        if (!eligible(player)) {
            if (active) deactivate();
            return;
        }
        active = true;
        ownedEffects.removeIf(owned -> player.getEffect(owned.instance().getEffect()) != owned.instance());
        if (now >= nextTravel) {
            nextTravel = now + 1000;
            travel(player);
            lastCare.entrySet().removeIf(entry -> entry.getValue() <= now);
        }
        if (GardenEventService.finale()) {
            if (nextFinale == 0) nextFinale = now + 5000;
            if (now >= nextFinale) {
                gain(WildLifeConfig.get().SUPERPOWER_WILDHEART_FINALE_GAIN.get());
                nextFinale = now + 5000;
            }
        } else nextFinale = 0;
        if (now >= nextFeedback) {
            nextFeedback = now + 500;
            display(player, now);
        }
    }

    @Override public KeyPressResult onKeyPressed() {
        ServerPlayer player = getPlayer();
        long now = SuperpowerCooldownService.now();
        if (Mimicry.DISABLE_OTHER_POWER.get() && now < stolenUntil) return KeyPressResult.STOLEN;
        if (!eligible(player)) return KeyPressResult.DEAD;
        if (player.isShiftKeyDown()) {
            Ability[] options = Ability.values();
            selected = options[(selected.ordinal() + 1) % options.length];
            noticeUntil = 0;
            display(player, now);
            return KeyPressResult.ACTIVATED;
        }
        if (now < cooldown) {
            announce("Abilities recovering");
            sendCooldownPacket();
            return KeyPressResult.COOLDOWN;
        }
        int cost = selected.cost();
        if (energy < cost) {
            announce("Not enough Bond Energy");
            return KeyPressResult.COOLDOWN;
        }
        if (!cast(player)) return KeyPressResult.COOLDOWN;
        energy -= cost;
        active = true;
        cooldown(getCooldownMillis());
        sendCooldownPacket();
        triggerActivated();
        announce(selected.label + " -" + cost + " Bond");
        return KeyPressResult.ACTIVATED;
    }

    private boolean cast(ServerPlayer player) {
        WildLifeConfig config = WildLifeConfig.get();
        switch (selected) {
            case FREEDOM -> {
                boolean speed = addOwned(player, new MobEffectInstance(MobEffects.SPEED, effectTicks(config.SUPERPOWER_WILDHEART_FREEDOM_DURATION.get()), 1, false, false, true));
                boolean jump = addOwned(player, new MobEffectInstance(MobEffects.JUMP_BOOST, effectTicks(config.SUPERPOWER_WILDHEART_FREEDOM_DURATION.get()), 1, false, false, true));
                if (!speed && !jump) { announce("Mobility effects already active"); return false; }
                return true;
            }
            case ESCAPE -> {
                if (player.isPassenger() || !player.onGround()) { announce("Leap requires solid ground"); return false; }
                Vec3 look = player.getLookAngle();
                Vec3 direction = new Vec3(look.x, 0, look.z).normalize();
                if (direction.lengthSqr() < 0.01) { announce("Look toward your escape"); return false; }
                player.setDeltaMovement(direction.scale(1.05).add(0, 0.65, 0));
                player.connection.send(new ClientboundSetEntityMotionPacket(player));
                addOwned(player, new MobEffectInstance(MobEffects.SLOW_FALLING, effectTicks(config.SUPERPOWER_WILDHEART_ESCAPE_DURATION.get()), 0, false, false, true));
                return true;
            }
            case GUARD -> {
                boolean resistance = addOwned(player, new MobEffectInstance(MobEffects.RESISTANCE, effectTicks(config.SUPERPOWER_WILDHEART_GUARD_DURATION.get()), 0, false, false, true));
                boolean nightVision = addOwned(player, new MobEffectInstance(MobEffects.NIGHT_VISION, effectTicks(config.SUPERPOWER_WILDHEART_NIGHT_VISION_DURATION.get()), 0, false, false, true));
                if (!resistance && !nightVision) {
                    announce("Protective effects already active"); return false;
                }
                return true;
            }
            case HEAL -> {
                int radius = Math.max(1, Math.min(16, config.SUPERPOWER_WILDHEART_HEAL_RADIUS.get()));
                float amount = Math.max(1, Math.min(20, config.SUPERPOWER_WILDHEART_HEAL_AMOUNT.get()));
                double selfRatio = Math.max(0.0, Math.min(1.0, config.SUPERPOWER_WILDHEART_HEAL_SELF_RATIO.get()));
                List<Mob> injuredAnimals = ((IPlayer) player).ls$getServerLevel().getEntitiesOfClass(Mob.class,
                        player.getBoundingBox().inflate(radius), mob -> animal(mob)
                                && mob.distanceTo(player) <= radius && mob.getHealth() < mob.getMaxHealth());
                if (injuredAnimals.isEmpty()) {
                    announce("No injured animals nearby"); return false;
                }
                // Helping an animal is the prerequisite for the holder's recovery. Use the
                // largest actual heal rather than the sum to avoid scaling with farm size.
                float largestHeal = 0;
                for (Mob mob : injuredAnimals) {
                    float before = mob.getHealth();
                    mob.heal(amount);
                    largestHeal = Math.max(largestHeal, Math.min(amount, mob.getHealth() - before));
                }
                if (largestHeal <= 0) { announce("No animals recovered health"); return false; }
                float selfAmount = (float) (largestHeal * selfRatio);
                if (selfAmount > 0 && player.getHealth() < player.getMaxHealth()) player.heal(selfAmount);
                return true;
            }
        }
        return false;
    }

    private static int effectTicks(int seconds) { return 20 * Math.max(1, Math.min(60, seconds)); }

    private boolean addOwned(ServerPlayer player, MobEffectInstance effect) {
        // Avoid overwriting effects provided by potions, teammates or another twist.
        if (player.hasEffect(effect.getEffect())) return false;
        player.addEffect(effect);
        MobEffectInstance installed = player.getEffect(effect.getEffect());
        if (installed == null) return false;
        ownedEffects.add(new OwnedEffect(installed, effect.getAmplifier(), effect.getDuration()));
        return true;
    }

    private void announce(String message) {
        notice = message;
        noticeUntil = SuperpowerCooldownService.deadline(2500);
        ServerPlayer player = getPlayer();
        if (player != null) display(player, SuperpowerCooldownService.now());
    }

    private void display(ServerPlayer player, long now) {
        int filled = energy / 10;
        String suffix = now < noticeUntil ? notice : selected.label + " (" + selected.cost() + ")";
        PlayerUtils.displayMessageToPlayer(player, Component.literal("Wildheart §a" + "■".repeat(filled)
                + "§8" + "■".repeat(10 - filled) + "§r " + energy + "% | " + suffix), 15);
    }

    public Snapshot snapshot() {
        long now = SuperpowerCooldownService.now();
        List<RecentGain> recent = repeatGains.stream()
                .filter(g -> now - g.when() < 60000)
                .map(g -> new RecentGain(Math.max(0, now - g.when()), g.amount())).toList();
        Map<UUID, Long> care = new HashMap<>();
        lastCare.forEach((id, deadline) -> {
            if (deadline > now) care.put(id, deadline - now);
        });
        return new Snapshot(energy, Set.copyOf(discovered), selected.name(), recent, care);
    }

    public void restore(Snapshot state) {
        if (state == null) return;
        energy = Math.max(0, Math.min(100, state.energy()));
        discovered.clear();
        if (state.discovered() != null) discovered.addAll(state.discovered());
        long now = SuperpowerCooldownService.now();
        repeatGains.clear();
        if (state.recentGains() != null) {
            state.recentGains().stream()
                    .filter(g -> g.ageMillis() >= 0 && g.ageMillis() < 60000 && g.amount() > 0)
                    .sorted(Comparator.comparingLong(RecentGain::ageMillis).reversed())
                    .forEach(g -> repeatGains.addLast(new Gain(now - g.ageMillis(), Math.min(100, g.amount()))));
        }
        lastCare.clear();
        if (state.careCooldowns() != null) state.careCooldowns().forEach((id, remaining) -> {
            if (id != null && remaining != null && remaining > 0) lastCare.put(id, now + Math.min(30000, remaining));
        });
        if (state.selected() != null) {
            try { selected = Ability.valueOf(state.selected()); } catch (IllegalArgumentException ignored) {}
        }
    }

    @Override public void deactivate() {
        generation++;
        pending.clear();
        ServerPlayer player = getPlayer();
        if (player != null) {
            for (OwnedEffect owned : ownedEffects) {
                MobEffectInstance current = player.getEffect(owned.instance().getEffect());
                if (current == owned.instance() && current.getAmplifier() == owned.amplifier()
                        && current.getDuration() <= owned.maxDuration()) player.removeEffect(current.getEffect());
            }
            if (active) PlayerUtils.displayMessageToPlayer(player, Component.literal(""), 0);
        }
        ownedEffects.clear();
        resetTravel();
        nextTravel = nextFinale = nextFeedback = noticeUntil = 0;
        super.deactivate();
    }
}
