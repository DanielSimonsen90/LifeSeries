package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.sponsors;

import net.mat0u5.lifeseries.LifeSeries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.mat0u5.lifeseries.utils.other.IdentifierHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
//? if >= 1.20.5 {
import net.minecraft.core.component.DataComponents;
//?}
import java.util.*;

final class SponsorRewards {
    static List<ItemStack> generate(SponsorRequest request) {
        PlayerState state = request.state();
        Random random = request.random();
        SponsorConfig.Tier tier = request.tier();
        List<RewardCandidate> pool = candidates(request);
        List<ItemStack> result = new ArrayList<>();
        int count = tier.minStacks() + random.nextInt(tier.maxStacks() - tier.minStacks() + 1);
        boolean themedSelected = false;
        int premiumSlots = Math.max(1, request.rewardTier().tier() - 2);

        if (!state.hasFood()) {
            List<RewardCandidate> food = pool
                    .stream()
                    .filter(c -> c.reward().tags().contains("food") && PlayerState.isFood(c.sample()))
                    .toList();
            if (!food.isEmpty()) {
                RewardCandidate selected = pick(food, random);
                add(selected, request, result, pool);
                themedSelected = selected.themed();
                if (isPremium(selected, request)) premiumSlots--;
            }
        }

        if (request.sponsor().isBuilder()) addPalette(request, count, result, pool);

        while (result.size() < count && !pool.isEmpty()) {
            // Reserve the tier's premium slots, and one personality slot if possible.
            List<RewardCandidate> premium = premiumSlots > 0 ? premiumChoices(pool, request) : List.of();
            List<RewardCandidate> choices = pool;
            // Prioritize a premium reward before a themed reward, preferring
            // a candidate satisfying both whenever possible.
            if (!premium.isEmpty()) {
                choices = premium;

                if (request.guaranteeThemed() && !themedSelected && choices.stream().anyMatch(RewardCandidate::themed))
                    choices = choices.stream().filter(RewardCandidate::themed).toList();
            } else if (request.guaranteeThemed() && !themedSelected) {
                var themedChoices = pool.stream().filter(RewardCandidate::themed).filter(c -> request.phase() < 2 || !c.gear()).toList();
                if (!themedChoices.isEmpty()) choices = themedChoices;
            }

            RewardCandidate selected = pick(choices, random);
            add(selected, request, result, pool);
            themedSelected |= selected.themed();
            if (!premium.isEmpty() || isPremium(selected, request)) premiumSlots--;
        }
        return result;
    }

    private static List<RewardCandidate> candidates(SponsorRequest request) {
        SponsorConfig.Tier rewardTier = request.rewardTier();
        PlayerState state = request.state();
        GearState gear = GearState.of(state);
        int phase = request.phase();
        var personality = request.config().personalities.get(request.sponsor().personality());
        List<RewardCandidate> pool = new ArrayList<>();

        for (var configured : request.config().rewards) {
            if (!isAvailable(configured, request) || configured.item().equals("minecraft:pink_wool")) continue;

            var r = configured.item().equals("minecraft:white_wool")
                    ? configured.withItem(BuildingPalette.favouriteWool(state.memory().placedBlocks))
                    : configured;
            if (!RewardRules.allows(r.item(), state)) continue;

            ItemStack stack = sample(r, rewardTier, request.player(), request.random());
            if (stack.isEmpty() || !gear.allows(stack)) continue;

            ArmorGift armor = armorGift(stack);
            ToolGift tool = toolGift(stack);
            boolean isGear = armor != null || tool != null;
            boolean replacesWorn = gear.replacesWorn(stack);

            // Do not hand out starter equipment after the early game.
            if (phase > 0 && !replacesWorn && ((armor != null && armor.material() > 0 && armor.material() <= 2)
                    || (tool != null && tool.rank() <= 2))) continue;

            // Use the strongest matching tag multiplier, not a product of overlapping tags.
            double preference = r.tags().stream().mapToDouble(tag -> personality.preferences().getOrDefault(tag, 1.0)).max().orElse(1);
            boolean themed = r.tags().stream().anyMatch(tag -> personality.preferences().getOrDefault(tag, 1.0) > 1);
            double quality = r.minimumTier() == rewardTier.tier() && phase < 2 ? 2 : 1;
            double need = replacesWorn ? 3 : RewardRules.urgency(r.item(), r.tags(), state);
            pool.add(new RewardCandidate(r, stack, r.weight() * preference * quality * need * phaseWeight(r.tags(), isGear, phase), themed, isGear));
        }
        return pool;
    }

    private static boolean isAvailable(SponsorConfig.Reward r, SponsorRequest request) {
        int tier = request.rewardTier().tier();
        int lives = request.lives();
        return r.minimumTier() <= tier
                && (r.maximumTier() == null || tier <= r.maximumTier())
                && r.minimumLives() <= lives
                && (r.maximumLives() == null || lives <= r.maximumLives());
    }

