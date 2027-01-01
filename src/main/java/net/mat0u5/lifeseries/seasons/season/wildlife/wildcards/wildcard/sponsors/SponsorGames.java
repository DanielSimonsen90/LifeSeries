package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.sponsors;

import net.mat0u5.lifeseries.seasons.twist.TwistIds;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.InBetweenManager;
import net.mat0u5.lifeseries.seasons.twist.Twist;
import net.mat0u5.lifeseries.seasons.twist.TwistActivationContext;
import net.mat0u5.lifeseries.utils.other.TaskScheduler;
import net.mat0u5.lifeseries.seasons.season.wildlife.WildLifeConfig;
import net.mat0u5.lifeseries.seasons.season.limitedlife.LimitedLifeLivesManager;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.*;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.mat0u5.matlib.utils.world.LevelUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
//? if >= 1.20.5 {
import net.minecraft.network.chat.ComponentSerialization;
//?}
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import java.util.*;

import static net.mat0u5.matlib.MatLib.server;

public final class SponsorGames extends Wildcard {
    public static final String CUSTOM_ID = TwistIds.SPONSOR_GAMES;
    private static final Gson GSON = new Gson();
    private TwistActivationContext customContext;
    private boolean custom;
    private final Map<UUID, DropState> pending = new LinkedHashMap<>();
    private static final String TAG="lifeseries_sponsor_package";
    private static final Map<UUID,Package> packages=new HashMap<>();
    private static final int HAZARD_MEMORY_TICKS=20*300;
    private final Map<UUID,Long> hazardAt=new HashMap<>();
    private final Map<UUID,Long> recipientReadyAt=new HashMap<>();
    private long sessionTicks;
    private final Random random=new Random();
    private SponsorConfig config;
    private int nextDrop;
    private static MinecraftServer lastServer;
    private static final class Package {
        final SponsorGames owner;
        final ArmorStand entity;
        final UUID recipient;
        final Component title;
        final BlockPos landing;
        final SimpleContainer inventory=new SimpleContainer(27);
        final int exclusiveTicks, lifetimeTicks;
        final boolean publicAccess;
        int age,landedAge=-1;
        Package(SponsorGames owner, ArmorStand entity,UUID recipient,Component title,BlockPos landing,List<ItemStack> items,int exclusiveTicks,int lifetimeTicks,boolean publicAccess) {
            this.owner=owner;this.entity=entity;this.recipient=recipient;this.title=title;this.landing=landing;
            this.exclusiveTicks=exclusiveTicks;this.lifetimeTicks=lifetimeTicks;this.publicAccess=publicAccess;
            for(int i=0;i<items.size();i++) inventory.setItem(i,items.get(i));
        }
        boolean canOpen(ServerPlayer p) {
            return owner.canAdvance() && landedAge>=0 && age-landedAge<lifetimeTicks && eligible(p) &&
                (recipient.equals(p.getUUID()) || (publicAccess && age-landedAge>=exclusiveTicks));
        }
    }
    @Override public Wildcards getType(){return Wildcards.SPONSOR_GAMES;}
    public static void ensureDefaults(){SponsorConfig.ensureDefaults();}
    @Override public void activate(){
        resetProgress();
        loadConfig();
        schedule();
        super.activate();
    }

    private void resetProgress() {
        hazardAt.clear();
        recipientReadyAt.clear();
        sessionTicks = 0;
    }

    private void loadConfig() {
        try {config=SponsorConfig.load();}
        catch(Exception e){config=null;LifeSeries.LOGGER.error("Sponsor Games configuration invalid; drops disabled until next activation",e);
            PlayerUtils.broadcastMessageToAdmins(Component.literal("Sponsor Games config invalid; see server log."));}
    }

    @Override public void deactivate(){
        clearOwnedPackages();
        SponsorMemory.save();
        resetProgress();
        config = null;
        super.deactivate();
    }

    private boolean canAdvance() {
        return !custom || customContext != null && customContext.valid() && customContext.clock().running();
    }

    public static boolean supportsCustomBinding() {
        //? if >= 1.20.5 {
        return true;
        //?} else {
        /*return false;
        *///?}
    }

