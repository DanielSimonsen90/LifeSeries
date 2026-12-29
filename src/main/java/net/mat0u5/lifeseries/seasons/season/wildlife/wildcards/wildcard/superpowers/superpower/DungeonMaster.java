package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower;

import net.mat0u5.lifeseries.network.packets.simple.SimplePackets;
import net.mat0u5.lifeseries.seasons.season.wildlife.WildLifeConfig;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.*;
import net.mat0u5.lifeseries.seasons.twist.TwistResourceScope;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.mat0u5.matlib.utils.world.LevelUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import java.nio.file.*;
import java.io.*;
import java.util.*;

import static net.mat0u5.matlib.MatLib.server;

public class DungeonMaster extends Superpower {
    public enum Summon {
        BLAZE("Blaze", "Ranged fire attack", EntityTypes.BLAZE),
        CREEPER("Creeper", "Explosive retaliation", EntityTypes.CREEPER),
        ENDERMAN("Enderman", "Teleport or swap with player", EntityTypes.ENDERMAN),
        CHICKEN("Chicken", "Feather Falling", EntityTypes.CHICKEN),
        SKELETON("Skeleton", "Ranged attack", EntityTypes.SKELETON),
        SLIME("Slime", "Launch upward", EntityTypes.SLIME),
        SPIDER("Spider", "Ride and climb walls", EntityTypes.SPIDER),
        SQUID("Squid", "Fast swimming", EntityTypes.SQUID),
        WITCH("Witch", "Healing and enemy slowness", EntityTypes.WITCH),
        ZOMBIE("Zombie", "Melee bodyguard", EntityTypes.ZOMBIE);

        public final String label, description;
        final EntityType<?> type;
        Summon(String label, String description, EntityType<?> type) {
            this.label = label; this.description = description; this.type = type;
        }
    }

    private static final String TAG = "garden_dungeon_summon";
    private static final Map<UUID, DungeonMaster> LIVE = new HashMap<>();
    private final Set<Summon> unlocked = EnumSet.noneOf(Summon.class);
    private final Map<Summon, Long> readyAt = new EnumMap<>(Summon.class);
    private final UUID ownerId;
    private Mob companion;
    private TwistResourceScope companionResources;
    private Summon selected;
    private long expiresAt, nextAttack, nextAbility, nextFeedback;
    private LivingEntity target;
    private boolean retaliate;
    private int fuseTicks;
    private double spiderVerticalSpeed;
    private double companionVerticalSpeed;
    private int blockedFollowTicks;
    private long flightUntil;
    private boolean grantedFlight;
    private ServerPlayer flightPlayer;
    private long slimeLandingUntil;
    private static final int SQUID_GRACE_TICKS = 40;
    private MobEffectInstance ownedSquidGrace;
    private ServerPlayer squidGracePlayer;
    private boolean slimeAirborne;
    private long slimeGroundedAt;
    private ServerLevel slimeLevel;
    private Vec3 phaseOrigin;
    private Vec3 phaseSafe;
    private ServerLevel phaseLevel;
    private boolean previousNoPhysics;
    private boolean previousFlying;
    private long nextPhaseSync;
    private net.minecraft.world.scores.PlayerTeam summonTeam;
    private String summonTeamEntry;
    private String abilityNotice = "";
    private long noticeUntil;
    private long nextIdleLookAt;
    private float idleLookYaw, idleLookPitch;

    public DungeonMaster(ServerPlayer player) {
        super(player);
        ownerId = player.getUUID();
        loadUnlocks();
        boolean changed=false;
        for(Summon summon:Summon.values()) if(player.getStats().getValue(net.minecraft.stats.Stats.ENTITY_KILLED.get(summon.type))>0) changed|=unlocked.add(summon);
        if(changed) saveUnlocks();
    }

    private Path unlockFile() {
        return server.getWorldPath(LevelResource.ROOT).resolve("lifeseries")
                .resolve("dungeon-master").resolve(ownerId + ".txt");
    }

    private void loadUnlocks() {
        try {
            Path file = unlockFile();
            if (!Files.exists(file)) return;
            for (String line : Files.readAllLines(file)) {
                try { unlocked.add(Summon.valueOf(line)); } catch (IllegalArgumentException ignored) {}
            }
        } catch (IOException e) {
            net.mat0u5.lifeseries.LifeSeries.LOGGER.warn("Could not read Dungeon Master unlocks for " + ownerId, e);
        }
    }

    private void saveUnlocks() {
        try {
            Path file = unlockFile();
            Files.createDirectories(file.getParent());
            Path temp = Files.createTempFile(file.getParent(), ownerId.toString(), ".tmp");
            try {
                Files.write(temp, unlocked.stream().map(Enum::name).sorted().toList());
                try { Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
                catch (AtomicMoveNotSupportedException e) { Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING); }
            } finally { Files.deleteIfExists(temp); }
        } catch (IOException e) {
            net.mat0u5.lifeseries.LifeSeries.LOGGER.warn("Could not save Dungeon Master unlocks for " + ownerId, e);
        }
    }

