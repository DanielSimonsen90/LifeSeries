package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower;

import net.mat0u5.lifeseries.seasons.season.wildlife.WildLifeConfig;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.*;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.nio.file.*;
import java.io.IOException;
import java.util.*;

import static net.mat0u5.matlib.MatLib.server;

public class Egguh extends Superpower {
    // All generated blocks replace air only. Persist a write-ahead cleanup journal
    // so an interrupted session can remove the egg when its chunks next load.
    private record Cell(String dimension, BlockPos pos, int palette, int air) {}
    private static final List<Cell> JOURNAL = new ArrayList<>();
    private static final Set<Cell> ACTIVE = new HashSet<>();
    private static final Map<UUID, Egguh> SHELTERS = new HashMap<>();
    private static MinecraftServer journalServer;
    private static boolean journalReady;
    private static int cleanupTicks;
    private static final int CREAM = 0, PINK = 1, LIGHT = 2, CHEST = 3, FLOOR = 4;
    private ServerLevel level;
    private BlockPos center, chest;
    private final List<Cell> cells = new ArrayList<>();
    private ServerPlayer owner;
    private long expiresAt, nextFeedback, nextHeal;
    private boolean claimed;
    private String rarity;

    public Egguh(ServerPlayer player) { super(player); }
    @Override public Superpowers getSuperpower() { return Superpowers.EGGUH; }
    private static int millis(int seconds) { return (int)Math.min(Integer.MAX_VALUE, Math.max(1L, seconds)*1000L); }
    @Override public int getCooldownMillis() { return millis(WildLifeConfig.get().SUPERPOWER_COOLDOWN_EGGUH.get()); }
    private boolean eligible(ServerPlayer p) {
        return p != null && p.isAlive() && !p.isSpectator() && ((IPlayer)p).ls$isAlive() && !((IPlayer)p).ls$isWatcher()
            && !(Mimicry.DISABLE_OTHER_POWER.get() && System.currentTimeMillis() < stolenUntil);
    }
    private static String dim(ServerLevel level) { return level.dimension().toString(); }
    private static BlockState state(int palette) {
        return switch(palette) {
            //? if <= 26.1 {
            /*case CREAM -> Blocks.WHITE_TERRACOTTA.defaultBlockState();
            case PINK -> Blocks.PINK_TERRACOTTA.defaultBlockState();
            *///?} else {
            case CREAM -> Blocks.DYED_TERRACOTTA.white().defaultBlockState();
            case PINK -> Blocks.DYED_TERRACOTTA.pink().defaultBlockState();
            //?}
            case LIGHT -> Blocks.SEA_LANTERN.defaultBlockState();
            case CHEST -> Blocks.CHEST.defaultBlockState();
            //? if <= 26.1 {
            /*case FLOOR -> Blocks.PINK_WOOL.defaultBlockState();
            *///?} else {
            case FLOOR -> Blocks.WOOL.pink().defaultBlockState();
            //?}
            default -> throw new IllegalArgumentException("Invalid egg palette");
        };
    }
    private static BlockState original(int air) {
        return air == 1 ? Blocks.CAVE_AIR.defaultBlockState() : air == 2 ? Blocks.VOID_AIR.defaultBlockState() : Blocks.AIR.defaultBlockState();
    }
    private static Path file(MinecraftServer s) {
        return s.getWorldPath(LevelResource.ROOT).resolve("lifeseries").resolve("egguh-cleanup.tsv");
    }
    private static boolean initialize(MinecraftServer s) {
        if (journalServer == s) return journalReady;
        journalServer = s;
        JOURNAL.clear(); ACTIVE.clear(); SHELTERS.clear();
        try {
            if (Files.exists(file(s))) {
                for (String line : Files.readAllLines(file(s))) {
                    String[] a = line.split("\\t");
                    if (a.length != 6) throw new IOException("Malformed Egguh journal");
                    int palette = Integer.parseInt(a[4]), air = Integer.parseInt(a[5]);
                    if (palette < 0 || palette > FLOOR || air < 0 || air > 2) throw new IOException("Invalid Egguh journal");
                    JOURNAL.add(new Cell(a[0], new BlockPos(Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3])), palette, air));
                }
            }
            journalReady = true;
        } catch (Exception e) {
            journalReady = false;
            net.mat0u5.lifeseries.LifeSeries.LOGGER.warn("Egguh cleanup journal unavailable; refusing new structures", e);
        }
        return journalReady;
    }
    private static boolean save(MinecraftServer s) {
        try {
            Path path = file(s);
            Files.createDirectories(path.getParent());
            Path tmp = Files.createTempFile(path.getParent(), "egguh-", ".tmp");
            try {
                Files.write(tmp, JOURNAL.stream().map(c -> c.dimension()+"\t"+c.pos().getX()+"\t"+c.pos().getY()+"\t"+c.pos().getZ()+"\t"+c.palette()+"\t"+c.air()).toList());
                try { Files.move(tmp,path,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE); }
                catch (AtomicMoveNotSupportedException e) { Files.move(tmp,path,StandardCopyOption.REPLACE_EXISTING); }
            } finally { Files.deleteIfExists(tmp); }
            return true;
        } catch (IOException e) {
            net.mat0u5.lifeseries.LifeSeries.LOGGER.warn("Could not save Egguh cleanup journal", e);
            return false;
        }
    }
    public static void cleanup(MinecraftServer s) {
        if (!initialize(s)) return;
        boolean changed = false;
        for (Iterator<Cell> it = JOURNAL.iterator(); it.hasNext();) {
            Cell c = it.next();
            if (ACTIVE.contains(c)) continue;
            for (ServerLevel l : s.getAllLevels()) {
                if (!dim(l).equals(c.dimension()) || !l.hasChunkAt(c.pos())) continue;
                // Do not remove a replacement block placed by someone else.
                if (l.getBlockState(c.pos()).is(state(c.palette()).getBlock())) {
                    // Close menus first; never delete items that guests have deposited.
                    if (c.palette()==CHEST && l.getBlockEntity(c.pos()) instanceof net.minecraft.world.Container container) {
                        for(ServerPlayer guest:l.players()) {
                            if(guest.containerMenu!=guest.inventoryMenu && guest.distanceToSqr(c.pos().getX()+0.5,c.pos().getY()+0.5,c.pos().getZ()+0.5)<64) guest.closeContainer();
                        }
                        // Drop all remaining items normally when the chest is removed.
                    }
                    l.setBlock(c.pos(), original(c.air()), 3);
                }
                it.remove(); changed = true; break;
            }
        }
        if (changed) save(s);
    }
    public static void serverTick(MinecraftServer s) {
        if (++cleanupTicks >= 20) { cleanupTicks = 0; cleanup(s); }
    }
    public static void serverStop(MinecraftServer s) {
        if (journalServer != s) return;
        ACTIVE.clear();
        cleanup(s);
        SHELTERS.clear();
        journalServer = null;
    }
    @Override public KeyPressResult onKeyPressed() {
        ServerPlayer p = getPlayer();
        if (!eligible(p)) return KeyPressResult.DEAD;
        tick();
        if (center != null) {
            if (p.isShiftKeyDown()) { deactivate(); return KeyPressResult.DEACTIVATED; }
            message(p, "Egguh is already open! Sneak + power to dismiss.");
            return KeyPressResult.ACTIVATED;
        }
        if (System.currentTimeMillis() < cooldown) { sendCooldownPacket(); return KeyPressResult.COOLDOWN; }
        return create(p) ? KeyPressResult.ACTIVATED : KeyPressResult.MISSING;
    }
    @Override public void activate() {
        ServerPlayer p = getPlayer();
        if (eligible(p) && center == null && System.currentTimeMillis() >= cooldown) create(p);
    }
    private boolean create(ServerPlayer p) {
        if (!p.onGround() || p.isPassenger() || !initialize(server)) { message(p,"Egguh needs solid ground and a working cleanup journal."); return false; }
        ServerLevel l = ((IPlayer)p).ls$getServerLevel();
        BlockPos origin = p.blockPosition();
        // Put the chest ahead of the caster and the entrance behind them.
        Direction front = p.getDirection().getOpposite();
        Direction lateral = front.getClockWise();
        // Rounded, asymmetric egg: wider below the midpoint, tapering to a crown.
        // Generate a solid voxel volume, then keep cells with an exposed face.
        Map<BlockPos,Integer> plan = new LinkedHashMap<>();
        Set<BlockPos> volume = new HashSet<>();
        for(int y=0;y<14;y++) for(int x=-5;x<=5;x++) for(int z=-5;z<=5;z++) {
            double t=(y-4.8)/8.2;
            double radius=5.25*(1-0.18*t);
            if((x*x+z*z)/(radius*radius)+t*t<=1) volume.add(origin.offset(x,y,z));
        }
        for(BlockPos pos:volume) {
            int dx=pos.getX()-origin.getX(), y=pos.getY()-origin.getY(), dz=pos.getZ()-origin.getZ();
            int x=dx*lateral.getStepX()+dz*lateral.getStepZ();
            int z=dx*front.getStepX()+dz*front.getStepZ();
            boolean shell=false;
            for(Direction side:Direction.values()) {
                if(y==0 && side==Direction.DOWN) continue;
                if(!volume.contains(pos.relative(side))) { shell=true; break; }
            }
            if(!shell) continue;
            // Arched entrance: wide base and narrower crown, cut through all front shell layers.
            if(z>0 && ((y<2 && Math.abs(x)<=1) || (y==2 && x==0))) continue;
            plan.put(pos, CREAM);
        }
        BlockPos prize=origin.relative(front.getOpposite(),2);
        plan.put(prize,CHEST);
        plan.put(origin.relative(lateral,2),LIGHT);
        plan.put(origin.relative(lateral.getOpposite(),2),LIGHT);
        // Keep all occupied and interior volume clear. Require solid support only
        // below the base, rather than a full rectangular clearing.
        for(BlockPos pos:volume) {
            if(!l.hasChunkAt(pos) || !l.getWorldBorder().isWithinBounds(pos) || !l.getBlockState(pos).isAir()) {
                message(p,"Egguh needs clear space."); return false;
            }
            if(pos.getY()==origin.getY()) {
                BlockPos floor=pos.below();
                if(!l.getBlockState(floor).isFaceSturdy(l,floor,Direction.UP) || !l.getFluidState(floor).isEmpty()) {
                    message(p,"Egguh needs a flat clearing."); return false;
                }
            }
        }
        List<Cell> proposed=new ArrayList<>();
        for(var e:plan.entrySet()) {
            BlockPos pos=e.getKey();
            if(!l.hasChunkAt(pos) || !l.getWorldBorder().isWithinBounds(pos) || !l.getBlockState(pos).isAir()
                || !l.getEntitiesOfClass(net.minecraft.world.entity.Entity.class,new AABB(pos), entity -> entity.isAlive()).isEmpty()
                || JOURNAL.stream().anyMatch(c -> c.dimension().equals(dim(l)) && c.pos().equals(pos))) {
                message(p,"Egguh placement obstructed."); return false;
            }
            BlockState old=l.getBlockState(pos);
            proposed.add(new Cell(dim(l),pos,e.getValue(),old.is(Blocks.CAVE_AIR)?1:old.is(Blocks.VOID_AIR)?2:0));
        }
        JOURNAL.addAll(proposed);
        if(!save(server)) { JOURNAL.removeAll(proposed); message(p,"Could not safely save Egguh."); return false; }
        ACTIVE.addAll(proposed);
        cells.addAll(proposed); level=l; center=origin; chest=prize; owner=p;
        SHELTERS.put(p.getUUID(),this);
        for(Cell cell:cells) {
            BlockState placed=state(cell.palette());
            if(cell.palette()==CHEST) placed=placed.setValue(net.minecraft.world.level.block.ChestBlock.FACING,front);
            if(!l.setBlock(cell.pos(),placed,3)) { deactivate(); message(p,"Egguh placement failed."); return false; }
        }
        claimed=false;
        if(!(l.getBlockEntity(prize) instanceof net.minecraft.world.Container container)) { deactivate(); message(p,"Mystery chest failed to generate."); return false; }
        rollLoot(p,container);
        expiresAt=System.currentTimeMillis()+millis(WildLifeConfig.get().SUPERPOWER_EGGUH_DURATION.get());
        nextHeal=nextFeedback=0;
        active=true; triggerActivated();
        message(p,"Egguh! Open the mystery chest to see your gift.");
        return true;
    }
    private void rollLoot(ServerPlayer p, net.minecraft.world.Container container) {
        int roll=p.getRandom().nextInt(100);
        List<ItemStack> items=new ArrayList<>();
        if(roll<55) { rarity="Common"; items.add(new ItemStack(Items.BREAD,8)); items.add(new ItemStack(Items.TORCH,16)); }
        else if(roll<85) { rarity="Uncommon"; items.add(new ItemStack(Items.GOLDEN_CARROT,4)); items.add(new ItemStack(Items.IRON_INGOT,3)); }
        else if(roll<98) { rarity="Rare"; items.add(new ItemStack(Items.GOLDEN_APPLE,1)); items.add(new ItemStack(Items.ARROW,16)); }
        else { rarity="Very rare"; items.add(new ItemStack(Items.DIAMOND,2)); items.add(new ItemStack(Items.GOLDEN_CARROT,6)); }
        for(int i=0;i<items.size();i++) container.setItem(i,items.get(i));
        container.setChanged();
    }
    public static boolean protectedBlock(ServerLevel l, BlockPos pos) {
        return JOURNAL.stream().anyMatch(c -> c.dimension().equals(dim(l)) && c.pos().equals(pos));
    }
    public static InteractionResult useBlock(ServerPlayer p, ServerLevel l, BlockPos pos) {
        if(!protectedBlock(l,pos)) return InteractionResult.PASS;
        for(Egguh egg:SHELTERS.values()) {
            if(egg.level!=l || !pos.equals(egg.chest)) continue;
            if(!egg.inside(p)) return InteractionResult.FAIL;
            // Let vanilla open the actual chest menu; the loot is rolled once at creation.
            return InteractionResult.PASS;
        }
        return InteractionResult.FAIL;
    }
    private boolean inside(LivingEntity e) {
        if(center==null || e.level()!=level) return false;
        double x=e.getX()-(center.getX()+0.5),z=e.getZ()-(center.getZ()+0.5);
        double y=e.getY()-center.getY();
        return x*x+z*z<=12.25 && y>=0 && y<5;
    }
    public static boolean sanctuaryDamage(LivingEntity victim, DamageSource source) {
        // Only combat damage is denied across the sanctuary boundary.
        // Fall, lava, suffocation and other environmental damage remain normal.
        if(!(source.getEntity() instanceof LivingEntity attacker)) return false;
        for(Egguh egg:SHELTERS.values()) {
            boolean a=egg.inside(attacker),v=egg.inside(victim);
            if((a && attacker instanceof ServerPlayer) || (v && victim instanceof ServerPlayer)) return true;
        }
        return false;
    }
    @Override public void tick() {
        if(center==null) return;
        ServerPlayer p=getPlayer();
        long now=System.currentTimeMillis();
        if(!eligible(p) || p!=owner || p.level()!=level || now>=expiresAt) { deactivate(); return; }
        if(now>=nextHeal) {
            nextHeal=now+2000;
            AABB area=new AABB(center).inflate(4,4,4);
            for(ServerPlayer guest:level.getEntitiesOfClass(ServerPlayer.class,area,e -> inside(e)&&e.isAlive()&&!e.isSpectator())) guest.heal(1);
        }
        if(now>=nextFeedback) {
            nextFeedback=now+500;
            if(level.getBlockEntity(chest) instanceof net.minecraft.world.Container container) claimed=container.isEmpty();
            PlayerUtils.displayMessageToPlayer(p,Component.literal("Egguh! | "+Math.max(0,(expiresAt-now+999)/1000)+"s | "+(claimed?"Gift claimed":"Mystery gift ready")),15);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER,center.getX()+0.5,center.getY()+1,center.getZ()+0.5,5,1.5,0.5,1.5,0.01);
        }
    }
    @Override public void deactivate() {
        if(center!=null) {
            if(owner!=null) SHELTERS.remove(owner.getUUID(),this);
            ACTIVE.removeAll(cells); cells.clear();
            center=null; chest=null; level=null; owner=null;
            cleanup(server);
            cooldown(getCooldownMillis());
            if(getPlayer()!=null) { sendCooldownPacket(); sendShowCooldownPacket(); }
        }
        super.deactivate();
    }
    private static void message(ServerPlayer p,String text) { PlayerUtils.displayMessageToPlayer(p,Component.literal(text),60); }
}
