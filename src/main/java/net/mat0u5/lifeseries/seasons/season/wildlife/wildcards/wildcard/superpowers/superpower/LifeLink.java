package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower;

import net.mat0u5.lifeseries.seasons.season.wildlife.WildLifeConfig;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.*;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import java.util.*;

public class LifeLink extends Superpower {
    // All state is scoped to the current assignment; only guard redistributes health.
    private static final Map<UUID, LifeLink> LINKS = new HashMap<>();
    private final UUID holderId;
    private final boolean assignedAsLastHeart;
    private boolean lastHeartUnlocked, lastHeartClaimed, lastHeartNotified;
    private long lastHeartBuffUntil;
    private net.minecraft.world.item.ItemStack issuedLastHeartBook;
    private UUID partnerId;
    private String partnerName;
    private String formerRedPartner;
    private long nextChange, nextHeal, nextHud, nextEmergency;
    private long dashUntil, reunionUntil;
    private UUID reunionToken;
    private final Set<UUID> reunionUsed=new HashSet<>();
    private boolean wasConnected;
    private boolean wasHugging;
    private boolean wasBedCrouching;
    private long lastBedPress;
    private ServerPlayer dashPlayer;
    private long soloDashUntil, soloDashReady;
    private ServerPlayer soloDashPlayer;
    private ServerLevel soloDashLevel;
    private Vec3 soloDashDirection;

