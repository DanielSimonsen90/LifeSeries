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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import java.util.*;

public class LifeLink extends Superpower {
    // All state is scoped to the current assignment; never transfer damage.
    private static final Map<UUID, LifeLink> LINKS = new HashMap<>();
    private static final Set<UUID> SHARING = new HashSet<>();
    private UUID partnerId;
    private String partnerName;
    private long nextChange, nextHeal, nextHud, nextEmergency;
    private long dashUntil;
    private boolean wasConnected;
    private boolean wasHugging;
    private ServerPlayer dashPlayer;

    public LifeLink(ServerPlayer player) { super(player); }
    @Override public Superpowers getSuperpower() { return Superpowers.LIFE_LINK; }
    private static int millis(int seconds) { return (int)Math.min(Integer.MAX_VALUE, Math.max(1L,seconds)*1000L); }
    @Override public int getCooldownMillis() { return millis(WildLifeConfig.get().SUPERPOWER_COOLDOWN_LIFE_LINK.get()); }
    private static boolean eligible(ServerPlayer p) {
        return p!=null && p.isAlive() && !p.isSpectator() && !PlayerUtils.isFakePlayer(p)
                && ((IPlayer)p).ls$isAlive() && !((IPlayer)p).ls$isWatcher();
    }
    private boolean usable(ServerPlayer p) {
        return eligible(p) && !(Mimicry.DISABLE_OTHER_POWER.get() && System.currentTimeMillis()<stolenUntil);
    }
    private ServerPlayer partner() { return partnerId==null?null:PlayerUtils.getPlayer(partnerId); }
    private static double range() { return Math.max(2,Math.min(64,WildLifeConfig.get().SUPERPOWER_LIFE_LINK_RANGE.get())); }
    private boolean connected(ServerPlayer owner,ServerPlayer other) {
        return usable(owner) && eligible(other) && owner.level()==other.level() && owner.distanceTo(other)<=range();
    }
    private boolean select(ServerPlayer owner) {
        Entity aimed=PlayerUtils.getEntityLookingAt(owner,16);
        if(!(aimed instanceof ServerPlayer other) || other==owner || !eligible(other)) {
            message(owner,"Look at a living player to form a Life Link."); return false;
        }
        if(other.getUUID().equals(partnerId)) { message(owner,"Already linked to "+partnerName); return false; }
        long now=System.currentTimeMillis();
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
        if(old!=null) message(old,"Your Life Link has ended.");
        partnerId=other.getUUID(); partnerName=other.getScoreboardName();
        LINKS.put(owner.getUUID(),this);
        nextChange=now+millis(WildLifeConfig.get().SUPERPOWER_LIFE_LINK_CHANGE_COOLDOWN.get());
        nextHeal=now+4000; nextHud=0;
        active=true; triggerActivated();
        message(owner,"Life Link formed with "+partnerName+"!");
        message(other,owner.getScoreboardName()+" formed a Life Link with you!");
        return true;
    }
    @Override public KeyPressResult onKeyPressed() {
        ServerPlayer owner=getPlayer();
        if(!eligible(owner)) return KeyPressResult.DEAD;
        if(!usable(owner)) return KeyPressResult.STOLEN;
        if(partnerId==null || owner.isShiftKeyDown()) return select(owner)?KeyPressResult.ACTIVATED:KeyPressResult.MISSING;
        if(System.currentTimeMillis()<cooldown) { sendCooldownPacket(); return KeyPressResult.COOLDOWN; }
        return dash(owner)?KeyPressResult.ACTIVATED:KeyPressResult.MISSING;
    }
    @Override public void activate() { onKeyPressed(); }