    public static boolean tagged(Entity entity) {
        //? if <= 1.21.11 {
        //return entity.getTags().contains("garden_summon");
        //?} else {
        return entity.entityTags().contains("garden_summon");
        //?}
    }

    public static boolean dungeonTagged(Entity entity) {
        //? if <= 1.21.11 {
        //return entity.getTags().contains(TAG);
        //?} else {
        return entity.entityTags().contains(TAG);
        //?}
    }

    public void onKill(LivingEntity victim) {
        if (!eligible(getPlayer()) || tagged(victim)) return;
        for (Summon summon : Summon.values()) {
            if (victim.getType() == summon.type && unlocked.add(summon)) {
                saveUnlocks();
                message("Unlocked: " + summon.label);
                break;
            }
        }
    }

    @Override public Superpowers getSuperpower() { return Superpowers.DUNGEON_MASTER; }
    @Override public int getCooldownMillis() {
        return millis(WildLifeConfig.get().SUPERPOWER_COOLDOWN_DUNGEON_MASTER.get());
    }
    private static int millis(int seconds) { return (int)Math.min(Integer.MAX_VALUE, Math.max(1L, seconds)*1000L); }
    private boolean eligible(ServerPlayer player) {
        return player != null && player.isAlive() && !player.isSpectator()
                && ((IPlayer)player).ls$isAlive() && !((IPlayer)player).ls$isWatcher()
                && !(Mimicry.DISABLE_OTHER_POWER.get() && SuperpowerCooldownService.now() < stolenUntil);
    }
    private void message(String text) {
        ServerPlayer player = getPlayer();
        if (player != null) PlayerUtils.displayMessageToPlayer(player, Component.literal(text), 40);
    }

    @Override public KeyPressResult onKeyPressed() {
        ServerPlayer player = getPlayer();
        if (Mimicry.DISABLE_OTHER_POWER.get() && SuperpowerCooldownService.now() < stolenUntil) return KeyPressResult.STOLEN;
        if (!eligible(player)) return KeyPressResult.DEAD;
        tick();
        if (companion != null) {
            if (player.isShiftKeyDown()) { deactivate(); return KeyPressResult.DEACTIVATED; }
            useAbility(player);
            return KeyPressResult.ACTIVATED;
        }
        activate();
        return KeyPressResult.ACTIVATED;
    }

    @Override public void activate() {
        ServerPlayer player = getPlayer();
        if (!eligible(player) || companion != null) return;
        List<String> rows = new ArrayList<>();
        long now = SuperpowerCooldownService.now();
        for (Summon summon : Summon.values()) {
            long seconds = Math.max(0, (readyAt.getOrDefault(summon, 0L) - now + 999)/1000);
            rows.add(summon.name()+"|"+summon.label+"|"+summon.description+"|"+(unlocked.contains(summon)?seconds:-1));
        }
        net.mat0u5.lifeseries.LifeSeries.LOGGER.info("[Dungeon Master] Sending menu with {} rows to {}", rows.size(), player.getScoreboardName());
        net.mat0u5.matlib.network.NetworkHandlerServer.sendPacket(player,
                new net.mat0u5.lifeseries.network.packets.DungeonMenuPayload(List.copyOf(rows)));
    }

