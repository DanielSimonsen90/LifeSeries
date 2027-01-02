package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard;

import net.mat0u5.lifeseries.entity.triviabot.server.trivia.WildLifeTriviaHandler;
import net.mat0u5.lifeseries.seasons.season.wildlife.WildLifeConfig;
import net.mat0u5.lifeseries.seasons.season.wildlife.morph.MorphManager;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.Wildcard;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.Wildcards;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.mat0u5.matlib.config.entry.ConfigRef;
import net.mat0u5.matlib.utils.player.AttributeUtils;
import net.minecraft.server.level.ServerPlayer;

public class SizeShifting extends Wildcard {

    public static double MIN_SIZE_HARD = 0.06;
    public static double MAX_SIZE_HARD = 16;

    public static final ConfigRef<Double> MIN_SIZE = ConfigRef.of(() -> WildLifeConfig.get().WILDCARD_SIZESHIFTING_MIN_SIZE);
    public static final ConfigRef<Double> MAX_SIZE = ConfigRef.of(() -> WildLifeConfig.get().WILDCARD_SIZESHIFTING_MAX_SIZE);

    public static double MIN_SIZE_NERFED = 0.6;
    public static double MAX_SIZE_NERFED = 1.5;

    public static final ConfigRef<Double> SIZE_CHANGE_MULTIPLIER = ConfigRef.of(() -> WildLifeConfig.get().WILDCARD_SIZESHIFTING_SIZE_CHANGE_MULTIPLIER);
    public static double SIZE_CHANGE_STEP = 0.0015;
    private static final double TRAVEL_CLEARANCE = 0.5;

    public static final ConfigRef<Boolean> FIX_SIZECHANGING_BUGS = ConfigRef.of(() -> WildLifeConfig.get().WILDCARD_SIZESHIFTING_FIX_BUGS);
    
    @Override
    public Wildcards getType() {
        return Wildcards.SIZE_SHIFTING;
    }

    @Override
    public void tick() {
        for (ServerPlayer player : PlayerUtils.getAllFunctioningPlayers()) {
            if (WildLifeTriviaHandler.cursedGigantificationPlayers.contains(player.getUUID())) continue;
            if (player.isSpectator()) continue;
            if (player.isShiftKeyDown()) {
                //? if > 1.20.3 {
                addPlayerSize(player, -SIZE_CHANGE_STEP * SIZE_CHANGE_MULTIPLIER.get());
                //?}
            }
        }
    }

    public static void onHoldingJump(ServerPlayer player) {
        if(net.mat0u5.lifeseries.garden.GardenEventService.finale()) return;
        if (WildLifeTriviaHandler.cursedGigantificationPlayers.contains(player.getUUID())) return;
        if (player.isSpectator()) return;
        if (((IPlayer) player).ls$isWatcher()) return;
        //? if > 1.20.3 {
        if (net.mat0u5.lifeseries.garden.GardenEventService.active() &&
                !net.mat0u5.lifeseries.LifeSeries.currentSession.statusStarted()) return;
        // Changing the player's collision box mid-jump causes server/client
        // movement corrections on steps. Let normal airborne movement finish.
        if (!player.onGround() && !player.isInWater()) return;
        if (player.isPassenger()) return;
        double current = getPlayerSize(player);
        double proposed = Math.min(MAX_SIZE_HARD, Math.min(MAX_SIZE.get(),
                current + SIZE_CHANGE_STEP * SIZE_CHANGE_MULTIPLIER.get()));
        if (Wildcard.isFinale()) proposed = Math.min(proposed, MAX_SIZE_NERFED);
        if (proposed <= current) return;
        if (!canGrow(player, current, proposed)) return;
        setPlayerSize(player, proposed);
        //?}
    }

    //? if > 1.20.3 {
    public static double getPlayerSize(ServerPlayer player) {
        return AttributeUtils.SCALE.of(player).get();
    }

    public static boolean canGrow(ServerPlayer player, double previous, double next) {
        var box = player.getBoundingBox();
        double ratio = next / previous;
        double halfX = box.getXsize() * ratio / 2;
        double halfZ = box.getZsize() * ratio / 2;
        // Preserve the actual pose and feet position instead of assuming
        // a standing player, including players who are swimming.
        var grown = new net.minecraft.world.phys.AABB(
                player.getX() - halfX, box.minY, player.getZ() - halfZ,
                player.getX() + halfX, box.minY + box.getYsize() * ratio, player.getZ() + halfZ);
        var level = ((IPlayer) player).ls$getServerLevel();
        if (!level.getWorldBorder().isWithinBounds(grown) || !level.noCollision(player, grown)) return false;
        if (!isTravelling(player)) return true;

        // The client is ahead of the server position, so a tight fit here can already overlap the next step there
        double aboveSteps = grown.minY + Math.min(player.maxUpStep(), grown.getYsize() / 2);
        return level.noCollision(player, new net.minecraft.world.phys.AABB(
                grown.minX - TRAVEL_CLEARANCE, aboveSteps, grown.minZ - TRAVEL_CLEARANCE,
                grown.maxX + TRAVEL_CLEARANCE, grown.maxY, grown.maxZ + TRAVEL_CLEARANCE));
    }