    private static boolean isPremium(RewardCandidate candidate, SponsorRequest request) {
        return candidate.reward().minimumTier() == request.rewardTier().tier();
    }

    /** The best rewards left in the pool, reaching at most one tier below the reward tier. */
    private static List<RewardCandidate> premiumChoices(List<RewardCandidate> pool, SponsorRequest request) {
        int floor = request.rewardTier().tier() - 1;
        int best = pool
                .stream()
                .mapToInt(c -> c.reward().minimumTier())
                .filter(tier -> tier >= floor)
                .max()
                .orElse(0);

        return pool
                .stream()
                .filter(c -> c.reward().minimumTier() == best)
                .toList();
    }

    private static RewardCandidate pick(List<RewardCandidate> choices, Random random) {
        double remaining = random.nextDouble() * choices.stream().mapToDouble(RewardCandidate::weight).sum();
        for (RewardCandidate candidate : choices) {
            remaining -= candidate.weight();
            if (remaining < 0) return candidate;
        }
        return choices.get(choices.size() - 1);
    }

    private static void add(RewardCandidate selected, SponsorRequest request, List<ItemStack> result, List<RewardCandidate> pool) {
        var quantity = selected.reward().quantity();
        ItemStack stack = selected.sample().copy();
        int amount = quantity.min() + request.random().nextInt(quantity.max() - quantity.min() + 1);
        int scaled = (int) Math.round(amount * request.tier().quantityMultiplier());
        stack.setCount(Math.min(stack.getMaxStackSize(), Math.min(quantity.cap(), Math.max(1, scaled))));
        result.add(stack);
        removeOverlapping(stack, pool);
    }

    // Builders get up to two stacks of their own palette, always leaving room for another reward
    private static void addPalette(SponsorRequest request, int count, List<ItemStack> result, List<RewardCandidate> pool) {
        Random random = request.random();
        for (String block : BuildingPalette.choose(request.state().memory().placedBlocks, random)) {
            if (result.size() >= count - 1) return;

            ItemStack stack = sample(SponsorConfig.Reward.block(block), request.rewardTier(), request.player(), random);
            if (stack.isEmpty()) continue;

            int scaled = (int) Math.round((16 + random.nextInt(17)) * request.tier().quantityMultiplier());
            stack.setCount(Math.min(stack.getMaxStackSize(), scaled));
            result.add(stack);
            removeOverlapping(stack, pool);
        }
    }

    private static void removeOverlapping(ItemStack gifted, List<RewardCandidate> pool) {
        Item item = gifted.getItem();
        ArmorGift armor = armorGift(gifted);
        ToolGift tool = toolGift(gifted);
        pool.removeIf(c -> {
            if (c.sample().is(item)) return true;
            ArmorGift otherArmor = armorGift(c.sample());
            ToolGift otherTool = toolGift(c.sample());
            return (armor != null && otherArmor != null && armor.slot() == otherArmor.slot())
                    || (tool != null && otherTool != null && tool.kind().equals(otherTool.kind()));
        });
    }

    // Favor practical supplies over equipment as the session progresses.
    private static double phaseWeight(List<String> tags,boolean gear,int phase) {
        if(gear) return phase==0?1.5:phase==1?0.5:0.12;
        if(tags.contains("food") || tags.contains("recovery")) return phase==0?1:phase==1?1.6:2.5;
        if(tags.contains("building")) return phase==0?1:phase==1?1.5:2;
        if(tags.contains("ranged") || tags.contains("traps") || tags.contains("mobility") || tags.contains("explosives"))
            return phase==2?1.6:1;
        if(tags.contains("minerals")) return phase==2?0.6:1;
        return 1;
    }

    record ToolGift(String kind,int rank,int enchantmentLevels) {
        boolean isUpgradeFrom(ToolGift previous) {
            return previous==null || rank>previous.rank || (rank==previous.rank && enchantmentLevels>previous.enchantmentLevels);
        }
    }

    static ToolGift toolGift(ItemStack stack) {
        if(stack.isEmpty()) return null;
        String id=BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        String kind=null;
        int rank=0;
        for(String suffix:List.of("pickaxe","axe","sword","shovel","hoe")) {
            for(String material:List.of("wooden","stone","golden","iron","diamond","netherite")) {
                if(!id.equals("minecraft:"+material+"_"+suffix)) continue;
                kind=suffix;
                rank=switch(material) {
                    case "wooden" -> 1;
                    case "stone","golden" -> 2;
                    case "iron" -> 3;
                    case "diamond" -> 4;
                    default -> 5;
                };
            }
        }
        if(kind==null && List.of("minecraft:bow","minecraft:crossbow","minecraft:shield","minecraft:trident").contains(id)) {
            kind=id; rank=3;
        }
        if(kind==null) return null;
        return new ToolGift(kind,rank,enchantmentLevels(stack));
    }