    public static Twist customBinding() {
        var games = new SponsorGames();
        games.custom = true;
        return new Twist() {
            private Progress saved;

            @Override public String id() { return CUSTOM_ID; }

            @Override public void activate(TwistActivationContext context) {
                games.customContext = context;
                games.loadConfig();
                if (saved == null) {
                    games.resetProgress();
                    games.schedule();
                } else {
                    games.recover(saved);
                    saved = null;
                }
                context.own(() -> {
                    games.customContext = null;
                    packages.values().stream().filter(drop -> drop.owner == games).forEach(SponsorGames::closeMenus);
                    TaskScheduler.schedulePriorityTask(1, () -> {
                        if (games.customContext == null) {
                            games.clearOwnedPackages();
                            SponsorMemory.save();
                            games.pending.clear();
                        }
                    });
                });
            }

            @Override public void onSessionTick() {
                games.reattachPackages();
                games.tickSessionOn();
            }

            @Override public void pause() {
                packages.values().stream().filter(drop -> drop.owner == games).forEach(SponsorGames::closeMenus);
            }

            @Override public String saveState() { return GSON.toJson(games.checkpoint()); }
            @Override public void restoreState(String state) { saved = GSON.fromJson(state, Progress.class); }
        };
    }
    private void schedule(){
        var c=WildLifeConfig.get();
        int min=Math.max(1,Math.min(3600,c.SPONSOR_MIN_INTERVAL.get()));
        int max=Math.max(min,Math.min(3600,c.SPONSOR_MAX_INTERVAL.get()));
        nextDrop=20*(min+random.nextInt(max-min+1));
    }
    private static boolean eligible(ServerPlayer p){
        Integer lives=((IPlayer)p).ls$getLives();
        return p.isAlive() && !p.isSpectator() && !p.isCreative() && !((IPlayer)p).ls$isWatcher() && lives!=null && lives>0;
    }
    @Override public void tickSessionOn(){
        sessionTicks++;
        rememberHazards();
        if(config==null || --nextDrop>0) return;
        List<ServerPlayer> living=PlayerUtils.getAllPlayers().stream().filter(SponsorGames::eligible).toList();
        List<ServerPlayer> present=living.stream().filter(p -> !InBetweenManager.isInInBetween(p)).toList();
        // A due drop is held, not skipped, while every living player is in the In-Between.
        if(present.isEmpty() && !living.isEmpty()) return;
        schedule();
        List<ServerPlayer> players=present.stream()
            .filter(p -> sessionTicks>=recipientReadyAt.getOrDefault(p.getUUID(),0L)).toList();
        if(players.isEmpty()) return;
        ServerPlayer p=players.get(random.nextInt(players.size()));
        PlayerMemory memory=SponsorMemory.of(p.getUUID());
        Map<String,Integer> counts=memory.beliefs;
        var known=config.sponsors.stream().filter(s -> counts.containsKey(s.slug())).toList();
        double loyalty=Math.max(0,Math.min(1,WildLifeConfig.get().SPONSOR_LOYALTY.get()));
        var pool=!known.isEmpty() && random.nextDouble()<loyalty?known:config.sponsors;
        var sponsor=pool.get(random.nextInt(pool.size()));
        int count=counts.getOrDefault(sponsor.slug(),0);
        var tier=config.tiers.get(Math.min(count,config.tiers.size()-1));
        var settings=WildLifeConfig.get();
        long elapsed = custom ? customContext.clock().elapsedTicks() : LifeSeries.currentSession.getPassedTime().getTicks();
        long mid=20L*Math.max(0,settings.SPONSOR_MID_GAME.get());
        long late=Math.max(mid,20L*Math.max(0,settings.SPONSOR_LATE_GAME.get()));
        int phase=net.mat0u5.lifeseries.garden.GardenEventService.finale() || elapsed>=late ? 2 : elapsed>=mid ? 1 : 0;
        // Belief still controls package size and title; the shared game clock
        // controls the minimum quality of the candidate reward pool.
        var rewardTier=config.tiers.get(Math.min(Math.max(count,phase),config.tiers.size()-1));
        int score = ((IPlayer)p).ls$getLives();
        int rewardLives = custom && LifeSeries.livesManager instanceof LimitedLifeLivesManager
                ? LimitedLifeLivesManager.getEquivalentLives(score) : score;
        boolean recentHazard=hazardAt.containsKey(p.getUUID()) && sessionTicks-hazardAt.get(p.getUUID())<=HAZARD_MEMORY_TICKS;
        var rewards=SponsorRewards.generate(new SponsorRequest(
                config,
                sponsor,
                tier,
                rewardTier,
                p,
                PlayerState.capture(p,memory,recentHazard),
                random,
                rewardLives,
                phase,
                settings.SPONSOR_THEMED.get()
        ));
        if(rewards.isEmpty()) return;
        if(deliver(p,sponsor,tier,rewards)) {
            counts.put(sponsor.slug(),Math.min(count+1,config.tiers.size()));
            for(ItemStack reward:rewards) {
                var armor=SponsorRewards.armorGift(reward);
                if(armor!=null) memory.armor.put(armor.slot(),armor);
                var tool=SponsorRewards.toolGift(reward);
                if(tool!=null) memory.tools.put(tool.kind(),tool);
            }
            SponsorMemory.markDirty();
            SponsorMemory.save();
            recipientReadyAt.put(p.getUUID(),sessionTicks+20L*Math.max(600,WildLifeConfig.get().SPONSOR_RECIPIENT_COOLDOWN.get()));
        }
    }
    private Progress checkpoint() {
        var drops = new LinkedHashMap<>(pending);
        packages.forEach((id, drop) -> {
            if (drop.owner == this) drops.put(id, snapshot(drop));
        });
        return new Progress(sessionTicks, nextDrop, recipientReadyAt, drops);
    }

