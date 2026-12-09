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
    private List<ItemStack> loot = List.of();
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
                    // The mystery chest is virtual; clear any externally inserted contents.
                    if (l.getBlockEntity(c.pos()) instanceof net.minecraft.world.Container container) container.clearContent();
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
        // Nine-block footprint, tapered seven-block-high shell. The existing
        // terrain is the floor; no terrain excavation or replacement.
        Map<BlockPos,Integer> plan = new LinkedHashMap<>();
        int[] radii = {4,4,4,4,3,2,1};
        for (int y=0;y<radii.length;y++) {
            int r=radii[y];
            for (int x=-r;x<=r;x++) for (int z=-r;z<=r;z++) {
                double d=x*x+z*z;
                if (d>r*r+0.3) continue;
                boolean rim = d>(r-1)*(r-1) || y==radii.length-1;
                // South entrance, 3 blocks wide and 2 high.
                if (rim && !(y<2 && z>=2 && Math.abs(x)<=1))
                    plan.put(origin.offset(x,y,z), y==1||y==3 ? PINK : CREAM);
            }
        }
        // Close the stepped roof transitions so the sanctuary is not open above.
        for(int y=4;y<7;y++) {
            int r=radii[y], previous=radii[y-1];
            for(int x=-previous;x<=previous;x++) for(int z=-previous;z<=previous;z++) {
                int d=x*x+z*z;
                if(d<=previous*previous && d>r*r) plan.put(origin.offset(x,y,z),CREAM);
            }
        }
        BlockPos prize = origin.offset(0,0,-2);
        plan.put(prize,CHEST);
        plan.put(origin.offset(-2,0,0),LIGHT);
        plan.put(origin.offset(2,0,0),LIGHT);
        // Flat, clear footprint. Reject trees, grass, other structures and occupied shell cells.
        for(int x=-4;x<=4;x++) for(int z=-4;z<=4;z++) {
            if(x*x+z*z>16) continue;
            BlockPos floor=origin.offset(x,-1,z);
            if(!l.hasChunkAt(floor) || !l.getBlockState(floor).isFaceSturdy(l,floor,Direction.UP)
                || !l.getFluidState(floor).isEmpty()) { message(p,"Egguh needs a flat 9-block clearing."); return false; }
            for(int y=0;y<4;y++) {
                BlockPos pos=origin.offset(x,y,z);
                if(!l.hasChunkAt(pos) || !l.getBlockState(pos).isAir() || !l.getWorldBorder().isWithinBounds(pos)) {
                    message(p,"Egguh needs clear space."); return false;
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
            if(!l.setBlock(cell.pos(),state(cell.palette()),3)) { deactivate(); message(p,"Egguh placement failed."); return false; }
        }
        claimed=false; rollLoot(p);
        expiresAt=System.currentTimeMillis()+millis(WildLifeConfig.get().SUPERPOWER_EGGUH_DURATION.get());
        nextHeal=nextFeedback=0;
        active=true; triggerActivated();
        message(p,"Egguh! Right-click the mystery chest to claim its gift.");
        return true;
    }
    private void rollLoot(ServerPlayer p) {
        int roll=p.getRandom().nextInt(100);
        List<ItemStack> items=new ArrayList<>();
        if(roll<55) { rarity="Common"; items.add(new ItemStack(Items.BREAD,8)); items.add(new ItemStack(Items.TORCH,16)); }
        else if(roll<85) { rarity="Uncommon"; items.add(new ItemStack(Items.GOLDEN_CARROT,4)); items.add(new ItemStack(Items.IRON_INGOT,3)); }
        else if(roll<98) { rarity="Rare"; items.add(new ItemStack(Items.GOLDEN_APPLE,1)); items.add(new ItemStack(Items.ARROW,16)); }
        else { rarity="Very rare"; items.add(new ItemStack(Items.DIAMOND,2)); items.add(new ItemStack(Items.GOLDEN_CARROT,6)); }
        loot=items;
    }
    public static boolean protectedBlock(ServerLevel l, BlockPos pos) {
        return JOURNAL.stream().anyMatch(c -> c.dimension().equals(dim(l)) && c.pos().equals(pos));
    }
    public static InteractionResult useBlock(ServerPlayer p, ServerLevel l, BlockPos pos) {
        if(!protectedBlock(l,pos)) return InteractionResult.PASS;
        for(Egguh egg:SHELTERS.values()) {
            if(egg.level!=l || !pos.equals(egg.chest)) continue;
            if(egg.claimed) { message(p,"The mystery chest is empty."); return InteractionResult.FAIL; }
            // Any guest may claim; there is one shared gift, not one per player.
            if(!egg.inside(p)) return InteractionResult.FAIL;
            egg.claimed=true;
            for(ItemStack item:egg.loot) {
                ItemStack copy=item.copy();
                p.getInventory().add(copy);
                if(copy.isEmpty()) continue;
                //? if <= 1.21 {
                /*p.spawnAtLocation(copy);
                *///?} else
                p.spawnAtLocation((ServerLevel) p.level(), copy);
            }
            egg.loot=List.of();
            message(p,"Egguh gift: "+egg.rarity+"!");
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.FAIL;
    }
    private boolean inside(LivingEntity e) {
        if(center==null || e.level()!=level) return false;
        double x=e.getX()-(center.getX()+0.5),z=e.getZ()-(center.getZ()+0.5);
        double y=e.getY()-center.getY();
        return x*x+z*z<=9 && y>=0 && y<4;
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
            PlayerUtils.displayMessageToPlayer(p,Component.literal("Egguh! | "+Math.max(0,(expiresAt-now+999)/1000)+"s | "+(claimed?"Gift claimed":"Mystery gift ready")),15);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER,center.getX()+0.5,center.getY()+1,center.getZ()+0.5,5,1.5,0.5,1.5,0.01);
        }
    }
    @Override public void deactivate() {
        if(center!=null) {
            if(owner!=null) SHELTERS.remove(owner.getUUID(),this);
            ACTIVE.removeAll(cells); cells.clear();
            center=null; chest=null; level=null; owner=null; loot=List.of();
            cleanup(server);
            cooldown(getCooldownMillis());
            if(getPlayer()!=null) { sendCooldownPacket(); sendShowCooldownPacket(); }
        }
        super.deactivate();
    }
    private static void message(ServerPlayer p,String text) { PlayerUtils.displayMessageToPlayer(p,Component.literal(text),60); }
}