    private static boolean isTravelling(ServerPlayer player) {
        //? if >= 1.21.2 {
        var input = player.getLastClientInput();
        return input.forward() || input.backward() || input.left() || input.right();
        //?} else {
        /*return true;
        *///?}
    }

    public static void addPlayerSize(ServerPlayer player, double amount) {
        setPlayerSize(player, getPlayerSize(player)+amount);
    }

    public static void setPlayerSize(ServerPlayer player, double size) {
        if (size < MIN_SIZE_HARD) size = MIN_SIZE_HARD;
        if (size > MAX_SIZE_HARD) size = MAX_SIZE_HARD;
        if (size < MIN_SIZE.get()) size = MIN_SIZE.get();
        if (size > MAX_SIZE.get()) size = MAX_SIZE.get();

        if (Wildcard.isFinale()) {
            if (size < MIN_SIZE_NERFED) size = MIN_SIZE_NERFED;
            if (size > MAX_SIZE_NERFED) size = MAX_SIZE_NERFED;
        }


        if (MorphManager.getOrCreateComponent(player).isMorphed()) return;

        AttributeUtils.SCALE.of(player).set(size);
    }
    public static void setPlayerSizeUnchecked(ServerPlayer player, double size) {
        AttributeUtils.SCALE.of(player).set(size);
    }

    private static final java.util.Map<java.util.UUID,Double> gardenSteps=new java.util.HashMap<>();
    public static void restoreGardenSize(ServerPlayer player) {
        double size=getPlayerSize(player);
        if(Math.abs(size-1)<0.000001) { gardenSteps.remove(player.getUUID()); return; }
        if(MorphManager.getOrCreateComponent(player).isMorphed()) return;
        double step=gardenSteps.computeIfAbsent(player.getUUID(),id->Math.abs(size-1)/1200.0);
        double next=size<1?Math.min(1,size+step):Math.max(1,size-step);
        if(next>size) {
            var box=player.getBoundingBox();
            double ratio=next/size;
            double halfX=box.getXsize()*ratio/2, halfZ=box.getZsize()*ratio/2;
            double height=1.8*next;
            var level=((IPlayer)player).ls$getServerLevel();
            var proposed=new net.minecraft.world.phys.AABB(player.getX()-halfX,box.minY,player.getZ()-halfZ,
                    player.getX()+halfX,box.minY+height,player.getZ()+halfZ);
            if(!level.noCollision(player,proposed)) {
                var crawl=new net.minecraft.world.phys.AABB(player.getX()-0.3*next,box.minY,player.getZ()-0.3*next,
                        player.getX()+0.3*next,box.minY+0.6*next,player.getZ()+0.3*next);
                if(!level.noCollision(player,crawl)) return;
                player.setPose(net.minecraft.world.entity.Pose.SWIMMING);
                player.refreshDimensions();
            }
        }
        setPlayerSizeUnchecked(player,next);
        player.refreshDimensions();
        if(next==1) gardenSteps.remove(player.getUUID());
    }

    public static void resetSizesTick(boolean isActive) {
        for (ServerPlayer player : PlayerUtils.getAllPlayers()) {
            if(net.mat0u5.lifeseries.garden.GardenEventService.finale()) {
                if(net.mat0u5.lifeseries.LifeSeries.currentSession.statusStarted()) restoreGardenSize(player);
                continue;
            }
            gardenSteps.remove(player.getUUID());
            boolean isWatcher = ((IPlayer) player).ls$isWatcher();
            boolean isDeadSpectator = player.isSpectator() && ((IPlayer) player).ls$isDead();
            if (!isActive || isDeadSpectator || isWatcher) {
                double size = getPlayerSize(player);
                if (WildLifeTriviaHandler.cursedGigantificationPlayers.contains(player.getUUID()) && !isWatcher && !isDeadSpectator) continue;
                if (size == 1) continue;
                if (size < 0.98) {
                    addPlayerSize(player, 0.01);
                }
                else if (size > 1.02) {
                    addPlayerSize(player, -0.01);
                }
                else {
                    setPlayerSize(player, 1);
                }
            }
        }
    }
    //?}
}