    private void recover(Progress data) {
        resetProgress();
        sessionTicks = data.sessionTicks();
        nextDrop = data.nextDrop();
        recipientReadyAt.putAll(data.recipientReadyAt());
        pending.clear();
        data.drops().forEach((id, saved) -> {
            var existing = packages.get(id);
            if (existing == null || existing.owner != this) pending.put(id, saved);
        });
    }

    private static DropState snapshot(Package drop) {
        //? if >= 1.20.5 {
        var ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        var items = new LinkedHashMap<Integer, JsonElement>();
        for (int slot = 0; slot < drop.inventory.getContainerSize(); slot++) {
            var stack = drop.inventory.getItem(slot);
            if (!stack.isEmpty()) items.put(slot, ItemStack.CODEC.encodeStart(ops, stack).getOrThrow());
        }
        return new DropState(drop.entity.level().dimension().toString(), drop.landing.getX(),
                drop.landing.getY(), drop.landing.getZ(), drop.entity.getY(), drop.recipient,
                ComponentSerialization.CODEC.encodeStart(ops, drop.title).getOrThrow(),
                items, drop.exclusiveTicks, drop.lifetimeTicks, drop.publicAccess, drop.age, drop.landedAge);
        //?} else {
        /*throw new IllegalStateException("Custom Life Sponsor Games requires Minecraft 1.20.5 or newer");
        *///?}
    }

    private void reattachPackages() {
        //? if >= 1.20.5 {
        if (server == null || pending.isEmpty()) return;
        var ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        for (Iterator<DropState> it = pending.values().iterator(); it.hasNext();) {
            DropState state = it.next();
            ServerLevel world = null;
            for (ServerLevel level : server.getAllLevels()) {
                if (level.dimension().toString().equals(state.level())) {
                    world = level;
                    break;
                }
            }
            if (world == null) continue;
            var landing = new BlockPos(state.x(), state.y(), state.z());
            var entityPos = BlockPos.containing(state.x(), state.entityY(), state.z());
            if (!world.hasChunkAt(entityPos)) continue;
            var title = ComponentSerialization.CODEC.parse(ops, state.title()).getOrThrow();
            var items = new LinkedHashMap<Integer, ItemStack>();
            state.items().forEach((slot, stack) -> items.put(slot, ItemStack.CODEC.parse(ops, stack).getOrThrow()));
            ArmorStand stand = createStand(world, entityPos, title);
            if (stand == null) continue;
            stand.setPos(landing.getX() + .5, state.entityY(), landing.getZ() + .5);
            Package drop = new Package(this, stand, state.recipient(), title, landing, List.of(),
                    state.exclusiveTicks(), state.lifetimeTicks(), state.publicAccess());
            items.forEach(drop.inventory::setItem);
            drop.age = state.age();
            drop.landedAge = state.landedAge();
            packages.put(stand.getUUID(), drop);
            it.remove();
        }
        //?}
    }