    public LifeLink(ServerPlayer player) {
        super(player);
        holderId=player.getUUID();
        assignedAsLastHeart=net.mat0u5.lifeseries.garden.GardenEventService.wildlife() && ((IPlayer)player).ls$isOnLastLife(false);
        lastHeartUnlocked=assignedAsLastHeart;
    }
    public boolean assignedAsLastHeart() { return assignedAsLastHeart; }
    @Override public Superpowers getSuperpower() { return Superpowers.LIFE_LINK; }
    private static int millis(int seconds) { return (int)Math.min(Integer.MAX_VALUE, Math.max(1L,seconds)*1000L); }
    @Override public int getCooldownMillis() { return millis(WildLifeConfig.get().SUPERPOWER_COOLDOWN_LIFE_LINK.get()); }
    private static boolean eligible(ServerPlayer p) {
        return p!=null && p.isAlive() && !p.isSpectator() && !PlayerUtils.isFakePlayer(p)
                && ((IPlayer)p).ls$isAlive() && !((IPlayer)p).ls$isWatcher();
    }
    private boolean usable(ServerPlayer p) {
        return eligible(p) && !(Mimicry.DISABLE_OTHER_POWER.get() && SuperpowerCooldownService.now()<stolenUntil);
    }
    private ServerPlayer partner() { return partnerId==null?null:PlayerUtils.getPlayer(partnerId); }
    private static double range() { return Math.max(2,Math.min(64,WildLifeConfig.get().SUPERPOWER_LIFE_LINK_RANGE.get())); }
    private boolean partnerRed() {
        if(partnerName==null || !net.mat0u5.lifeseries.garden.GardenEventService.wildlife()) return false;
        Integer lives=net.mat0u5.lifeseries.LifeSeries.livesManager.getScoreLives(partnerName);
        return lives!=null && lives==1;
    }
    private boolean connected(ServerPlayer owner,ServerPlayer other) {
        return usable(owner) && eligible(other) && !partnerRed() && owner.level()==other.level() && owner.distanceTo(other)<=range();
    }
    public static boolean linked(ServerPlayer a,ServerPlayer b) {
        LifeLink first=LINKS.get(a.getUUID()), second=LINKS.get(b.getUUID());
        return first!=null && first.usable(a) && !first.partnerRed() && b.getUUID().equals(first.partnerId)
            || second!=null && second.usable(b) && !second.partnerRed() && a.getUUID().equals(second.partnerId);
    }
    public static void onRespawn(ServerPlayer player) {
        for(LifeLink link:LINKS.values()) {
            if(!player.getUUID().equals(link.holderId) && !player.getUUID().equals(link.partnerId)) continue;
            ServerPlayer owner=link.getPlayer(),other=link.partner();
            if(!link.usable(owner) || !eligible(other) || link.partnerRed()) continue;
            int seconds=Math.max(1, WildLifeConfig.get().SUPERPOWER_LIFE_LINK_REUNION_DURATION.get());
            link.reunionUntil=SuperpowerCooldownService.deadline(millis(seconds));
            link.reunionUsed.clear();
            link.reunionToken=UUID.randomUUID();
            for(ServerPlayer p:List.of(owner,other)) p.sendSystemMessage(Component.literal("Life Link: you have "+seconds+" seconds to reunite. ")
                .append(Component.literal("[Teleport to partner]").withStyle(style->style.withColor(net.minecraft.ChatFormatting.GREEN).withUnderlined(true).withClickEvent(
                    //? if >= 1.21.5 {
                    new net.minecraft.network.chat.ClickEvent.RunCommand("/superpower reunion "+link.reunionToken)
                    //?} else {
                    /*new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND,"/superpower reunion "+link.reunionToken)
                    *///?}
                ))));
        }
    }
    public static boolean tryReunion(ServerPlayer player,String token) {
        if(!eligible(player)) return false;
        for(LifeLink link:LINKS.values()) {
            UUID id=player.getUUID();
            if(!id.equals(link.holderId) && !id.equals(link.partnerId)) continue;
            if(link.reunionToken==null || !link.reunionToken.toString().equals(token) || SuperpowerCooldownService.now()>=link.reunionUntil || link.reunionUsed.contains(id)) continue;
            ServerPlayer owner=link.getPlayer(),other=link.partner();
            if(!link.usable(owner) || !eligible(other) || link.partnerRed()) continue;
            ServerPlayer target=id.equals(link.holderId)?other:owner;
            ServerLevel from=((IPlayer)player).ls$getServerLevel(),to=((IPlayer)target).ls$getServerLevel();
            if(!net.mat0u5.lifeseries.garden.GardenEventService.permitsDimension(from,to)) {
                message(player,"Your partner is in a closed dimension."); return true;
            }
            if(player.isPassenger()) player.stopRiding();
            Vec3 pos=target.position();
            Vec3 destination=null;
            for(Vec3 offset:List.of(new Vec3(1,0,0),new Vec3(-1,0,0),new Vec3(0,0,1),new Vec3(0,0,-1),Vec3.ZERO)) {
                Vec3 candidate=pos.add(offset);
                if(to.noCollision(player,player.getBoundingBox().move(candidate.subtract(player.position()))) && to.getWorldBorder().isWithinBounds(net.minecraft.core.BlockPos.containing(candidate))) { destination=candidate; break; }
            }
            if(destination==null) { message(player,"No safe space near your partner."); return true; }
            Teleportation.spawnTeleportParticles(from,player.position());
            net.mat0u5.matlib.utils.world.LevelUtils.teleport(player,to,destination,player.getYRot(),player.getXRot());
            player.resetFallDistance();
            Teleportation.spawnTeleportParticles(to,destination);
            Teleportation.playTeleportSound(to,destination);
            link.reunionUsed.add(id);
            message(player,"Reunited with your partner!");
            return true;
        }
        return false;
    }
    private void updateUnlock(ServerPlayer owner) {
        if(!net.mat0u5.lifeseries.garden.GardenEventService.wildlife()) return;
        if(formerRedPartner!=null) {
            Integer remaining=net.mat0u5.lifeseries.LifeSeries.livesManager.getScoreLives(formerRedPartner);
            if(remaining!=null && remaining<=0) { lastHeartUnlocked=true; formerRedPartner=null; }
        }
        if(partnerId!=null) {
            Integer lives=net.mat0u5.lifeseries.LifeSeries.livesManager.getScoreLives(partnerName);
            if(lives!=null && lives<=0) { lastHeartUnlocked=true; deactivate(); }
            else if(partnerRed()) {
                formerRedPartner=partnerName;
                if(owner!=null) owner.sendSystemMessage(Component.literal("Your Life Link ended because your partner became red."));
                deactivate();
            }
        }
        if(owner==null || !eligible(owner)) return;
        if(net.mat0u5.lifeseries.garden.GardenEventService.finale() && ((IPlayer)owner).ls$isOnLastLife(false)) lastHeartUnlocked=true;
        if(lastHeartUnlocked && !lastHeartNotified) {
            lastHeartNotified=true;
            if(!assignedAsLastHeart) owner.sendSystemMessage(Component.literal("SECRET — Read discreetly").withStyle(net.minecraft.ChatFormatting.YELLOW,net.minecraft.ChatFormatting.BOLD));
            owner.sendSystemMessage(Component.literal(assignedAsLastHeart?"You received Last Heart instead of Life Link. ":"An alternative to your Life Link has awakened. Quietly claim your guide when your partner isn't watching. ")
                .append(Component.literal("[Claim Last Heart guide]").withStyle(style->style.withColor(net.minecraft.ChatFormatting.GOLD).withUnderlined(true).withClickEvent(
                    //? if >= 1.21.5 {
                    new net.minecraft.network.chat.ClickEvent.RunCommand("/superpower lastheart")
                    //?} else {
                    /*new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND,"/superpower lastheart")
                    *///?}
                ))));
        }
    }
    public boolean canClaimLastHeart() { return lastHeartUnlocked && !lastHeartClaimed && eligible(getPlayer()); }
    public void markLastHeartClaimed(net.minecraft.world.item.ItemStack book) { lastHeartClaimed=true; issuedLastHeartBook=book.copy(); }
    public boolean destroyLastHeartBook(ServerPlayer player) {
        if(!lastHeartClaimed || issuedLastHeartBook==null || !holderId.equals(player.getUUID())) return false;
        var inventory=player.getInventory();
        for(int i=0;i<inventory.getContainerSize();i++) {
            var stack=inventory.getItem(i);
            //? if >= 1.20.5 {
            boolean matches=net.minecraft.world.item.ItemStack.isSameItemSameComponents(stack,issuedLastHeartBook);
            //?} else {
            /*boolean matches=net.minecraft.world.item.ItemStack.isSameItemSameTags(stack,issuedLastHeartBook);
            *///?}
            if(!matches) continue;
            stack.shrink(1);
            inventory.setChanged();
            player.containerMenu.broadcastChanges();
            issuedLastHeartBook=null;
            return true;
        }
        return false;
    }
    private boolean lastHeartReady(ServerPlayer owner) {
        return net.mat0u5.lifeseries.garden.GardenEventService.wildlife() && lastHeartUnlocked && partnerId==null && usable(owner)
            && SuperpowerCooldownService.now()>=cooldown;
    }
    private KeyPressResult useLastHeart(ServerPlayer owner) {
        if(!lastHeartReady(owner)) { sendCooldownPacket(); return KeyPressResult.COOLDOWN; }
        owner.heal(4);
        owner.addEffect(new MobEffectInstance(MobEffects.RESISTANCE,200,1,false,false,true));
        lastHeartBuffUntil=SuperpowerCooldownService.deadline(10000);
        cooldown(90000); sendCooldownPacket(); sendShowCooldownPacket();
        message(owner,"Last Heart activated."); return KeyPressResult.ACTIVATED;
    }
    public boolean preventFatal(ServerPlayer owner) {
        if(!lastHeartReady(owner)) return false;
        owner.setHealth(2);
        cooldown(90000); sendCooldownPacket(); sendShowCooldownPacket();
        message(owner,"Last Heart saved you."); return true;
    }
    private boolean select(ServerPlayer owner) {
        if(SuperpowerCooldownService.now()<lastHeartBuffUntil) { message(owner,"Wait until your current effect ends."); return false; }
        Entity aimed=PlayerUtils.getEntityLookingAt(owner,16);
        if(!(aimed instanceof ServerPlayer other) || other==owner || !eligible(other)) {
            message(owner,"Look at a living player to form a Life Link."); return false;
        }
        if(net.mat0u5.lifeseries.garden.GardenEventService.wildlife() && ((IPlayer)other).ls$isOnLastLife(false)) {
            message(owner,"You cannot form a Life Link with a red player."); return false;
        }
        if(other.getUUID().equals(partnerId)) { message(owner,"Already linked to "+partnerName); return false; }
        long now=SuperpowerCooldownService.now();
        if(now<nextChange) { message(owner,"Change partner in "+seconds(nextChange,now)+"s"); return false; }
        // A player can participate in only one link, preventing stacked healing and shields.
        for(LifeLink link:LINKS.values()) {
            if(link==this) continue;
            ServerPlayer existing=link.getPlayer();
            if((existing!=null && (existing.getUUID().equals(other.getUUID()) || existing.getUUID().equals(owner.getUUID())))
                    || other.getUUID().equals(link.partnerId) || owner.getUUID().equals(link.partnerId)) {
                message(owner,"One of you already has a Life Link."); return false;
            }
        }
        ServerPlayer old=partner();
        if(old!=null) old.sendSystemMessage(Component.literal("Your Life Link has ended."));
        reunionUntil=0; reunionToken=null; reunionUsed.clear();
        formerRedPartner=null;
        partnerId=other.getUUID(); partnerName=other.getScoreboardName();
        LINKS.put(owner.getUUID(),this);
        nextChange=now+millis(WildLifeConfig.get().SUPERPOWER_LIFE_LINK_CHANGE_COOLDOWN.get());
        nextHeal=now+1000; nextHud=0; wasHugging=false; wasBedCrouching=false; lastBedPress=0;
        active=true; triggerActivated();
        message(owner,"Life Link formed with "+partnerName+"!");
        message(other,owner.getScoreboardName()+" formed a Life Link with you!");
        return true;
    }
    @Override public KeyPressResult onKeyPressed() {
        ServerPlayer owner=getPlayer();
        if(!eligible(owner)) return KeyPressResult.DEAD;
        if(!usable(owner)) return KeyPressResult.STOLEN;
        updateUnlock(owner);
        if(partnerId==null || owner.isShiftKeyDown()) {
            Entity aimed=PlayerUtils.getEntityLookingAt(owner,16);
            if(!assignedAsLastHeart && aimed instanceof ServerPlayer) return select(owner)?KeyPressResult.ACTIVATED:KeyPressResult.MISSING;
            if(partnerId==null && lastHeartUnlocked) {
                if(owner.getMaxHealth()-owner.getHealth()>=4.0f && lastHeartReady(owner)) return useLastHeart(owner);
                return soloDash(owner);
            }
            if(partnerId!=null && owner.isShiftKeyDown() && lastHeartUnlocked) {
                deactivate(); nextChange=Math.max(nextChange,SuperpowerCooldownService.deadline(millis(WildLifeConfig.get().SUPERPOWER_LIFE_LINK_CHANGE_COOLDOWN.get())));
                return KeyPressResult.DEACTIVATED;
            }
            return KeyPressResult.MISSING;
        }
        if(SuperpowerCooldownService.now()<Math.max(cooldown,soloDashReady)) { sendCooldownPacket(); return KeyPressResult.COOLDOWN; }
        return dash(owner)?KeyPressResult.ACTIVATED:KeyPressResult.MISSING;
    }
    @Override public void activate() { onKeyPressed(); }