    private static int enchantmentLevels(ItemStack stack) {
        //? if >= 1.20.5 {
        int levels=0;
        var enchants=stack.get(DataComponents.ENCHANTMENTS);
        if(enchants!=null) for(var entry:enchants.entrySet()) levels+=entry.getIntValue();
        return levels;
        //?} else {
        /*return net.minecraft.world.item.enchantment.EnchantmentHelper.getEnchantments(stack)
                .values()
                .stream()
                .mapToInt(Integer::intValue)
                .sum();
        *///?}
    }

    // Store actual generated enchantments after blacklist/clamping, not the
    // configured list. Alternative enchantments of equal total rank are not upgrades.
    record ArmorGift(EquipmentSlot slot,int material,double defense,double toughness,int enchantmentLevels) {
        boolean isUpgradeFrom(ArmorGift previous) {
            if(previous==null) return true;
            if(material>0 && previous.material>0 && material!=previous.material) return material>previous.material;
            int comparison=Double.compare(defense,previous.defense);
            if(comparison!=0) return comparison>0;
            comparison=Double.compare(toughness,previous.toughness);
            if(comparison!=0) return comparison>0;
            return enchantmentLevels>previous.enchantmentLevels;
        }
    }
    static ArmorGift armorGift(ItemStack stack) {
        //? if >= 1.21.2 {
        var equippable=stack.get(DataComponents.EQUIPPABLE);
        if(equippable==null) return null;
        EquipmentSlot slot=equippable.slot();
        if(slot!=EquipmentSlot.HEAD && slot!=EquipmentSlot.CHEST && slot!=EquipmentSlot.LEGS && slot!=EquipmentSlot.FEET) return null;
        double[] stats={0,0};
        var modifiers=stack.get(DataComponents.ATTRIBUTE_MODIFIERS);
        if(modifiers!=null) for(var entry:modifiers.modifiers()) {
            if(!entry.slot().test(slot)) continue;
            if(entry.attribute().equals(Attributes.ARMOR)) stats[0]+=entry.modifier().amount();
            if(entry.attribute().equals(Attributes.ARMOR_TOUGHNESS)) stats[1]+=entry.modifier().amount();
        }
        // Exclude non-armour wearables, e.g. carved pumpkins or elytra.
        if(stats[0]<=0) return null;
        String id=BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        int material=id.startsWith("minecraft:leather_")?1:id.startsWith("minecraft:golden_")?2:
            id.startsWith("minecraft:chainmail_")?3:id.startsWith("minecraft:iron_")?4:
            id.startsWith("minecraft:diamond_")?5:id.startsWith("minecraft:netherite_")?6:0;
        return new ArmorGift(slot,material,stats[0],stats[1],enchantmentLevels(stack));
        //?} else {
        /*return null;
        *///?}
    }
    private static ItemStack sample(SponsorConfig.Reward reward,SponsorConfig.Tier tier,ServerPlayer player,Random random) {
        try {
            var id=IdentifierHelper.parse(reward.item());
            if(!BuiltInRegistries.ITEM.containsKey(id)) return ItemStack.EMPTY;
            //? if <= 1.21.1 {
            //Item item=BuiltInRegistries.ITEM.get(id);
            //?} else {
            Item item=BuiltInRegistries.ITEM.getValue(id);
            //?}
            if(item==Items.AIR) return ItemStack.EMPTY;
            ItemStack stack=new ItemStack(item);
            var blacklist=LifeSeries.blacklist;
            if(blacklist!=null && blacklist.isBlacklistedItem(stack)) return ItemStack.EMPTY;
            if(reward.enchantments()==null || reward.enchantments().isEmpty()) return item==Items.ENCHANTED_BOOK?ItemStack.EMPTY:stack;
            //? if >= 1.21 {
            var registry=player.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
            var keys=new ArrayList<net.minecraft.resources.ResourceKey<net.minecraft.world.item.enchantment.Enchantment>>();
            for(String name:reward.enchantments()) {
                var key=net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENCHANTMENT,IdentifierHelper.parse(name));
                if(registry.get(key).isPresent() && (blacklist==null || !blacklist.getBannedEnchants().contains(key))) keys.add(key);
            }
            Collections.shuffle(keys,random);
            for(var key:keys) {
                var enchant=registry.getOrThrow(key);
                if(item!=Items.ENCHANTED_BOOK && !enchant.value().canEnchant(stack)) continue;
                int level=Math.min(enchant.value().getMaxLevel(),Math.max(1,tier.tier()-1));
                if(blacklist!=null) for(var entry:blacklist.getClampedEnchants().entrySet())
                    if(entry.getValue().contains(key)) level=Math.min(level,entry.getKey());
                if(level<=0) continue;
                if(item==Items.ENCHANTED_BOOK) {
                    var stored=new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
                    stored.set(enchant,level);
                    stack.set(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS,stored.toImmutable());
                } else stack.enchant(enchant,level);
                return stack;
            }
            //?}
            return ItemStack.EMPTY;
        } catch(RuntimeException e) {
            LifeSeries.LOGGER.warn("Invalid sponsor reward {}",reward.item(),e);
            return ItemStack.EMPTY;
        }
    }
}