    private record DropState(String level, int x, int y, int z, double entityY, UUID recipient,
                             JsonElement title, Map<Integer, JsonElement> items, int exclusiveTicks,
                             int lifetimeTicks, boolean publicAccess, int age, int landedAge) {}

    private record Progress(long sessionTicks, int nextDrop,
                            Map<UUID, Long> recipientReadyAt, Map<UUID, DropState> drops) {}

    private void rememberHazards(){
        for(ServerPlayer p:PlayerUtils.getAllPlayers()){
            DamageSource damage=p.getLastDamageSource();
            if(damage!=null && (damage.is(DamageTypeTags.IS_FIRE) || damage.is(DamageTypeTags.IS_FALL))) hazardAt.put(p.getUUID(),sessionTicks);
        }
    }
    private boolean deliver(ServerPlayer p,SponsorConfig.Sponsor sponsor,SponsorConfig.Tier tier,List<ItemStack> rewards){
        ServerLevel level=((IPlayer)p).ls$getServerLevel();
        BlockPos landing=null;
        int height=0;
        // Search near the player, with a solid landing surface and an unobstructed descent.
        // Never load chunks or replace terrain to make a drop.
        for(int attempt=0;attempt<48 && landing==null;attempt++){
            int dx=random.nextInt(13)-6,dz=random.nextInt(13)-6;
            for(int dy=3;dy>=-4;dy--){
                BlockPos pos=p.blockPosition().offset(dx,dy,dz);
                if(!level.hasChunkAt(pos)||!level.getWorldBorder().isWithinBounds(pos)) continue;
                if(!level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),net.minecraft.core.Direction.UP))continue;
                int clearance=0;
                for(int y=0;y<26;y++){
                    BlockPos cell=pos.above(y);
                    if(level.isOutsideBuildHeight(cell)||!level.getBlockState(cell).isAir())break;
                    clearance++;
                }
                if(clearance<8)continue;
                if(packages.values().stream().anyMatch(drop -> drop.entity.level()==level && drop.landing.equals(pos)))continue;
                landing=pos;height=clearance-3;break;
            }
        }
        if(landing==null) return false;
        Component title=Component.literal(sponsor.name()+" → "+p.getScoreboardName()+" | "+tier.name())
            .withStyle(style -> style.withColor(Integer.parseInt(tier.color().substring(1),16)));
        ArmorStand stand = createStand(level, landing.above(height), title);
        if (stand == null) return false;
        stand.setPos(landing.getX()+.5,landing.getY()+height,landing.getZ()+.5);
        var c=WildLifeConfig.get();
        int lifetime=Math.max(1,Math.min(3600,c.SPONSOR_LIFETIME.get()))*20;
        int exclusive=Math.min(lifetime,Math.max(0,Math.min(3600,c.SPONSOR_EXCLUSIVE.get()))*20);
        Package drop=new Package(this, stand,p.getUUID(),title,landing,rewards,exclusive,lifetime,c.SPONSOR_PUBLIC.get());
        packages.put(stand.getUUID(),drop);
        // Sound only: no lightning entity, damage, fire or screen flash.
        level.playSound(null,landing.getX()+.5,landing.getY(),landing.getZ()+.5,SoundEvents.LIGHTNING_BOLT_THUNDER,SoundSource.WEATHER,1f,1f);
        p.sendSystemMessage(Component.literal(sponsor.name()+" believes in you! Tier "+tier.tier()+" — "+tier.name()+" package incoming at "+landing.getX()+", "+landing.getY()+", "+landing.getZ()+"."));
        return true;
    }
    private static ArmorStand createStand(ServerLevel level, BlockPos position, Component title) {
        ArmorStand stand = LevelUtils.spawnEntity(EntityTypes.ARMOR_STAND, level, position);
        if (stand == null) return null;
        stand.addTag(TAG);
        stand.setInvisible(true);
        stand.setNoGravity(true);
        //? if <= 26.2 {
        /*stand.setInvulnerable(true);
        *///?} else {
        stand.setPermanentlyInvulnerable(true);
        //?}
        stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CHEST));
        stand.setCustomName(title);
        stand.setCustomNameVisible(true);
        return stand;
    }

    public static boolean isPackage(Entity entity) {
        //? if <= 1.21.11 {
        /*return entity.getTags().contains(TAG);
        *///?} else {
        return entity.entityTags().contains(TAG);
        //?}
    }
    public static InteractionResult interact(ServerPlayer player,Entity entity){
        if(!isPackage(entity)) return InteractionResult.PASS;
        Package drop=packages.get(entity.getUUID());
        if(drop==null || !drop.canOpen(player)){
            PlayerUtils.displayMessageToPlayer(player,Component.literal(drop!=null && drop.landedAge<0?"Wait for the package to land.":"This sponsor package is protected."),40);
            return InteractionResult.FAIL;
        }
        player.openMenu(new SimpleMenuProvider((id,inventory,p)->ChestMenu.threeRows(id,inventory,drop.inventory),drop.title));
        return InteractionResult.SUCCESS;
    }
    public static void serverTick(MinecraftServer s){
        if(lastServer!=s){packages.clear();lastServer=s;}
        if(s.getTickCount()%1200==0) SponsorMemory.save();
        for(Iterator<Package> it=packages.values().iterator();it.hasNext();){
            Package drop=it.next();
            ArmorStand entity=drop.entity;
            if (!drop.owner.canAdvance()) continue;
            if (drop.owner.custom && entity.level() instanceof ServerLevel level && !level.hasChunkAt(drop.landing)) {
                drop.owner.pending.put(entity.getUUID(), snapshot(drop));
                remove(drop);
                it.remove();
                continue;
            }
            if(entity.isRemoved() || !(entity.level() instanceof ServerLevel level) || !level.hasChunkAt(drop.landing)){
                remove(drop);it.remove();continue;
            }
            drop.age++;
            if(drop.landedAge<0){
                double y=Math.max(drop.landing.getY()-1.15,entity.getY()-.14);
                entity.setPos(entity.getX(),y,entity.getZ());
                if(y<=drop.landing.getY()-1.15){
                    drop.landedAge=drop.age;
                    entity.setCustomName(drop.title);
                    level.playSound(null,entity.getX(),entity.getY()+1.5,entity.getZ(),SoundEvents.ENDER_CHEST_OPEN,SoundSource.BLOCKS,1f,1f);
                } else if(drop.age%3==0) parachute(level,entity);
            } else if(drop.age-drop.landedAge>=drop.lifetimeTicks || drop.inventory.isEmpty()){
                remove(drop);it.remove();
            }
        }
        if(s.getTickCount()%100==0) for(ServerLevel level:s.getAllLevels()){
            List<Entity> stale=new ArrayList<>();
            for(Entity entity:level.getAllEntities()) if(isPackage(entity)&&!packages.containsKey(entity.getUUID())) stale.add(entity);
            stale.forEach(Entity::discard);
        }
    }
    private static void parachute(ServerLevel level,ArmorStand entity){
        double x=entity.getX(),y=entity.getY()+3.6,z=entity.getZ();
        // Canopy dome, rim, and four suspension lines attached to the chest.
        for(int i=0;i<16;i++){
            double angle=2*Math.PI*i/16;
            for(int ring=1;ring<=3;ring++){
                double r=ring*.55;
                level.sendParticles(ParticleTypes.CLOUD,x+Math.cos(angle)*r,y+(.65*(1-r/1.65)),z+Math.sin(angle)*r,1,0,0,0,0);
            }
        }
        for(int i=0;i<4;i++){
            double angle=Math.PI*i/2;
            for(int j=1;j<=4;j++){
                double t=j/5.0;
                level.sendParticles(ParticleTypes.END_ROD,x+Math.cos(angle)*1.65*t,y-1.6*(1-t),z+Math.sin(angle)*1.65*t,1,0,0,0,0);
            }
        }
    }
    private static void closeMenus(Package drop) {
        if(server!=null) for(ServerPlayer p:PlayerUtils.getAllPlayers()){
            if(p.containerMenu instanceof ChestMenu menu && menu.getContainer()==drop.inventory) p.closeContainer();
        }
    }

    private static void remove(Package drop) {
        closeMenus(drop);
        drop.inventory.clearContent();
        drop.entity.discard();
    }

    private void clearOwnedPackages() {
        packages.values().removeIf(drop -> {
            if (drop.owner != this) return false;
            remove(drop);
            return true;
        });
    }

    private static void clearPackages(){packages.values().forEach(SponsorGames::remove);packages.clear();}
    public static void serverStop(MinecraftServer s){clearPackages();SponsorMemory.unload();lastServer=null;}
}
