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
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Item;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.mat0u5.lifeseries.utils.other.IdentifierHelper;
import net.minecraft.resources.Identifier;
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
    private long expiresAt, recoveryEndsAt, nextFeedback;
    private boolean lootWarning, generatedLoot;
    private String blessing = "";
    private long blessingEndsAt;
    private int customBlessing=-1, blessingRank;
    private ServerPlayer modifierPlayer;
    private final Set<net.minecraft.world.entity.ai.attributes.AttributeInstance> modifiedAttributes=new HashSet<>();
    private static final Identifier BLESSING_MODIFIER=IdentifierHelper.parse("lifeseries:egguh_blessing");
    //? if <= 1.20.3 {
    /*private net.minecraft.world.effect.MobEffect ownedEffectType;
    *///?} else {
    private net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> ownedEffectType;
    //?}
    private MobEffectInstance ownedEffect;
    private long announcedLoot;
    private String rarity;
    private final Set<UUID> approvedGuests = new HashSet<>();
    private final Set<UUID> deniedGuests = new HashSet<>();
    private final Map<UUID, UUID> pendingGuests = new HashMap<>();
    private final Map<UUID, Long> nextRequestAt = new HashMap<>();

    public Egguh(ServerPlayer player) { super(player); }
    @Override public Superpowers getSuperpower() { return Superpowers.EGGUH; }
    private static int millis(int seconds) { return (int)Math.min(Integer.MAX_VALUE, Math.max(1L, seconds)*1000L); }
    @Override public int getCooldownMillis() { return millis(WildLifeConfig.get().SUPERPOWER_COOLDOWN_EGGUH.get()); }
    private boolean eligible(ServerPlayer p) {
        return p != null && p.isAlive() && !p.isSpectator() && ((IPlayer)p).ls$isAlive() && !((IPlayer)p).ls$isWatcher()
            && !(Mimicry.DISABLE_OTHER_POWER.get() && SuperpowerCooldownService.now() < stolenUntil);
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
                    // Close menus first, then discard all unclaimed chest contents.
                    if (c.palette()==CHEST && l.getBlockEntity(c.pos()) instanceof net.minecraft.world.Container container) {
                        for(ServerPlayer guest:l.players()) {
                            if(guest.containerMenu!=guest.inventoryMenu && guest.distanceToSqr(c.pos().getX()+0.5,c.pos().getY()+0.5,c.pos().getZ()+0.5)<64) guest.closeContainer();
                        }
                        container.clearContent();
                        container.setChanged();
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
        if (SuperpowerCooldownService.now() < cooldown) { sendCooldownPacket(); return KeyPressResult.COOLDOWN; }
        if(p.isShiftKeyDown()) {
            if(!grantPortable(p)) return KeyPressResult.MISSING;
            return KeyPressResult.ACTIVATED;
        }
        return create(p) ? KeyPressResult.ACTIVATED : KeyPressResult.MISSING;
    }
    @Override public void activate() {
        ServerPlayer p = getPlayer();
        if (eligible(p) && center == null && SuperpowerCooldownService.now() >= cooldown) create(p);
    }
    private boolean grantPortable(ServerPlayer p) {
        boolean finale = net.mat0u5.lifeseries.garden.GardenEventService.finale();
        grantBlessing(p,true,false,finale);
        if(blessingEndsAt==0) { message(p,"No blessing available."); return false; }
        if(finale) p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE,200,0,false,false,true));
        cooldown(getCooldownMillis()); sendCooldownPacket(); sendShowCooldownPacket();
        triggerActivated(); message(p,"Portable blessing: "+blessing); return true;
    }
    private record Placement(ServerLevel level, BlockPos origin, Direction front, BlockPos prize, List<Cell> cells) {}
    private Placement planPlacement(ServerPlayer p, boolean explain) {
        if (!p.onGround() || p.isPassenger() || !initialize(server)) { if(explain) message(p,"Egguh needs solid ground and a working cleanup journal."); return null; }
        ServerLevel l = ((IPlayer)p).ls$getServerLevel();
        BlockPos origin = p.blockPosition();
        // Put the chest ahead of the caster and the entrance behind them.
        Direction front = p.getDirection().getOpposite();
        Direction lateral = front.getClockWise();
        // Rounded, asymmetric egg: wider below the midpoint, tapering to a crown.
        // Generate a solid voxel volume, then keep cells with an exposed face.
        Map<BlockPos,Integer> plan = new LinkedHashMap<>();
        Set<BlockPos> volume = new HashSet<>();
        for(int y=0;y<12;y++) for(int x=-4;x<=4;x++) for(int z=-4;z<=4;z++) {
            double t=(y-4.1)/6.9;
            double radius=4.35*(1-0.18*t);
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
        BlockPos prize=SuperpowerCooldownService.now()>=lootReadyAt(p)?origin.relative(front.getOpposite(),2):null;
        if(prize!=null) plan.put(prize,CHEST);
        plan.put(origin.relative(lateral,2),LIGHT);
        plan.put(origin.relative(lateral.getOpposite(),2),LIGHT);
        // Only generated blocks need empty space. Interior terrain and entities
        // do not prevent activation; never replace an existing solid block.
        // The caster must still be standing on solid ground.
        BlockPos support=origin.below();
        if(!l.hasChunkAt(support) || !l.getBlockState(support).isFaceSturdy(l,support,Direction.UP)
                || !l.getFluidState(support).isEmpty()) {
            if(explain) message(p,"Egguh needs solid ground beneath you."); return null;
        }
        List<Cell> proposed=new ArrayList<>();
        for(var e:plan.entrySet()) {
            BlockPos pos=e.getKey();
            if(!l.hasChunkAt(pos) || !l.getWorldBorder().isWithinBounds(pos) || !l.getBlockState(pos).isAir()
                || JOURNAL.stream().anyMatch(c -> c.dimension().equals(dim(l)) && c.pos().equals(pos))) {
                if(explain) message(p,"Egguh placement obstructed."); return null;
            }
            BlockState old=l.getBlockState(pos);
            proposed.add(new Cell(dim(l),pos,e.getValue(),old.is(Blocks.CAVE_AIR)?1:old.is(Blocks.VOID_AIR)?2:0));
        }
        return new Placement(l,origin,front,prize,proposed);
    }
    private boolean create(ServerPlayer p) {
        Placement placement=planPlacement(p,true);
        if(placement==null) return false;
        ServerLevel l=placement.level();
        BlockPos origin=placement.origin(), prize=placement.prize();
        Direction front=placement.front();
        List<Cell> proposed=placement.cells();
        JOURNAL.addAll(proposed);
        if(!save(server)) { JOURNAL.removeAll(proposed); message(p,"Could not safely save Egguh."); return false; }
        ACTIVE.addAll(proposed);
        cells.addAll(proposed); level=l; center=origin; chest=prize; owner=p;
        approvedGuests.clear(); deniedGuests.clear(); pendingGuests.clear(); nextRequestAt.clear();
        SHELTERS.put(p.getUUID(),this);
        for(Cell cell:cells) {
            BlockState placed=state(cell.palette());
            if(cell.palette()==CHEST) placed=placed.setValue(net.minecraft.world.level.block.ChestBlock.FACING,front);
            if(!l.setBlock(cell.pos(),placed,3)) { deactivate(); message(p,"Egguh placement failed."); return false; }
        }
        rarity=null;
        long now=SuperpowerCooldownService.now();
        generatedLoot=false;
        if(prize!=null) {
            if(!(l.getBlockEntity(prize) instanceof net.minecraft.world.Container container)) { deactivate(); message(p,"Mystery chest failed to generate."); return false; }
            generatedLoot=tryRollLoot(p,container,now);
            if(!generatedLoot) {
                // All rewards may be blocked by server rules. Remove the empty chest
                // without disturbing the rest of the sanctuary or its cleanup journal.
                Cell chestCell=cells.stream().filter(c -> c.palette()==CHEST).findFirst().orElseThrow();
                ACTIVE.remove(chestCell);
                cells.remove(chestCell);
                chest=null;
                cleanup(server);
            }
        }
        recoveryEndsAt=now+millis(WildLifeConfig.get().SUPERPOWER_EGGUH_DURATION.get());
        expiresAt=recoveryEndsAt+(generatedLoot?30000L:0L);
        lootWarning=false;
        nextFeedback=0;
        active=true; triggerActivated();
        grantBlessing(p,!generatedLoot || "Common".equals(rarity),generatedLoot);
        message(p,"Egguh! Blessing: "+blessing+(generatedLoot?" | "+rarity+" gift ready!":" | Gift cooling down"));
        return true;
    }
    private static final String[] COLORS = {"white","orange","magenta","light_blue","yellow","lime","pink","gray","light_gray","cyan","purple","blue","brown","green","red","black"};
    private static Item allowedItem(String id) {
        var key = IdentifierHelper.parse("minecraft:"+id);
        if(!BuiltInRegistries.ITEM.containsKey(key)) return null;
        //? if <= 1.21.1 {
        //Item item=BuiltInRegistries.ITEM.get(key);
        //?} else {
        Item item=BuiltInRegistries.ITEM.getValue(key);
        //?}
        if(item==Items.AIR || (net.mat0u5.lifeseries.LifeSeries.blacklist!=null
                && net.mat0u5.lifeseries.LifeSeries.blacklist.isBlacklistedItem(new ItemStack(item)))) return null;
        return item;
    }
    private static Item randomItem(ServerPlayer p, String... ids) {
        List<Item> available=new ArrayList<>();
        for(String id:ids) {
            Item item=allowedItem(id);
            if(item!=null) available.add(item);
        }
        return available.isEmpty()?null:available.get(p.getRandom().nextInt(available.size()));
    }
    private static void addItem(List<ItemStack> items, Item item, int count) {
        if(item!=null) items.add(new ItemStack(item,count));
    }
    private record Reward(String id,int min,int max) {}
    private static final Reward[] COMMON={
        new Reward("bread",4,8),new Reward("cooked_beef",4,8),new Reward("golden_carrot",2,4),
        new Reward("experience_bottle",4,8),new Reward("iron_ingot",2,4),new Reward("torch",12,24)};
    private static final Reward[] RARE={
        new Reward("gold_ingot",3,6),new Reward("emerald",2,4),new Reward("ender_pearl",2,4),
        new Reward("name_tag",1,1),new Reward("lead",2,3),new Reward("wind_charge",4,8)};
    private static final Reward[] EPIC={
        new Reward("diamond",1,3),new Reward("golden_apple",1,2),new Reward("saddle",1,1),
        new Reward("amethyst_shard",4,8),new Reward("chorus_fruit",3,6),new Reward("enchanted_book",1,1)};
    private static final Reward[] LEGENDARY={
        new Reward("netherite_scrap",1,1),new Reward("trident",1,1),new Reward("diamond",2,3),
        new Reward("enchanted_book",1,1)};
    private static ItemStack enchantedGift(ServerPlayer p, boolean legendary) {
        //? if >= 1.21 {
        var registry=p.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
        var keys=legendary?List.of(net.minecraft.world.item.enchantment.Enchantments.MENDING,
                net.minecraft.world.item.enchantment.Enchantments.FORTUNE,net.minecraft.world.item.enchantment.Enchantments.EFFICIENCY,
                net.minecraft.world.item.enchantment.Enchantments.UNBREAKING):
                List.of(net.minecraft.world.item.enchantment.Enchantments.PROTECTION,net.minecraft.world.item.enchantment.Enchantments.FEATHER_FALLING,
                net.minecraft.world.item.enchantment.Enchantments.EFFICIENCY,net.minecraft.world.item.enchantment.Enchantments.UNBREAKING);
        var blacklist=net.mat0u5.lifeseries.LifeSeries.blacklist;
        var available=keys.stream().filter(k -> blacklist==null || !blacklist.getBannedEnchants().contains(k)).toList();
        if(available.isEmpty()) return ItemStack.EMPTY;
        var key=available.get(p.getRandom().nextInt(available.size()));
        var enchant=registry.getOrThrow(key);
        int rank=Math.min(enchant.value().getMaxLevel(),legendary?3:2);
        if(blacklist!=null) for(var entry:blacklist.getClampedEnchants().entrySet())
            if(entry.getValue().contains(key)) rank=Math.min(rank,entry.getKey());
        if(rank<=0) return ItemStack.EMPTY;
        ItemStack book=new ItemStack(Items.ENCHANTED_BOOK);
        var stored=new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
        stored.set(enchant,rank);
        book.set(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS,stored.toImmutable());
        return book;
        //?} else {
        /*return ItemStack.EMPTY;
        *///?}
    }
    private static void addRewards(ServerPlayer p,List<ItemStack> items,Reward[] pool,int count,boolean legendary) {
        List<Reward> available=new ArrayList<>(Arrays.asList(pool));
        while(count>0 && !available.isEmpty()) {
            Reward reward=available.get(p.getRandom().nextInt(available.size()));
            Item item=allowedItem(reward.id());
            if(item==null) { available.remove(reward); continue; }
            ItemStack stack=reward.id().equals("enchanted_book")?enchantedGift(p,legendary):
                new ItemStack(item,reward.min()+p.getRandom().nextInt(reward.max()-reward.min()+1));
            if(stack.isEmpty()) { available.remove(reward); continue; }
            items.add(stack); count--;
        }
    }
    private static final String[] BLESSING_NAMES={"Speed II","Night Vision I","Fire Resistance I","Water Breathing I","Haste II","Dolphin's Grace I","Absorption I","Depth Strider","Soul Speed","Frost Walker","Aqua Affinity","Swift Sneak","Feather Falling","Thorns","Knockback Resistance"};
    private static final int[] UTILITY_BLESSINGS={0,1,2,3,7,8,9,10,11};
    private static final int[] EXTRA_BLESSINGS={4,5,6,12,13,14};
    private static final int[] FINALE_PORTABLE_BLESSINGS={0,2,6,13,14};
    //? if >= 1.21 {
    private static net.minecraft.resources.ResourceKey<net.minecraft.world.item.enchantment.Enchantment> enchantmentKey(int roll) {
        return switch(roll) {
            case 7 -> net.minecraft.world.item.enchantment.Enchantments.DEPTH_STRIDER;
            case 8 -> net.minecraft.world.item.enchantment.Enchantments.SOUL_SPEED;
            case 9 -> net.minecraft.world.item.enchantment.Enchantments.FROST_WALKER;
            case 10 -> net.minecraft.world.item.enchantment.Enchantments.AQUA_AFFINITY;
            case 11 -> net.minecraft.world.item.enchantment.Enchantments.SWIFT_SNEAK;
            case 12 -> net.minecraft.world.item.enchantment.Enchantments.FEATHER_FALLING;
            case 13 -> net.minecraft.world.item.enchantment.Enchantments.THORNS;
            default -> null;
        };
    }
    private static int allowedRank(int roll) {
        int rank=switch(roll) {case 7,8,11 -> 3; case 9,13 -> 2; case 12 -> 4; default -> 1;};
        var key=enchantmentKey(roll);
        var blacklist=net.mat0u5.lifeseries.LifeSeries.blacklist;
        if(key!=null && blacklist!=null) {
            if(blacklist.getBannedEnchants().contains(key)) return 0;
            for(var entry:blacklist.getClampedEnchants().entrySet()) if(entry.getValue().contains(key)) rank=Math.min(rank,entry.getKey());
        }
        return Math.max(0,rank);
    }
    private static int equippedRank(ServerPlayer p,int roll) {
        var key=enchantmentKey(roll);
        if(key==null) return 0;
        var enchant=p.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(key);
        int rank=0;
        for(var slot:List.of(net.minecraft.world.entity.EquipmentSlot.HEAD,net.minecraft.world.entity.EquipmentSlot.CHEST,net.minecraft.world.entity.EquipmentSlot.LEGS,net.minecraft.world.entity.EquipmentSlot.FEET)) {
            int value=net.minecraft.world.item.enchantment.EnchantmentHelper.getItemEnchantmentLevel(enchant,p.getItemBySlot(slot));
            rank=roll==13?rank+value:Math.max(rank,value);
        }
        return rank;
    }
    //?} else {
    /*private static int allowedRank(int roll) { return roll<7?1:0; }
    private static int equippedRank(ServerPlayer p,int roll) { return 0; }
    *///?}
    private void grantBlessing(ServerPlayer p, boolean fullPool, boolean loot) {
        grantBlessing(p,fullPool,loot,false);
    }
    private void grantBlessing(ServerPlayer p, boolean fullPool, boolean loot, boolean finalePortable) {
        clearBlessing();
        List<Integer> pool=new ArrayList<>();
        if(finalePortable) {
            for(int i:FINALE_PORTABLE_BLESSINGS) if(allowedRank(i)>0) pool.add(i);
        } else {
            for(int i:UTILITY_BLESSINGS) if(allowedRank(i)>0) pool.add(i);
            if(fullPool) for(int i:EXTRA_BLESSINGS) if(allowedRank(i)>0) pool.add(i);
        }
        if(pool.isEmpty()) return;
        int roll=pool.get(p.getRandom().nextInt(pool.size()));
        int seconds=(roll==4 || roll==13?15:30)+(loot?30:0);
        blessing=BLESSING_NAMES[roll];
        blessingEndsAt=SuperpowerCooldownService.deadline(seconds*1000L);
        modifierPlayer=p;
        if(roll>=7) {
            customBlessing=roll;
            blessingRank=allowedRank(roll);
            if(roll==14) blessing+=" 50%";
            else blessing+=" "+new String[]{"","I","II","III","IV"}[blessingRank];
            refreshBlessing(p);
            return;
        }
        var effect=switch(roll) {
            case 0 -> MobEffects.SPEED;
            case 1 -> MobEffects.NIGHT_VISION;
            case 2 -> MobEffects.FIRE_RESISTANCE;
            case 3 -> MobEffects.WATER_BREATHING;
            case 4 -> MobEffects.HASTE;
            case 5 -> MobEffects.DOLPHINS_GRACE;
            default -> MobEffects.ABSORPTION;
        };
        // Do not remove independent effects when replacing a blessing.
        boolean absent=!p.hasEffect(effect);
        p.addEffect(new MobEffectInstance(effect,seconds*20,(roll==0 || roll==4)?1:0,false,false,true));
        if(absent) { ownedEffectType=effect; ownedEffect=p.getEffect(effect); }
    }
    //? if >= 1.21 {
    private void removeModifiers() {
        for(var attribute:modifiedAttributes) attribute.removeModifier(BLESSING_MODIFIER);
        modifiedAttributes.clear();
    }
    //?} else {
    /*private void removeModifiers() {}
    *///?}
    private void clearBlessing() {
        removeModifiers();
        if(modifierPlayer!=null && ownedEffectType!=null && ownedEffect!=null
                && modifierPlayer.getEffect(ownedEffectType)==ownedEffect
                && ownedEffect.getDuration() <= Math.max(0,(blessingEndsAt-SuperpowerCooldownService.now()+49)/50)+1) {
            modifierPlayer.removeEffect(ownedEffectType);
        }
        ownedEffect=null; ownedEffectType=null; modifierPlayer=null;
        customBlessing=-1; blessingRank=0; blessingEndsAt=0; blessing="";
    }
    //? if >= 1.21 {
    private void ensureModifier(ServerPlayer p,net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> key,double target,boolean conditional) {
        var attribute=p.getAttribute(key);
        if(attribute==null) return;
        var existing=attribute.getModifier(BLESSING_MODIFIER);
        double current=attribute.getValue()-(existing==null?0:existing.amount());
        double delta=conditional?Math.max(0,target-current):0;
        if(existing!=null && Math.abs(existing.amount()-delta)<0.00001) return;
        attribute.removeModifier(BLESSING_MODIFIER);
        if(delta>0.00001) {
            attribute.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(BLESSING_MODIFIER,delta,net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
            modifiedAttributes.add(attribute);
        }
    }
    private void refreshBlessing(ServerPlayer p) {
        if(blessingEndsAt==0) return;
        if(p!=modifierPlayer || !eligible(p) || SuperpowerCooldownService.now()>=blessingEndsAt) { clearBlessing(); return; }
        if(customBlessing<7) return;
        int rank=Math.min(blessingRank,allowedRank(customBlessing));
        if(rank<=0) { clearBlessing(); return; }
        int equipped=equippedRank(p,customBlessing);
        switch(customBlessing) {
            case 7 -> ensureModifier(p,net.minecraft.world.entity.ai.attributes.Attributes.WATER_MOVEMENT_EFFICIENCY,rank/3.0,equipped<rank);
            case 8 -> {
                var l=((IPlayer)p).ls$getServerLevel();
                boolean soul=l.getBlockState(p.blockPosition().below()).is(net.minecraft.tags.BlockTags.SOUL_SPEED_BLOCKS);
                ensureModifier(p,net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED,0.1+0.03+0.0105*rank,soul && equipped<rank);
                ensureModifier(p,net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_EFFICIENCY,1.0,soul && equipped<rank);
            }
            case 10 -> ensureModifier(p,net.minecraft.world.entity.ai.attributes.Attributes.SUBMERGED_MINING_SPEED,1.0,equipped<rank);
            case 11 -> ensureModifier(p,net.minecraft.world.entity.ai.attributes.Attributes.SNEAKING_SPEED,0.3+0.15*rank,equipped<rank);
            case 14 -> ensureModifier(p,net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE,0.5,true);
        }
    }
    //?} else {
    /*private void refreshBlessing(ServerPlayer p) {
        if(blessingEndsAt!=0 && (p!=modifierPlayer || !eligible(p) || SuperpowerCooldownService.now()>=blessingEndsAt)) clearBlessing();
    }
    *///?}
    private static Egguh activeBlessing(ServerPlayer p,int roll) {
        if(!(SuperpowersWildcard.getSuperpowerInstance(p) instanceof Egguh egg) || egg.customBlessing!=roll
                || egg.modifierPlayer!=p || !egg.eligible(p) || SuperpowerCooldownService.now()>=egg.blessingEndsAt) return null;
        return egg;
    }
    public static int frostWalkerRank(ServerPlayer p) {
        Egguh egg=activeBlessing(p,9);
        if(egg==null) return 0;
        int rank=Math.min(egg.blessingRank,allowedRank(9));
        return equippedRank(p,9)>=rank?0:rank;
    }
    public static float modifyFallDamage(LivingEntity entity,net.minecraft.world.damagesource.DamageSource source,float amount) {
        if(!(entity instanceof ServerPlayer p) || !source.is(net.minecraft.tags.DamageTypeTags.IS_FALL)) return amount;
        Egguh egg=activeBlessing(p,12);
        if(egg==null) return amount;
        // Only supply the missing Feather Falling levels; vanilla processes worn armor separately.
        int extra=Math.max(0,Math.min(egg.blessingRank,allowedRank(12))-equippedRank(p,12));
        return amount*(1.0f-0.12f*extra);
    }
    public static void retaliate(ServerPlayer p,net.minecraft.world.damagesource.DamageSource source,float amount) {
        Egguh egg=activeBlessing(p,13);
        if(egg==null || amount<=0 || source.type()==p.damageSources().thorns(p).type()
                || !(source.getEntity() instanceof LivingEntity attacker) || attacker==p || !attacker.isAlive()) return;
        int extra=Math.max(0,Math.min(egg.blessingRank,allowedRank(13))-equippedRank(p,13));
        if(extra==0 || p.getRandom().nextFloat()>=0.15f*extra) return;
        //? if <= 1.21 {
        /*attacker.hurt(p.damageSources().thorns(p),1+p.getRandom().nextInt(4));
        *///?} else {
        attacker.hurtServer(((IPlayer)p).ls$getServerLevel(),p.damageSources().thorns(p),1+p.getRandom().nextInt(4));
        //?}
    }
    private long lootReadyAt(ServerPlayer p) { return SuperpowerCooldownService.getDeadline(p.getUUID(), Superpowers.EGGUH, "loot"); }
    private boolean tryRollLoot(ServerPlayer p, net.minecraft.world.Container container, long now) {
        if(now < lootReadyAt(p) || !container.isEmpty()) return false;
        int roll=p.getRandom().nextInt(100);
        List<ItemStack> items=new ArrayList<>();
        Item egg, pattern;
        if(roll<40) {
            rarity="Common";
            egg=randomItem(p,"egg","brown_egg","blue_egg"); pattern=randomItem(p,"flower_banner_pattern","field_masoned_banner_pattern","bordure_indented_banner_pattern");
            addRewards(p,items,COMMON,2,false);
        } else if(roll<70) {
            rarity="Rare";
            egg=randomItem(p,"brown_egg","blue_egg","egg"); pattern=randomItem(p,"globe_banner_pattern","flow_banner_pattern","guster_banner_pattern");
            addRewards(p,items,RARE,2,false);
        } else if(roll<92) {
            rarity="Epic";
            egg=randomItem(p,"cow_spawn_egg","pig_spawn_egg","sheep_spawn_egg","chicken_spawn_egg","rabbit_spawn_egg");
            pattern=randomItem(p,"creeper_banner_pattern","skull_banner_pattern","piglin_banner_pattern");
            addRewards(p,items,EPIC,3,false);
        } else {
            rarity="Legendary";
            egg=randomItem(p,"axolotl_spawn_egg","sniffer_spawn_egg","allay_spawn_egg","mooshroom_spawn_egg");
            pattern=randomItem(p,"mojang_banner_pattern");
            addRewards(p,items,LEGENDARY,1,true); addRewards(p,items,EPIC,2,false);
        }
        // Fall back to other allowed egg/pattern types if a server bans a whole tier.
        if(egg==null) egg=randomItem(p,"egg","brown_egg","blue_egg");
        if(pattern==null) pattern=randomItem(p,"flower_banner_pattern","field_masoned_banner_pattern","bordure_indented_banner_pattern","globe_banner_pattern","flow_banner_pattern","guster_banner_pattern","creeper_banner_pattern","skull_banner_pattern","piglin_banner_pattern","mojang_banner_pattern");
        addItem(items,egg,1);
        addItem(items,randomItem(p,Arrays.stream(COLORS).map(color -> color+"_banner").toArray(String[]::new)),1);
        addItem(items,randomItem(p,Arrays.stream(COLORS).map(color -> color+"_dye").toArray(String[]::new)),1);
        addItem(items,pattern,1);
        if(items.isEmpty()) return false;
        // Scatter stacks across the entire chest, splitting some without changing totals.
        List<Integer> slots=new ArrayList<>();
        for(int i=0;i<container.getContainerSize();i++) slots.add(i);
        java.util.Random layoutRandom=new java.util.Random(p.getRandom().nextLong());
        for(int i=0, originalSize=items.size();i<originalSize && items.size()<slots.size();i++) {
            ItemStack stack=items.get(i);
            if(stack.getCount()>1 && layoutRandom.nextBoolean()) {
                items.add(stack.split(1+layoutRandom.nextInt(stack.getCount()-1)));
            }
        }
        Collections.shuffle(slots,layoutRandom);
        Collections.shuffle(items,layoutRandom);
        for(int i=0;i<items.size();i++) container.setItem(slots.get(i),items.get(i));
        container.setChanged();
        SuperpowerCooldownService.start(p.getUUID(), Superpowers.EGGUH, "loot", millis(WildLifeConfig.get().SUPERPOWER_EGGUH_LOOT_COOLDOWN.get()));
        message(p,rarity+" gift ready!");
        return true;
    }
    public static boolean protectedBlock(ServerLevel l, BlockPos pos) {
        return JOURNAL.stream().anyMatch(c -> c.dimension().equals(dim(l)) && c.pos().equals(pos));
    }
    public static InteractionResult useBlock(ServerPlayer p, ServerLevel l, BlockPos pos) {
        if(!protectedBlock(l,pos)) return InteractionResult.PASS;
        for(Egguh egg:SHELTERS.values()) {
            if(egg.level!=l || !pos.equals(egg.chest)) continue;
            if(!egg.inside(p) || !p.isAlive() || p.isSpectator() || !((IPlayer)p).ls$isAlive() || ((IPlayer)p).ls$isWatcher()) return InteractionResult.FAIL;
            if(egg.owner==null || !egg.eligible(egg.owner) || SuperpowerCooldownService.now()>=egg.expiresAt) return InteractionResult.FAIL;
            if(p==egg.owner || egg.approvedGuests.contains(p.getUUID())) return InteractionResult.PASS;
            egg.requestAccess(p);
            return InteractionResult.FAIL;
        }
        return InteractionResult.FAIL;
    }
    private void requestAccess(ServerPlayer guest) {
        UUID id=guest.getUUID();
        if(deniedGuests.contains(id)) {
            message(guest,"Chest access was declined for this Egguh.");
            return;
        }
        if(pendingGuests.containsKey(id)) {
            message(guest,"Waiting for "+owner.getScoreboardName()+" to approve your chest request.");
            return;
        }
        long now=SuperpowerCooldownService.now();
        if(now<nextRequestAt.getOrDefault(id,0L)) return;
        nextRequestAt.put(id,now+5000);
        UUID token=UUID.randomUUID();
        pendingGuests.put(id,token);
        message(guest,"Chest access requested from "+owner.getScoreboardName()+". Waiting for approval.");
        ((IPlayer)owner).ls$playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP,SoundSource.PLAYERS,0.8f,1.3f);
        owner.sendSystemMessage(Component.literal(guest.getScoreboardName()+" wants to open your Egguh chest. ")
            .append(permissionAction("[Approve]", "/egguh approve "+token, net.minecraft.ChatFormatting.GREEN))
            .append(Component.literal(" "))
            .append(permissionAction("[Deny]", "/egguh deny "+token, net.minecraft.ChatFormatting.RED)));
    }
    private static Component permissionAction(String label, String command, net.minecraft.ChatFormatting color) {
        return Component.literal(label).withStyle(style -> style.withColor(color).withUnderlined(true)
            //? if >= 1.21.5 {
            .withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand(command)));
            //?} else {
            /*.withClickEvent(new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND, command)));
            *///?}
    }
    public static int respondToRequest(ServerPlayer player, String tokenText, boolean allow) {
        if(player==null) return 0;
        Egguh egg=SHELTERS.get(player.getUUID());
        if(egg==null || egg.owner!=player || !egg.eligible(player) || SuperpowerCooldownService.now()>=egg.expiresAt) {
            message(player,"No active Egguh request.");
            return 0;
        }
        UUID token;
        try { token=UUID.fromString(tokenText); } catch(IllegalArgumentException e) { return 0; }
        UUID guestId=null;
        for(var entry:egg.pendingGuests.entrySet()) {
            if(entry.getValue().equals(token)) { guestId=entry.getKey(); break; }
        }
        if(guestId==null) { message(player,"This Egguh request has expired."); return 0; }
        ServerPlayer guest=server.getPlayerList().getPlayer(guestId);
        if(allow && (guest==null || !guest.isAlive() || guest.isSpectator())) {
            message(player,"That guest is currently unavailable. You can approve when they are available again.");
            return 0;
        }
        egg.pendingGuests.remove(guestId);
        if(allow) {
            egg.approvedGuests.add(guestId);
            ((IPlayer)guest).ls$playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP,SoundSource.PLAYERS,0.8f,1.3f);
            message(guest,player.getScoreboardName()+" approved your access. You can now open the Egguh chest!");
            message(player,"Chest access granted to "+guest.getScoreboardName()+".");
            return 1;
        }
        egg.deniedGuests.add(guestId);
        if(guest!=null) message(guest,"Your chest request was declined for this Egguh.");
        message(player,"Chest access declined.");
        return 1;
    }
    private boolean inside(LivingEntity e) {
        if(center==null || e.level()!=level) return false;
        double x=e.getX()-(center.getX()+0.5),z=e.getZ()-(center.getZ()+0.5);
        double y=e.getY()-center.getY();
        return x*x+z*z<=7.84 && y>=0 && y<5;
    }
    @Override public void tick() {
        ServerPlayer p=getPlayer();
        long now=SuperpowerCooldownService.now();
        if(center!=null && (!eligible(p) || p!=owner || p.level()!=level || now>=expiresAt)) deactivate();
        refreshBlessing(p);
        if(!eligible(p)) return;
        long lootReady=lootReadyAt(p);
        if(lootReady>0 && now>=lootReady && announcedLoot!=lootReady) {
            announcedLoot=lootReady;
            ((IPlayer)p).ls$playNotifySound(SoundEvents.ENDER_CHEST_OPEN,SoundSource.PLAYERS,0.8f,1.0f);
        }
        if(center!=null && generatedLoot && !lootWarning && expiresAt-now<=10000) {
            lootWarning=true;
            p.sendSystemMessage(Component.literal("Egguh disappears in 10 seconds! Collect your gifts."));
            ((IPlayer)p).ls$playNotifySound(SoundEvents.ENDER_CHEST_OPEN,SoundSource.PLAYERS,0.8f,0.8f);
        }
        if(center!=null && now<recoveryEndsAt) {
            AABB area=new AABB(center).inflate(4,5,4);
            for(ServerPlayer guest:level.getEntitiesOfClass(ServerPlayer.class,area,e -> inside(e)&&e.isAlive()&&!e.isSpectator()&&((IPlayer)e).ls$isAlive()&&!((IPlayer)e).ls$isWatcher())) {
                boolean isOwner=guest==owner;
                guest.addEffect(new MobEffectInstance(MobEffects.RESISTANCE,(int)Math.min(15,Math.max(1,(recoveryEndsAt-now+49)/50)),isOwner?1:0,false,false,true));
                if(guest.tickCount % (isOwner?30:60)==0) guest.heal(1);
                if(guest.tickCount % (isOwner?40:80)==0) {
                    var food=guest.getFoodData();
                    food.setFoodLevel(Math.min(20,food.getFoodLevel()+1));
                    food.setSaturation(Math.min(food.getFoodLevel(),food.getSaturationLevel()+1));
                }
            }
            // Loot only rolls at summon time so the blessing pool matches the actual gift tier.
        }
        if(now>=nextFeedback) {
            nextFeedback=now+500;
            String eggStatus=center!=null ? (now<recoveryEndsAt?"Active: ":"Loot only: ")+Math.max(0,(expiresAt-now+999)/1000)+"s" : cooldown>now ? "Egg: "+((cooldown-now+999)/1000)+"s" : planPlacement(p,false)!=null ? "§aEgg ready§r" : "§cObstructed§r";
            lootReady=lootReadyAt(p);
            String lootStatus=lootReady>now ? "Loot: "+((lootReady-now+999)/1000)+"s" : "Loot ready";
            PlayerUtils.displayMessageToPlayer(p,Component.literal("Egguh! | "+eggStatus+" | "+lootStatus+(now<blessingEndsAt?" | "+blessing+" "+((blessingEndsAt-now+999)/1000)+"s":"")),15);
            if(center!=null) level.sendParticles(ParticleTypes.HAPPY_VILLAGER,center.getX()+0.5,center.getY()+1,center.getZ()+0.5,5,1.5,0.5,1.5,0.01);
        }
    }
    @Override public void turnOff() {
        clearBlessing();
        super.turnOff();
    }
    @Override public void deactivate() {
        if(center!=null) {
            if(owner!=null) SHELTERS.remove(owner.getUUID(),this);
            approvedGuests.clear(); deniedGuests.clear(); pendingGuests.clear(); nextRequestAt.clear();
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