    private KeyPressResult soloDash(ServerPlayer owner) {
        long now=SuperpowerCooldownService.now();
        if(now<soloDashReady) { message(owner,"Dash ready in "+seconds(soloDashReady,now)+"s"); return KeyPressResult.COOLDOWN; }
        if(owner.isPassenger() || owner.isSleeping()) return KeyPressResult.MISSING;
        soloDashDirection=owner.getLookAngle().normalize();
        soloDashPlayer=owner; soloDashLevel=((IPlayer)owner).ls$getServerLevel();
        soloDashUntil=now+850; soloDashReady=SuperpowerCooldownService.deadline(getCooldownMillis());
        triggerActivated(); updateSoloDash(owner,now);
        return KeyPressResult.ACTIVATED;
    }
    private void stopSoloDash() {
        if(soloDashPlayer!=null && soloDashPlayer.isAlive()) {
            soloDashPlayer.setDeltaMovement(Vec3.ZERO);
            soloDashPlayer.connection.send(new ClientboundSetEntityMotionPacket(soloDashPlayer));
            soloDashPlayer.resetFallDistance();
        }
        soloDashUntil=0; soloDashPlayer=null; soloDashLevel=null;
    }
    private void updateSoloDash(ServerPlayer owner,long now) {
        if(soloDashUntil==0) return;
        if(!usable(owner) || owner!=soloDashPlayer || owner.isPassenger() || owner.isSleeping()
            || partnerId!=null || now>=soloDashUntil || ((IPlayer)owner).ls$getServerLevel()!=soloDashLevel
            || owner.horizontalCollision) { stopSoloDash(); return; }
        Vec3 motion=soloDashDirection.scale(1.25);
        if(!soloDashLevel.noCollision(owner,owner.getBoundingBox().move(motion))
            || !soloDashLevel.getWorldBorder().isWithinBounds(owner.getBoundingBox().move(motion))) {
            stopSoloDash(); return;
        }
        owner.setDeltaMovement(motion);
        owner.connection.send(new ClientboundSetEntityMotionPacket(owner));
        owner.resetFallDistance();
    }
    private boolean dash(ServerPlayer owner) {
        ServerPlayer other=partner();
        if(!connected(owner,other) || owner.isPassenger()) { message(owner,"Your partner must be nearby to dash."); return false; }
        Vec3 delta=other.position().subtract(owner.position());
        if(delta.length()<2) { message(owner,"You are already close to your partner."); return false; }
        ServerLevel level=((IPlayer)owner).ls$getServerLevel();
        if(level.clip(new ClipContext(owner.getEyePosition(),other.getEyePosition(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,owner)).getType()!=HitResult.Type.MISS) {
            message(owner,"Your partner is obstructed."); return false;
        }
        dashPlayer=owner; dashUntil=SuperpowerCooldownService.now()+850;
        cooldown(getCooldownMillis()); soloDashReady=Math.max(soloDashReady,cooldown); sendCooldownPacket(); sendShowCooldownPacket();
        triggerActivated();
        updateDash(owner,other);
        return true;
    }
    private void updateDash(ServerPlayer owner,ServerPlayer other) {
        Vec3 delta=other.position().subtract(owner.position());
        if(delta.length()<2 || owner.horizontalCollision) {
            dashUntil=0; dashPlayer=null;
            owner.setDeltaMovement(Vec3.ZERO);
        } else {
            double speed=Math.min(1.25,Math.max(0.25,(delta.length()-1.6)*0.45));
            owner.setDeltaMovement(delta.normalize().scale(speed));
        }
        owner.connection.send(new ClientboundSetEntityMotionPacket(owner));
        owner.resetFallDistance();
    }
    @Override public void tick() {
        ServerPlayer owner=getPlayer(),other=partner();
        long now=SuperpowerCooldownService.now();
        updateUnlock(owner);
        updateSoloDash(owner,now);
        if(partnerId==null) return;
        if(owner==null) return;
        if(!usable(owner)) {
            wasConnected=false; wasHugging=false; wasBedCrouching=false; lastBedPress=0; dashUntil=0; dashPlayer=null;
            if(owner!=null && ((IPlayer)owner).ls$isDead()) deactivate();
            return;
        }
        boolean connected=connected(owner,other);
        if(connected!=wasConnected) {
            wasConnected=connected;
            if(connected) message(other,"Life Link with "+owner.getScoreboardName()+" is active.");
        }
        if(dashUntil>0) {
            if(now>=dashUntil || !connected || owner!=dashPlayer || owner.isPassenger()) {
                if(owner==dashPlayer) {
                    owner.setDeltaMovement(Vec3.ZERO);
                    owner.connection.send(new ClientboundSetEntityMotionPacket(owner));
                    owner.resetFallDistance();
                }
                dashUntil=0; dashPlayer=null;
            } else updateDash(owner,other);
        }
        // A mutual crouch hug activates healing. Small tolerance accounts for
        // vanilla entity pushing, which can separate touching hitboxes each tick.
        boolean ownerAtBed=connected && onPartnersBed(owner,other);
        boolean partnerAtBed=connected && onPartnersBed(other,owner);
        boolean bedside=ownerAtBed || partnerAtBed;
        boolean bedCrouching=(ownerAtBed && owner.isShiftKeyDown()) || (partnerAtBed && other.isShiftKeyDown());
        if(bedCrouching && !wasBedCrouching) {
            lastBedPress=now;

        }
        if(!bedside) lastBedPress=0;
        // Refresh a short acceleration window with each crouch. Advance the clock
        // smoothly each server tick instead of issuing version-sensitive commands.
        boolean accelerating=bedside && lastBedPress>0 && now-lastBedPress<=1250;
        if(accelerating) advanceBedtime(((IPlayer)owner).ls$getServerLevel());
        wasBedCrouching=bedCrouching;
        boolean bedtimeHealing=bedside && lastBedPress>0 && now-lastBedPress<=1250
                && (owner.getHealth()<owner.getMaxHealth() || other.getHealth()<other.getMaxHealth());
        boolean hugging=bedtimeHealing || (connected && owner.isShiftKeyDown() && other.isShiftKeyDown()
                && owner.getBoundingBox().inflate(0.12,0,0.12).intersects(other.getBoundingBox()));
        if(hugging && !wasHugging) nextHeal=now+1000;
        wasHugging=hugging;
        if(hugging) {
            if(now>=nextHeal) {
                nextHeal=now+1000;
                owner.heal(1);
                other.heal(1);
                ServerLevel level=((IPlayer)owner).ls$getServerLevel();
                Vec3 middle=owner.position().lerp(other.position(),0.5).add(0,1.3,0);
                level.sendParticles(ParticleTypes.HEART,middle.x,middle.y,middle.z,3,0.25,0.2,0.25,0);
            }
        }
        boolean watching=connected && watching(owner,other);
        if(watching) {
            // Short vanilla effect refresh; never remove another source's effect.
            MobEffectInstance current=other.getEffect(MobEffects.RESISTANCE);
            if(current==null || (current.getAmplifier()==0 && current.getDuration()<=10))
                other.addEffect(new MobEffectInstance(MobEffects.RESISTANCE,15,0,false,false,true));
        }
        if(nextEmergency>0 && now>=nextEmergency) {
            nextEmergency=0;
            playReadySound(true);
        }
        if(nextChange>0 && now>=nextChange) {
            nextChange=0;
            playReadySound(true);
        }
        if(connected) equalizeIfCritical(owner,other,now);
        if(now>=nextHud) {
            nextHud=now+500;
            String status=bedtimeHealing?"Bedtime healing":accelerating?"Bedtime: speeding up":bedside?"Bedtime: crouch repeatedly":hugging?"Healing hug":watching?"Protecting":connected?Math.round(owner.distanceTo(other))+"m":"Dormant";
            PlayerUtils.displayMessageToPlayer(owner,Component.literal("Life Link: "+partnerName+" | "+status+" | "
                    +(now<cooldown?"Dash "+seconds(cooldown,now)+"s":"Dash ready")+" | "
                    +(now<nextEmergency?"Guard "+seconds(nextEmergency,now)+"s":"Guard ready")),15);
            if(connected) {
                ServerLevel level=((IPlayer)owner).ls$getServerLevel();
                Vec3 a=owner.position().add(0,0.9,0),b=other.position().add(0,0.9,0);
                int count=Math.min(24,Math.max(3,(int)a.distanceTo(b)*2));
                for(int i=1;i<count;i++) {
                    Vec3 v=a.lerp(b,i/(double)count);
                    // The link is a private visual aid for its holder, not a public trail.
                    level.sendParticles(owner, ParticleTypes.HAPPY_VILLAGER, true,
                            //? if >= 1.21.5 {
                            false,
                            //?}
                            v.x,v.y,v.z,1,0,0,0,0);
                }
            }
        }
    }
    private static void advanceBedtime(ServerLevel level) {
        if(level.dimension()!=net.minecraft.world.level.Level.OVERWORLD) return;
        //? if <= 1.21.11 {
        /*long time=level.getDayTime();
        long phase=Math.floorMod(time,24000L);
        if(phase>=12000) level.setDayTime(time+Math.min(39L,24000L-phase));
        *///?} else {
        long time=level.getOverworldClockTime();
        long phase=Math.floorMod(time,24000L);
        if(phase>=12000) level.clockManager().setTotalTicks(level.registryAccess().getOrThrow(net.minecraft.world.clock.WorldClocks.OVERWORLD),time+Math.min(39L,24000L-phase));
        //?}
    }
    private static boolean onPartnersBed(ServerPlayer owner,ServerPlayer other) {
        if(!other.isSleeping() || owner.isSleeping() || owner.isPassenger()) return false;
        var sleepingPos=other.getSleepingPos();
        if(sleepingPos.isEmpty()) return false;
        var bed=sleepingPos.get();
        var level=((IPlayer)owner).ls$getServerLevel();
        var state=level.getBlockState(bed);
        if(!(state.getBlock() instanceof net.minecraft.world.level.block.BedBlock)) return false;
        var facing=state.getValue(net.minecraft.world.level.block.BedBlock.FACING);
        var second=bed.relative(state.getValue(net.minecraft.world.level.block.BedBlock.PART)==net.minecraft.world.level.block.state.properties.BedPart.HEAD?facing.getOpposite():facing);
        // Bed collision surface is below a full block; use actual feet height
        // and horizontal overlap instead of requiring a particular blockPosition/onGround.
        var feet=owner.getBoundingBox();
        for(var part:List.of(bed,second)) {
            if(!level.getBlockState(part).is(state.getBlock())) continue;
            if(owner.getY()>=part.getY()+0.45 && owner.getY()<=part.getY()+0.85
                    && feet.maxX>part.getX() && feet.minX<part.getX()+1
                    && feet.maxZ>part.getZ() && feet.minZ<part.getZ()+1) return true;
        }
        return false;
    }
    private static boolean watching(ServerPlayer owner,ServerPlayer other) {
        Vec3 eye=owner.getEyePosition();
        Vec3 end=eye.add(owner.getLookAngle().scale(range()+1));
        var hit=other.getBoundingBox().inflate(0.1).clip(eye,end);
        if(hit.isEmpty()) return false;
        ServerLevel level=((IPlayer)owner).ls$getServerLevel();
        return level.clip(new ClipContext(eye,hit.get(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,owner)).getType()==HitResult.Type.MISS;
    }
    private void equalizeIfCritical(ServerPlayer owner,ServerPlayer other,long now) {
        if(now<nextEmergency || Math.min(owner.getHealth(),other.getHealth())>6) return;
        float a=owner.getHealth(),b=other.getHealth();
        if(Math.abs(a-b)<0.01f) return;
        // Redistribute existing health, never create extra HP. Respect different
        // maximum health values and ignore absorption hearts.
        float total=a+b;
        float first=Math.min(owner.getMaxHealth(),total/2);
        float second=Math.min(other.getMaxHealth(),total-first);
        first=Math.min(owner.getMaxHealth(),total-second);
        if(Math.min(first,second)<=0 || Math.abs(first-a)<0.01f) return;
        // Do not spend the guard if equalization would not help the lower-health player.
        if(a<b && first<=a || b<a && second<=b) return;
        nextEmergency=now+millis(WildLifeConfig.get().SUPERPOWER_LIFE_LINK_GUARD_COOLDOWN.get());
        owner.setHealth(first);
        other.setHealth(second);
        message(owner,"Life Link: hearts shared!");
        message(other,"Life Link: hearts shared!");
        ServerLevel level=((IPlayer)owner).ls$getServerLevel();
        for(ServerPlayer p:List.of(owner,other))
            level.sendParticles(ParticleTypes.HEART,p.getX(),p.getY()+1.3,p.getZ(),8,0.3,0.35,0.3,0);
    }
    @Override public void deactivate() {
        ServerPlayer owner=getPlayer(),other=partner();
        stopSoloDash();
        LINKS.remove(holderId,this);
        if(partnerId!=null && other!=null) other.sendSystemMessage(Component.literal("Your Life Link has ended."));
        reunionUntil=0; reunionToken=null; reunionUsed.clear();
        partnerId=null; partnerName=null; dashUntil=0; dashPlayer=null; wasConnected=false; wasHugging=false; wasBedCrouching=false; lastBedPress=0;
        super.deactivate();
    }
    private static long seconds(long end,long now) { return Math.max(0,(end-now+999)/1000); }
    private static void message(ServerPlayer p,String text) { PlayerUtils.displayMessageToPlayer(p,Component.literal(text),40); }
}