    public List<String> commandSuggestions() {
        return unlocked.stream().map(s->s.name().toLowerCase(Locale.ROOT)).sorted().toList();
    }
    public int commandList() {
        ServerPlayer player=getPlayer();
        if(!eligible(player)) return 0;
        long now=SuperpowerCooldownService.now();
        player.sendSystemMessage(Component.literal("Dungeon Master summons:"));
        for(Summon s:Summon.values()) player.sendSystemMessage(Component.literal(s.label+": "+(!unlocked.contains(s)?"Locked":readyAt.getOrDefault(s,0L)>now?((readyAt.get(s)-now+999)/1000)+"s cooldown":"Ready")));
        return 1;
    }
    public int commandSummon(String id) {
        if(!eligible(getPlayer())) return 0;
        if(companion!=null) { message("Dismiss your current summon first."); return 0; }
        Summon choice;
        try { choice=Summon.valueOf(id.toUpperCase(Locale.ROOT)); } catch(IllegalArgumentException ex) { message("Unknown summon."); return 0; }
        if(!unlocked.contains(choice)) { message("Summon not unlocked."); return 0; }
        if(SuperpowerCooldownService.now()<readyAt.getOrDefault(choice,0L)) { message("Summon is on cooldown."); return 0; }
        summon(choice.name()); return companion!=null?1:0;
    }
    public int commandDismiss() {
        if(!eligible(getPlayer()) || companion==null) return 0;
        dismiss(); return 1;
    }
    public void summon(String id) {
        ServerPlayer player = getPlayer();
        if (!eligible(player) || companion != null || id.length() > 32) return;
        Summon choice;
        try { choice = Summon.valueOf(id); } catch (IllegalArgumentException e) { return; }
        long now = SuperpowerCooldownService.now();
        if (!unlocked.contains(choice) || now < readyAt.getOrDefault(choice, 0L)) return;
        ServerLevel level = ((IPlayer)player).ls$getServerLevel();
        BlockPos feet = player.blockPosition();
        BlockPos spawn = null;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos pos = feet.relative(direction, 2);
            if (choice == Summon.SQUID ? safeWater(level, pos) : safe(level, pos)) { spawn = pos; break; }
        }
        if (spawn == null) { message(choice == Summon.SQUID ? "Find open water for your squid." : "No safe space for a summon."); return; }
        Entity entity = LevelUtils.spawnEntity(choice.type, level, spawn);
        if (!(entity instanceof Mob mob)) {
            if (entity != null) entity.discard();
            return;
        }
        if (!level.noCollision(mob, mob.getBoundingBox()) || !level.getWorldBorder().isWithinBounds(mob.getBoundingBox())) {
            mob.discard(); message("Not enough space for " + choice.label); return;
        }
        mob.addTag("garden_summon");
        mob.addTag(TAG);
        mob.setNoAi(true); // Native hostile targeting remains disabled; movement is applied explicitly.
        mob.setPersistenceRequired();
        mob.setCustomName(Component.literal(player.getScoreboardName() + "'s " + choice.label));
        mob.setCustomNameVisible(true);
        companion = mob;
        selected = choice;
        companionResources = new TwistResourceScope();
        companionResources.ownEntity(mob::discard);
        companionResources.own(this::clearSummonColor);
        companionResources.own(() -> LIVE.remove(mob.getUUID(), this));
        companionResources.own(() -> {
            ServerPlayer rider = getPlayer();
            if (rider != null && rider.getVehicle() == mob) rider.stopRiding();
        });
        companionResources.ownEffect(this::clearSquidGrace);
        companionResources.own(() -> endFlight(true));
        expiresAt = now + millis(WildLifeConfig.get().SUPERPOWER_DUNGEON_MASTER_DURATION.get());
        nextAttack = nextAbility = nextFeedback = 0;
        abilityNotice = "";
        noticeUntil = 0;
        target = null;
        retaliate = false;
        fuseTicks = 0;
        spiderVerticalSpeed = 0;
        companionVerticalSpeed = 0;
        blockedFollowTicks = 0;
        nextIdleLookAt = 0;
        idleLookYaw = mob.getYRot();
        idleLookPitch = 0;
        mob.setYBodyRot(idleLookYaw);
        mob.setYHeadRot(idleLookYaw);
        LIVE.put(mob.getUUID(), this);
        updateSummonColor(player);
        active = true;
        triggerActivated();
        if (choice == Summon.SQUID) refreshSquidGrace(player);
        message("Summoned: " + choice.label);
    }

    private static boolean safeWater(ServerLevel level, BlockPos pos) {
        return level.hasChunkAt(pos) && level.getWorldBorder().isWithinBounds(pos)
                && level.getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER)
                && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    private static boolean safe(ServerLevel level, BlockPos pos) {
        return level.hasChunkAt(pos) && level.getWorldBorder().isWithinBounds(pos)
                && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                && level.getFluidState(pos).isEmpty() && level.getFluidState(pos.above()).isEmpty();
    }

    public void onOwnerDamaged(DamageSource source) {
        if (companion == null) return;
        if (source.getEntity() instanceof LivingEntity living && validTarget(living)) target = living;
        if (selected == Summon.CREEPER && !retaliate && source.getEntity() instanceof LivingEntity living && living != getPlayer()) {
            retaliate = true; fuseTicks = 30;
            if (companion.level() instanceof ServerLevel level) {
                level.playSound(null, companion.getX(), companion.getY(), companion.getZ(), net.minecraft.sounds.SoundEvents.CREEPER_PRIMED, net.minecraft.sounds.SoundSource.HOSTILE, 1.0f, 0.5f);
            }
        }
    }
    public void onOwnerAttack(Entity entity) {
        if (companion != null && entity instanceof LivingEntity living && validTarget(living)) target = living;
    }

    private boolean validTarget(LivingEntity entity) {
        // First playtest: companion damage is PvE only. Never target players, pets, or other summons.
        return entity instanceof Mob && entity.isAlive() && !tagged(entity)
                && entity.getType().getCategory() == MobCategory.MONSTER && entity != companion;
    }

    public static boolean ownerDamage(LivingEntity entity, DamageSource source) {
        DungeonMaster master = LIVE.get(entity.getUUID());
        return master != null && source.getEntity() != null
                && source.getEntity().getUUID().equals(master.ownerId);
    }

    public static boolean tickSummon(LivingEntity entity) {
        if (!(entity.level() instanceof ServerLevel) || !dungeonTagged(entity)) return false;
        DungeonMaster master = LIVE.get(entity.getUUID());
        if (master == null || master.companion != entity || SuperpowerCooldownService.now() >= master.expiresAt) {
            entity.discard();
            return true;
        }
        return false;
    }

    public static boolean isSummon(Entity entity) { return dungeonTagged(entity); }

    private void useAbility(ServerPlayer player) {
        long now = SuperpowerCooldownService.now();
        if (now < nextAbility) { nextFeedback = 0; return; }
        ServerLevel level = ((IPlayer)player).ls$getServerLevel();
        switch (selected) {
            case SPIDER -> {
                if (player.getVehicle() == companion) { player.stopRiding(); spiderVerticalSpeed = 0; return; }
                if (player.distanceTo(companion) > 4) { notice("Move closer to spider"); return; }
                //? if <= 1.21.6 {
                //if (!player.startRiding(companion, true)) { notice("Mount failed"); return; }
                //?} else {
                if (!player.startRiding(companion, true, true)) { notice("Mount failed"); return; }
                //?}
            }
            case ENDERMAN -> {
                if (!Teleportation.tryTeleport(player)) {
                    notice("No teleport destination");
                    return;
                }
            }
            case SLIME -> {
                player.resetFallDistance();
                slimeLandingUntil = now + 15000;
                slimeAirborne = false;
                slimeGroundedAt = 0;
                slimeLevel = level;
                player.setDeltaMovement(player.getDeltaMovement().x, 0.9, player.getDeltaMovement().z);
                player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));
            }
            case WITCH -> player.heal(4);
            case CHICKEN, SQUID -> { notice("Passive ability active"); return; }
            default -> { notice("Automatic companion; sneak + key to dismiss"); return; }
        }
        nextAbility = selected == Summon.SPIDER ? now : now + 10000;
        nextFeedback = 0;
    }

    @Override public void tick() {
        ServerPlayer player = getPlayer();
        long now = SuperpowerCooldownService.now();
        boolean summonReady = readyAt.entrySet().removeIf(entry -> entry.getValue() <= now);
        if (summonReady) playReadySound(false);
        if (flightUntil > 0) {
            if (now >= flightUntil || player != flightPlayer || !eligible(player)
                    || player.level() != phaseLevel || player.isPassenger()) endFlight(true);
            else {
                // Flying must remain enabled for the entire phase, not just activation.
                maintainPhaseFlight(player);
                player.resetFallDistance();
                if (!phaseWithinBounds(player, phaseLevel, player.position())) {
                    PlayerUtils.teleport(player, phaseSafe);
                    endFlight(true);
                } else {
                    if (phaseClear(player, phaseLevel, player.position())) phaseSafe = player.position();
                    if (now >= nextPhaseSync) {
                        nextPhaseSync = now + 500;
                        player.onUpdateAbilities();
                        SimplePackets.DUNGEON_PHASE.sendToClient(true, player);
                    }
                }
            }
        }
        if (slimeLandingUntil > 0) {
            if (player == null || !player.isAlive() || player.level() != slimeLevel
                    || now >= slimeLandingUntil || player.isInWater()) slimeLandingUntil = 0;
            else if (!player.onGround()) { slimeAirborne = true; slimeGroundedAt = 0; }
            else if (slimeAirborne) {
                // A movement packet may set onGround before its fall damage is dispatched.
                if (slimeGroundedAt == 0) slimeGroundedAt = now;
                else if (now - slimeGroundedAt > 1000) slimeLandingUntil = 0;
            }
        }
        if (companion == null) return;
        if (!eligible(player) || !companion.isAlive() || companion.isRemoved()
                || companion.level() != player.level() || now >= expiresAt) { deactivate(); return; }
        if (nextAbility > 0 && now >= nextAbility && selected != Summon.SPIDER) {
            nextAbility = 0;
            playReadySound(true);
        }
        ServerLevel level = ((IPlayer)player).ls$getServerLevel();
        // Clear invalid combat targets before choosing movement for this tick.
        if (target != null && (!validTarget(target) || target.level() != level || target.distanceTo(player) > 20)) target = null;
        if (selected == Summon.CHICKEN || selected == Summon.SQUID || (selected == Summon.CREEPER && !retaliate)) target = null;
        Vec3 beforeMovement = companion.position();
        boolean mounted = player.getVehicle() == companion && selected == Summon.SPIDER;
        if (mounted) {
            // Server receives movement input independently of vanilla mob AI.
            // Apply explicit collision-aware movement instead of only setting velocity.
            Vec3 look = player.getLookAngle();
            Vec3 forward = new Vec3(look.x, 0, look.z).normalize();
            Vec3 right = new Vec3(-forward.z, 0, forward.x);
            //? if >= 1.21.2 {
            var input = player.getLastClientInput();
            double f = (input.forward() ? 1 : 0) - (input.backward() ? 1 : 0);
            double strafe = (input.right() ? 1 : 0) - (input.left() ? 1 : 0);
            //?} else {
            /*double f = player.zza;
            double strafe = -player.xxa;
            *///?}
            Vec3 horizontal = forward.scale(f).add(right.scale(strafe));
            boolean climbing = false;
            if (horizontal.lengthSqr() > 0) {
                horizontal = horizontal.normalize().scale(0.23);
                companion.move(MoverType.SELF, horizontal);
                climbing = companion.horizontalCollision;
            }
            // NoAI bypasses the normal travel/gravity step. Apply vertical
            // movement every mounted tick, even when the rider releases WASD.
            if (climbing) {
                spiderVerticalSpeed = 0;
                companion.move(MoverType.SELF, new Vec3(0, 0.23, 0));
                companion.resetFallDistance();
            } else {
                spiderVerticalSpeed = Math.max(-3.92, (spiderVerticalSpeed - 0.08) * 0.98);
                companion.move(MoverType.SELF, new Vec3(0, spiderVerticalSpeed, 0));
                if (companion.onGround() || companion.verticalCollision) spiderVerticalSpeed = 0;
            }
            companion.setDeltaMovement(Vec3.ZERO);
            companion.setYRot(player.getYRot());
        } else if (target == null) {
            followOwner(player, level);
        }
        if (companion.distanceTo(player) > 24 && flightUntil == 0) { deactivate(); return; }
        if (selected == Summon.SQUID) refreshSquidGrace(player);
        if (!mounted && target != null && selected != Summon.BLAZE) applyCompanionGravity();
        if (selected == Summon.CREEPER && retaliate) {
            if (target != null && target.level() == level && target.isAlive()) {
                Vec3 direction = target.position().subtract(companion.position());
                Vec3 horizontal = new Vec3(direction.x, 0, direction.z).normalize().scale(0.25);
                moveCompanion(horizontal);
            }
            if (--fuseTicks <= 0) {
                //? if <= 1.20.3 {
                /*level.playSound(null, companion.getX(), companion.getY(), companion.getZ(), net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE, net.minecraft.sounds.SoundSource.HOSTILE, 2.0f, 1.0f);
                *///?} else {
                level.playSound(null, companion.getX(), companion.getY(), companion.getZ(), net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value(), net.minecraft.sounds.SoundSource.HOSTILE, 2.0f, 1.0f);
                //?}
                level.sendParticles(ParticleTypes.EXPLOSION, companion.getX(), companion.getY()+0.5, companion.getZ(), 12, 0.8, 0.5, 0.8, 0.1);
                for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, companion.getBoundingBox().inflate(4), this::validTarget)) {
                    hit(level, victim, 20);
                }
                deactivate(); return;
            }
        } else if (target != null && selected != Summon.CREEPER && player.getVehicle() != companion) {
            boolean ranged = selected == Summon.SKELETON || selected == Summon.BLAZE || selected == Summon.WITCH;
            double range = ranged ? 10 : 2.5;
            if (companion.distanceTo(target) > range || !companion.hasLineOfSight(target)) {
                Vec3 dir = target.position().subtract(companion.position());
                Vec3 horizontal = new Vec3(dir.x, 0, dir.z).normalize().scale(0.21);
                moveCompanion(horizontal);
            } else if (now >= nextAttack) {
                nextAttack = now + 1500;
                hit(level, target, selected == Summon.ZOMBIE ? 4 : 3);
                //? if <= 1.20.4 {
                //if (selected == Summon.BLAZE) target.setSecondsOnFire(2);
                //?} else {
                if (selected == Summon.BLAZE) target.igniteForSeconds(2);
                //?}
                if (selected == Summon.WITCH) target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0));
                level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY()+0.8, target.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
            }
        }
        updateCompanionLook(player, companion.position().subtract(beforeMovement), mounted, now);
        if (now >= nextFeedback) {
            nextFeedback = now + 500;
            updateSummonColor(player);
            String ability = switch (selected) {
                case SPIDER -> player.getVehicle() == companion ? "Mounted" : "Mount ready";
                case BLAZE, CREEPER, SKELETON, ZOMBIE -> retaliate ? "Fuse" : "Automatic";
                case CHICKEN -> "Feather Falling";
                case SQUID -> "Dolphin's Grace";
                default -> now < nextAbility ? "Ability: " + ((nextAbility-now+999)/1000) + "s" : "Ability ready";
            };
            if (flightUntil > now) ability += " | Phase: " + ((flightUntil-now+999)/1000) + "s";
            if (now < noticeUntil) ability += " | " + abilityNotice;
            PlayerUtils.displayMessageToPlayer(player, Component.literal("Dungeon Master: " + selected.label + " | " + ((expiresAt-now+999)/1000) + "s | " + ability), 15);
            level.sendParticles(ParticleTypes.ENCHANT, companion.getX(), companion.getY()+0.6, companion.getZ(), 6, 0.4, 0.4, 0.4, 0.01);
        }
    }

    // Native AI is intentionally disabled. Animate the look direction without
    // enabling vanilla navigation, target acquisition, or hostile behavior.
    private void updateCompanionLook(ServerPlayer player, Vec3 movement, boolean mounted, long now) {
        if (mounted) {
            // Keep the spider aligned with its rider, as before.
            float yaw = player.getYRot();
            companion.setYRot(yaw);
            companion.setYBodyRot(yaw);
            companion.setYHeadRot(yaw);
            companion.setXRot(approachAngle(companion.getXRot(), 0, 6));
            nextIdleLookAt = 0;
            return;
        }

        float bodyYaw = companion.getYRot();
        float desiredBody = bodyYaw;
        float desiredHead;
        float desiredPitch;
        boolean moving = movement.x * movement.x + movement.z * movement.z > 0.0009;
        if (target != null && target.isAlive()) {
            Vec3 look = new Vec3(target.getX() - companion.getX(),
                    target.getEyeY() - companion.getEyeY(), target.getZ() - companion.getZ());
            desiredHead = lookYaw(look, bodyYaw);
            desiredBody = desiredHead;
            desiredPitch = lookPitch(look);
            nextIdleLookAt = 0;
        } else if (moving) {
            desiredHead = lookYaw(movement, bodyYaw);
            desiredBody = desiredHead;
            desiredPitch = selected == Summon.SQUID || selected == Summon.BLAZE ? lookPitch(movement) : 0;
            nextIdleLookAt = 0;
        } else {
            // Choose an idle glance every 2–4 seconds, rather than snapping
            // to a new random rotation each tick.
            if (now >= nextIdleLookAt) {
                var random = companion.getRandom();
                if (random.nextBoolean()) {
                    Vec3 look = new Vec3(player.getX() - companion.getX(),
                            player.getEyeY() - companion.getEyeY(), player.getZ() - companion.getZ());
                    idleLookYaw = lookYaw(look, bodyYaw);
                    idleLookPitch = lookPitch(look);
                } else {
                    idleLookYaw = bodyYaw + random.nextInt(141) - 70;
                    idleLookPitch = random.nextInt(31) - 15;
                }
                nextIdleLookAt = now + 2000L + random.nextInt(2001);
            }
            desiredHead = idleLookYaw;
            desiredPitch = idleLookPitch;
            // Occasionally let the body follow the head to avoid extreme
            // neck twists when looking back at the owner.
            float offset = net.minecraft.util.Mth.wrapDegrees(desiredHead - bodyYaw);
            if (Math.abs(offset) > 45) desiredBody = desiredHead - Math.copySign(45f, offset);
        }

        bodyYaw = approachAngle(bodyYaw, desiredBody, moving || target != null ? 12 : 4);
        float headOffset = net.mat0u5.lifeseries.utils.other.OtherUtils.clamp(
                net.minecraft.util.Mth.wrapDegrees(desiredHead - bodyYaw), -60f, 60f);
        companion.setYRot(bodyYaw);
        companion.setYBodyRot(bodyYaw);
        companion.setYHeadRot(approachAngle(companion.getYHeadRot(), bodyYaw + headOffset, 15));
        companion.setXRot(approachAngle(companion.getXRot(), desiredPitch, 6));
    }

    private static float lookYaw(Vec3 direction, float fallback) {
        if (direction.x * direction.x + direction.z * direction.z < 0.000001) return fallback;
        return (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
    }

    private static float lookPitch(Vec3 direction) {
        return net.mat0u5.lifeseries.utils.other.OtherUtils.clamp((float) -Math.toDegrees(
                Math.atan2(direction.y, Math.hypot(direction.x, direction.z))), -45f, 45f);
    }

    private static float approachAngle(float from, float to, float maxStep) {
        return from + net.mat0u5.lifeseries.utils.other.OtherUtils.clamp(net.minecraft.util.Mth.wrapDegrees(to - from), -maxStep, maxStep);
    }

    private void followOwner(ServerPlayer player, ServerLevel level) {
        double distance = companion.distanceTo(player);
        Vec3 before = companion.position();
        Vec3 direction = player.position().subtract(before);
        if (selected == Summon.SQUID) {
            // Water-only support summon: do not walk onto land or attack.
            if (player.isInWater() && distance > 2) {
                Vec3 movement = direction.normalize().scale(0.35);
                Vec3 next = companion.position().add(movement);
                if (safeWater(level, BlockPos.containing(next)) &&
                    level.noCollision(companion, companion.getBoundingBox().move(movement))) {
                    companion.move(MoverType.SELF, movement);
                }
            }
            companion.setDeltaMovement(Vec3.ZERO);
            return;
        }
        if (selected == Summon.BLAZE) {
            // Flying summons track the owner's height as well as horizontal position.
            if (distance > 3) companion.move(MoverType.SELF, direction.normalize().scale(0.28));
            companion.setDeltaMovement(Vec3.ZERO);
        } else {
            if (distance > 3) {
                Vec3 horizontal = new Vec3(direction.x, 0, direction.z).normalize().scale(0.26);
                moveCompanion(horizontal);
            }
            // NoAI also disables normal travel. Apply gravity while following or idle.
            applyCompanionGravity();
        }
        if (distance <= 3) {
            blockedFollowTicks = 0;
            return;
        }
        if (companion.distanceTo(player) >= distance - 0.04) blockedFollowTicks++;
        else blockedFollowTicks = Math.max(0, blockedFollowTicks - 1);
        // Similar to a vanilla pet catch-up: only use loaded, collision-free
        // ground near the owner.
        if (distance > 12 || blockedFollowTicks >= 20) {
            BlockPos feet = player.blockPosition();
            for (int dy : new int[]{0, 1, -1}) {
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    BlockPos pos = feet.offset(0, dy, 0).relative(side, 2);
                    if (!safe(level, pos)) continue;
                    Vec3 dest = Vec3.atBottomCenterOf(pos);
                    AABB box = companion.getBoundingBox().move(dest.subtract(companion.position()));
                    if (!level.getWorldBorder().isWithinBounds(box) || !level.noCollision(companion, box)) continue;
                    //? if <= 1.21.4 {
                    //companion.moveTo(dest.x, dest.y, dest.z, companion.getYRot(), companion.getXRot());
                    //?} else {
                    companion.snapTo(dest.x, dest.y, dest.z, companion.getYRot(), companion.getXRot());
                    //?}
                    companion.resetFallDistance();
                    companion.setDeltaMovement(Vec3.ZERO);
                    companionVerticalSpeed = 0;
                    blockedFollowTicks = 0;
                    return;
                }
            }
        }
    }

    private void applyCompanionGravity() {
        companionVerticalSpeed = Math.max(-3.92, (companionVerticalSpeed - 0.08) * 0.98);
        companion.move(MoverType.SELF, new Vec3(0, companionVerticalSpeed, 0));
        if (companion.verticalCollision || companion.onGround()) companionVerticalSpeed = 0;
        companion.setDeltaMovement(Vec3.ZERO);
    }

    private void moveCompanion(Vec3 horizontal) {
        // Horizontal move may overwrite onGround; capture support beforehand.
        boolean grounded = companion.onGround() || companion.verticalCollisionBelow
                || !companion.level().noCollision(companion, companion.getBoundingBox().move(0, -0.08, 0));
        companion.move(MoverType.SELF, horizontal);
        if (companion.horizontalCollision && grounded && companionVerticalSpeed <= 0) {
            // Extra clearance compensates for gravity being applied before vertical movement.
            companionVerticalSpeed = 0.60;
        }
    }

    private void notice(String text) {
        abilityNotice = text;
        noticeUntil = SuperpowerCooldownService.now() + 2000;
        nextFeedback = 0;
    }

    // Refresh only our own brief effect. Existing longer or stronger effects
    // (including vanilla dolphins) remain untouched.
    private void refreshSquidGrace(ServerPlayer player) {
        if (squidGracePlayer != player) {
            clearSquidGrace();
            squidGracePlayer = player;
        }
        MobEffectInstance current = player.getEffect(MobEffects.DOLPHINS_GRACE);
        if (current != null) {
            if (current != ownedSquidGrace || current.getAmplifier() != 0
                    || current.getDuration() > SQUID_GRACE_TICKS) {
                ownedSquidGrace = null;
                return;
            }
            if (current.getDuration() > SQUID_GRACE_TICKS / 2) return;
        }
        player.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, SQUID_GRACE_TICKS, 0, false, false, true));
        ownedSquidGrace = player.getEffect(MobEffects.DOLPHINS_GRACE);
    }

    private void clearSquidGrace() {
        if (squidGracePlayer != null && ownedSquidGrace != null
                && squidGracePlayer.getEffect(MobEffects.DOLPHINS_GRACE) == ownedSquidGrace
                && ownedSquidGrace.getAmplifier() == 0
                && ownedSquidGrace.getDuration() <= SQUID_GRACE_TICKS) {
            squidGracePlayer.removeEffect(MobEffects.DOLPHINS_GRACE);
        }
        ownedSquidGrace = null;
        squidGracePlayer = null;
    }

    public static float modifyChickenFallDamage(LivingEntity entity, DamageSource source, float amount) {
        if (entity instanceof ServerPlayer player && source.is(net.minecraft.world.damagesource.DamageTypes.FALL)
                && SuperpowersWildcard.getSuperpowerInstance(player) instanceof DungeonMaster master
                && master.selected == Summon.CHICKEN && master.eligible(player)
                && master.companion != null && master.companion.isAlive() && !master.companion.isRemoved()
                && master.companion.level() == player.level()
                && master.companion.distanceTo(player) <= 24
                && master.expiresAt > SuperpowerCooldownService.now()) {
            return amount * 0.52f; // Feather Falling IV-equivalent reduction of raw fall damage.
        }
        return amount;
    }

    public boolean consumeSlimeLanding(ServerPlayer player) {
        if (player == null || player.level() != slimeLevel || slimeLandingUntil <= SuperpowerCooldownService.now()) return false;
        slimeLandingUntil = 0;
        slimeAirborne = false;
        slimeGroundedAt = 0;
        player.resetFallDistance();
        return true;
    }

    // Do not join the actual life team: that would affect life-team membership.
    // Use a private, summon-only scoreboard team with the same color.
    private void updateSummonColor(ServerPlayer player) {
        if (companion == null) return;
        var scoreboard = server.getScoreboard();
        if (summonTeam == null) {
            String name = "gd_" + companion.getUUID().toString().replace("-", "").substring(0, 12);
            summonTeam = scoreboard.getPlayerTeam(name);
            if (summonTeam == null) summonTeam = scoreboard.addPlayerTeam(name);
            summonTeamEntry = companion.getScoreboardName();
            scoreboard.addPlayerToTeam(summonTeamEntry, summonTeam);
        }
        var color = net.mat0u5.lifeseries.LifeSeries.livesManager.getColorForLives(player);
        //? if <= 26.1 {
        /*if (summonTeam.getColor() != color) summonTeam.setColor(color);
        *///?} else {
        if (!summonTeam.getColor().equals(java.util.Optional.of(color))) summonTeam.setColor(java.util.Optional.of(color));
        //?}
        companion.setGlowingTag(true);
    }

    private void clearSummonColor() {
        if (summonTeam != null && server != null) {
            var scoreboard = server.getScoreboard();
            if (scoreboard.getPlayerTeam(summonTeam.getName()) == summonTeam) scoreboard.removePlayerTeam(summonTeam);
        }
        summonTeam = null;
        summonTeamEntry = null;
    }

    public static void maintainPhaseFlight(ServerPlayer player) {
        if (!player.getAbilities().mayfly || !player.getAbilities().flying) {
            player.getAbilities().mayfly = true;
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }
        player.noPhysics = true;
    }

    private static boolean phaseWithinBounds(ServerPlayer player, ServerLevel level, Vec3 pos) {
        // Keep the entire player above the world's lower build boundary.
        //? if <= 1.21.1 {
        //int minY = level.getMinBuildHeight();
        //?} else {
        int minY = level.getMinY();
        //?}
        if (pos.y < minY + 1) return false;
        return level.getWorldBorder().isWithinBounds(player.getBoundingBox().move(pos.subtract(player.position())));
    }

    public static boolean phasing(ServerPlayer player) {
        return SuperpowersWildcard.getSuperpowerInstance(player) instanceof DungeonMaster master
                && master.flightPlayer == player && master.flightUntil > SuperpowerCooldownService.now()
                && master.eligible(player) && player.level() == master.phaseLevel;
    }

    private static boolean phaseClear(ServerPlayer player, ServerLevel level, Vec3 pos) {
        if (!phaseWithinBounds(player, level, pos)) return false;
        AABB box = player.getBoundingBox().move(pos.subtract(player.position()));
        for (BlockPos block : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ),
                BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (!level.hasChunkAt(block)) return false;
        }
        return level.noCollision(player, box);
    }

    private void endFlight(boolean cushion) {
        ServerPlayer player = flightPlayer;
        if (player != null) {
            if (player.isAlive() && player.level() == phaseLevel && !phaseClear(player, phaseLevel, player.position())) {
                Vec3 dest = phaseClear(player, phaseLevel, phaseSafe) ? phaseSafe : phaseOrigin;
                if (phaseClear(player, phaseLevel, dest)) PlayerUtils.teleport(player, dest);
                else {
                    // If both saved positions were obstructed, search nearby open space.
                    BlockPos base = BlockPos.containing(phaseOrigin);
                    search: for (int dy = 0; dy <= 16; dy++) {
                        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
                            Vec3 candidate = Vec3.atBottomCenterOf(base.offset(dx, dy, dz));
                            if (phaseClear(player, phaseLevel, candidate)) {
                                PlayerUtils.teleport(player, candidate);
                                break search;
                            }
                        }
                    }
                }
            }
            player.noPhysics = previousNoPhysics || player.isSpectator();
            SimplePackets.DUNGEON_PHASE.sendToClient(false, player);
            if (!player.isCreative() && !player.isSpectator()) {
                if (grantedFlight) player.getAbilities().mayfly = false;
                player.getAbilities().flying = previousFlying && player.getAbilities().mayfly;
                player.onUpdateAbilities();
                if (cushion && player.isAlive() && !player.onGround() && !player.hasEffect(MobEffects.SLOW_FALLING)) {
                    player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0));
                }
            }
            player.resetFallDistance();
        }
        flightUntil = 0;
        flightPlayer = null;
        phaseOrigin = phaseSafe = null;
        phaseLevel = null;
        grantedFlight = false;
    }

    private void hit(ServerLevel level, LivingEntity victim, float damage) {
        if (!validTarget(victim)) return;
        // Credit belongs to the companion, not its owner: no automatic unlocks.
        //? if <= 1.21 {
        //victim.hurt(companion.damageSources().mobAttack(companion), damage);
        //?} else {
        victim.hurtServer(level, companion.damageSources().mobAttack(companion), damage);
        //?}
    }

    public void dismiss() { if (companion != null) deactivate(); }

    @Override public void turnOff() {
        slimeLandingUntil = 0;
        super.turnOff();
    }

    @Override public void deactivate() {
        try (TwistResourceScope resources = companionResources) {
            if (resources != null) readyAt.put(selected, SuperpowerCooldownService.now() + getCooldownMillis());
        } finally {
            companionResources = null;
            companion = null;
            selected = null;
            target = null;
            super.deactivate();
        }
    }
}