    private boolean dash(ServerPlayer owner) {
        ServerPlayer other=partner();
        if(!connected(owner,other) || owner.isPassenger()) { message(owner,"Your partner must be nearby to dash."); return false; }
        Vec3 delta=other.position().subtract(owner.position());
        if(delta.length()<2) { message(owner,"You are already close to your partner."); return false; }
        ServerLevel level=((IPlayer)owner).ls$getServerLevel();
        if(level.clip(new ClipContext(owner.getEyePosition(),other.getEyePosition(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,owner)).getType()!=HitResult.Type.MISS) {
            message(owner,"Your partner is obstructed."); return false;
        }
        dashPlayer=owner; dashUntil=System.currentTimeMillis()+850;
        cooldown(getCooldownMillis()); sendCooldownPacket(); sendShowCooldownPacket();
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
        long now=System.currentTimeMillis();
        if(partnerId==null) return;
        if(!usable(owner)) {
            wasConnected=false; wasHugging=false; dashUntil=0; dashPlayer=null;
            if(owner==null || !eligible(owner)) deactivate();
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
        boolean hugging=connected && owner.isShiftKeyDown() && other.isShiftKeyDown()
                && owner.getBoundingBox().inflate(0.12,0,0.12).intersects(other.getBoundingBox());
        if(hugging && !wasHugging) nextHeal=Math.min(nextHeal,now+1000);
        wasHugging=hugging;
        if(hugging) {
            if(now>=nextHeal) {
                nextHeal=now+1000;
                healWithoutShare(owner,1);
                healWithoutShare(other,1);
                ServerLevel level=((IPlayer)owner).ls$getServerLevel();
                Vec3 middle=owner.position().lerp(other.position(),0.5).add(0,1.3,0);
                level.sendParticles(ParticleTypes.HEART,middle.x,middle.y,middle.z,3,0.25,0.2,0.25,0);
            }
        } else if(connected && now>=nextHeal) {
            nextHeal=now+4000;
            healWithoutShare(owner,1);
            healWithoutShare(other,1);
        }
        if(now>=nextHud) {
            nextHud=now+500;
            String status=hugging?"Healing hug":connected?Math.round(owner.distanceTo(other))+"m":"Dormant";
            PlayerUtils.displayMessageToPlayer(owner,Component.literal("Life Link: "+partnerName+" | "+status+" | "
                    +(now<cooldown?"Dash "+seconds(cooldown,now)+"s":"Dash ready")+" | "
                    +(now<nextEmergency?"Guard "+seconds(nextEmergency,now)+"s":"Guard ready")),15);
            if(connected) {
                ServerLevel level=((IPlayer)owner).ls$getServerLevel();
                Vec3 a=owner.position().add(0,0.9,0),b=other.position().add(0,0.9,0);
                int count=Math.min(24,Math.max(3,(int)a.distanceTo(b)*2));
                for(int i=1;i<count;i++) {
                    Vec3 v=a.lerp(b,i/(double)count);
                    level.sendParticles(ParticleTypes.HAPPY_VILLAGER,v.x,v.y,v.z,1,0,0,0,0);
                }
            }
        }
    }
    private static LifeLink activeLink(ServerPlayer p) {
        for(LifeLink link:LINKS.values()) {
            ServerPlayer owner=link.getPlayer(),other=link.partner();
            if(link.connected(owner,other) && (p==owner || p==other)) return link;
        }
        return null;
    }
    private static void healWithoutShare(ServerPlayer p,float amount) {
        if(!SHARING.add(p.getUUID())) return;
        try { p.heal(amount); } finally { SHARING.remove(p.getUUID()); }
    }
    public static void shareHealing(ServerPlayer p,float amount) {
        if(amount<=0 || SHARING.contains(p.getUUID())) return;
        LifeLink link=activeLink(p);
        if(link==null) return;
        ServerPlayer owner=link.getPlayer(),other=link.partner();
        ServerPlayer target=p==owner?other:owner;
        // Share only effective healing, never generate a recursive heal loop.
        float effective=Math.min(amount,Math.max(0,p.getMaxHealth()-p.getHealth()));
        if(effective>0) healWithoutShare(target,effective*0.25f);
    }
    public static float modifyDamage(LivingEntity victim,DamageSource source,float amount) {
        if(!(victim instanceof ServerPlayer p) || amount<=0 || source.is(DamageTypes.FELL_OUT_OF_WORLD)
                || source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.OUTSIDE_BORDER)) return amount;
        LifeLink link=activeLink(p);
        if(link==null) return amount;
        // 10% incoming reduction, applied once even if another power is also present.
        float reduced=amount*0.9f;
        long now=System.currentTimeMillis();
        // One shared guard charge. Never promise death prevention against arbitrary damage.
        if(now>=link.nextEmergency && p.getHealth()<=6 && reduced>=2) {
            link.nextEmergency=now+millis(WildLifeConfig.get().SUPERPOWER_LIFE_LINK_GUARD_COOLDOWN.get());
            reduced=Math.max(0,reduced-4);
            p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,100,0));
            ServerPlayer owner=link.getPlayer(),other=link.partner();
            ServerPlayer ally=p==owner?other:owner;
            ally.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,100,0));
            message(p,"Life Link guard activated!");
            message(ally,"Life Link guard protected your partner!");
            if(source.getEntity() instanceof LivingEntity attacker && !(attacker instanceof ServerPlayer)
                    && attacker!=owner && attacker!=other) {
                attacker.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,40,2));
            }
        }
        return reduced;
    }
    @Override public void deactivate() {
        ServerPlayer owner=getPlayer(),other=partner();
        if(owner!=null) LINKS.remove(owner.getUUID(),this);
        else LINKS.values().removeIf(link->link==this);
        if(partnerId!=null && other!=null) message(other,"Your Life Link has ended.");
        partnerId=null; partnerName=null; dashUntil=0; dashPlayer=null; wasConnected=false; wasHugging=false;
        super.deactivate();
    }
    private static long seconds(long end,long now) { return Math.max(0,(end-now+999)/1000); }
    private static void message(ServerPlayer p,String text) { PlayerUtils.displayMessageToPlayer(p,Component.literal(text),40); }
}
