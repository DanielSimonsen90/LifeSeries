package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.sponsors;

import net.mat0u5.lifeseries.LifeSeries;
import net.minecraft.core.registries.BuiltInRegistries;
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
    private record Candidate(SponsorConfig.Reward reward,ItemStack sample,double weight,boolean themed,boolean gear) {}
    static List<ItemStack> generate(SponsorConfig config,SponsorConfig.Sponsor sponsor,SponsorConfig.Tier tier,SponsorConfig.Tier rewardTier,ServerPlayer player,int lives,Random random,boolean guarantee,Map<EquipmentSlot,ArmorGift> armorHistory,Map<String,ToolGift> toolHistory,int phase) {
        Map<EquipmentSlot,ArmorGift> ownedArmor=new EnumMap<>(EquipmentSlot.class);
        ownedArmor.putAll(armorHistory);
        Map<String,ToolGift> ownedTools=new HashMap<>(toolHistory);
        for(int i=0;i<player.getInventory().getContainerSize();i++)
            rememberGear(player.getInventory().getItem(i),ownedArmor,ownedTools);
        for(EquipmentSlot slot:List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET,EquipmentSlot.MAINHAND,EquipmentSlot.OFFHAND))
            rememberGear(player.getItemBySlot(slot),ownedArmor,ownedTools);
        var personality=config.personalities.get(sponsor.personality());
        List<Candidate> pool=new ArrayList<>();
        for(var r:config.rewards) {
            if(r.minimumTier()>rewardTier.tier() || (r.maximumTier()!=null && rewardTier.tier()>r.maximumTier()) || r.minimumLives()>lives || (r.maximumLives()!=null && lives>r.maximumLives())) continue;
            ItemStack stack=sample(r,rewardTier,player,random);
            if(stack.isEmpty()) continue;
            ArmorGift armor=armorGift(stack);
            ToolGift tool=toolGift(stack);
            if(armor!=null && !armor.isUpgradeFrom(ownedArmor.get(armor.slot()))) continue;
            if(tool!=null && !tool.isUpgradeFrom(ownedTools.get(tool.kind()))) continue;
            boolean gear=armor!=null || tool!=null;
            // Do not hand out starter equipment after the early game.
            if(phase>0 && ((armor!=null && armor.material()>0 && armor.material()<=2)
                    || (tool!=null && tool.rank()<=2))) continue;
            // Use the strongest matching tag multiplier, not a product of overlapping tags.
            double preference=r.tags().stream().mapToDouble(tag -> personality.preferences().getOrDefault(tag,1.0)).max().orElse(1);
            boolean themed=r.tags().stream().anyMatch(tag -> personality.preferences().getOrDefault(tag,1.0)>1);
            double quality=r.minimumTier()==rewardTier.tier() && phase<2?2:1;
            pool.add(new Candidate(r,stack,r.weight()*preference*quality*phaseWeight(r.tags(),gear,phase),themed,gear));
        }
        List<ItemStack> result=new ArrayList<>();
        int count=tier.minStacks()+random.nextInt(tier.maxStacks()-tier.minStacks()+1);
        boolean themedSelected=false, premiumSelected=false;
        for(int i=0;i<count && !pool.isEmpty();i++) {
            // Reserve one tier-appropriate premium slot, and one personality slot if possible.
            List<Candidate> choices=pool;
            // Prioritize a current-tier reward before a themed reward, preferring
            // a candidate satisfying both whenever possible.
            if(phase<2 && !premiumSelected && pool.stream().anyMatch(c -> c.reward().minimumTier()==rewardTier.tier())) {
                choices=pool.stream().filter(c -> c.reward().minimumTier()==rewardTier.tier()).toList();
                if(guarantee && !themedSelected && choices.stream().anyMatch(Candidate::themed))
                    choices=choices.stream().filter(Candidate::themed).toList();
            } else if(guarantee && !themedSelected) {
                var themedChoices=pool.stream().filter(Candidate::themed).filter(c -> phase<2 || !c.gear()).toList();
                if(!themedChoices.isEmpty()) choices=themedChoices;
            }
            double pick=random.nextDouble()*choices.stream().mapToDouble(Candidate::weight).sum();
            Candidate selected=choices.get(choices.size()-1);
            for(Candidate c:choices) { pick-=c.weight(); if(pick<0){selected=c;break;} }
            var q=selected.reward().quantity();
            ItemStack stack=selected.sample().copy();
            int amount=q.min()+random.nextInt(q.max()-q.min()+1);
            int scaled=(int)Math.round(amount*tier.quantityMultiplier());
            stack.setCount(Math.min(stack.getMaxStackSize(),Math.min(q.cap(),Math.max(1,scaled))));
            result.add(stack);
            themedSelected|=selected.themed();
            premiumSelected|=selected.reward().minimumTier()==rewardTier.tier();
            Item item=stack.getItem();
            ArmorGift gifted=armorGift(stack);
            ToolGift giftedTool=toolGift(stack);
            pool.removeIf(c -> {
                if(c.sample().is(item)) return true;
                ArmorGift other=armorGift(c.sample());
                ToolGift otherTool=toolGift(c.sample());
                return (gifted!=null && other!=null && gifted.slot()==other.slot())
                        || (giftedTool!=null && otherTool!=null && giftedTool.kind().equals(otherTool.kind()));
            });
        }
        return result;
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

    private static void rememberGear(ItemStack stack,Map<EquipmentSlot,ArmorGift> armor,Map<String,ToolGift> tools) {
        ArmorGift a=armorGift(stack);
        if(a!=null && a.isUpgradeFrom(armor.get(a.slot()))) armor.put(a.slot(),a);
        ToolGift t=toolGift(stack);
        if(t!=null && t.isUpgradeFrom(tools.get(t.kind()))) tools.put(t.kind(),t);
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
        int enchantmentLevels=0;
        //? if >= 1.20.5 {
        var enchants=stack.get(DataComponents.ENCHANTMENTS);
        if(enchants!=null) for(var entry:enchants.entrySet()) enchantmentLevels+=entry.getIntValue();
        //?} else {
        /*enchantmentLevels = net.minecraft.world.item.enchantment.EnchantmentHelper.getEnchantments(stack).values().stream().mapToInt(Integer::intValue).sum();
        *///?}
        return new ToolGift(kind,rank,enchantmentLevels);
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
        int enchantmentLevels=0;
        var enchants=stack.get(DataComponents.ENCHANTMENTS);
        if(enchants!=null) for(var entry:enchants.entrySet()) enchantmentLevels+=entry.getIntValue();
        return new ArmorGift(slot,material,stats[0],stats[1],enchantmentLevels);
        //?} else {
        /*return null;
        *///?}
    }
    private static ItemStack sample(SponsorConfig.Reward reward,SponsorConfig.Tier tier,ServerPlayer player,Random random) {
        try {
            var id=Identifier.parse(reward.item());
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
                var key=net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENCHANTMENT,Identifier.parse(name));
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
