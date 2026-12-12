package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers;

import net.mat0u5.lifeseries.seasons.season.wildlife.WildLifeConfig;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
//? if >= 1.20.5 {
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.component.WrittenBookContent;
//?} else {
/*import com.google.gson.JsonObject;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
*///?}

import java.util.List;

/** Server-generated guides: configuration is read at claim time, never from a client. */
public final class SuperpowerGuides {
    private SuperpowerGuides() {}
    private record Guide(String title, List<String> pages) {}

    public static int claim(ServerPlayer player) {
        if (player == null) return 0;
        WildLifeConfig config = WildLifeConfig.get();
        if (!config.SUPERPOWER_GUIDES_ENABLED.get()) return fail(player, "Superpower guides are disabled.");
        if (!player.isAlive() || player.isSpectator() || !((IPlayer) player).ls$isAlive() || ((IPlayer) player).ls$isWatcher()) {
            return fail(player, "Only living players can claim their superpower guide.");
        }
        Superpower power = SuperpowersWildcard.getAssignedSuperpowerInstance(player);
        if (power == null || !power.getSuperpower().isGardenPower()) {
            return fail(player, "You do not have an assigned Garden superpower.");
        }
        long wait = Math.max(0L, config.SUPERPOWER_GUIDES_DELAY.get()) * 1000L;
        long remaining = Math.max(0L, wait - Math.max(0L, SuperpowerCooldownService.now() - power.getAssignedAt()));
        if (remaining > 0) {
            long seconds = (remaining + 999L) / 1000L;
            return fail(player, "Your guide unlocks in " + (seconds / 60) + "m " + (seconds % 60) + "s. Try experimenting first!");
        }
        Guide guide = describe(power.getSuperpower(), config);
        if (guide == null) return fail(player, "No guide is available for this power.");
        ItemStack book = createBook(guide);
        if (!player.getInventory().add(book)) return fail(player, "Make room in your inventory and try again.");
        player.sendSystemMessage(Component.literal("Received your " + guide.title() + " guide."));
        return 1;
    }

    private static int fail(ServerPlayer player, String message) {
        player.sendSystemMessage(Component.literal(message));
        return 0;
    }

    private static ItemStack createBook(Guide guide) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        //? if >= 1.20.5 {
        List<Filterable<Component>> pages = guide.pages().stream()
                .map(page -> Filterable.<Component>passThrough(Component.literal(page))).toList();
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(
                Filterable.passThrough(guide.title()), "Garden Superpowers", 0, pages, true));
        //?} else {
        /*CompoundTag tag = book.getOrCreateTag();
        tag.putString("title", guide.title());
        tag.putString("author", "Garden Superpowers");
        tag.putInt("generation", 0);
        tag.putBoolean("resolved", true);
        ListTag pages = new ListTag();
        for (String page : guide.pages()) {
            JsonObject json = new JsonObject();
            json.addProperty("text", page);
            pages.add(StringTag.valueOf(json.toString()));
        }
        tag.put("pages", pages);
        *///?}
        return book;
    }

    private static Guide guide(String title, String... pages) {
        return new Guide(title, List.of(pages));
    }

    private static String time(int seconds) { return Math.max(1, seconds) + "s"; }
    private static String hearts(double hp) { return Math.max(0.0, hp) / 2.0 + " hearts"; }

    private static Guide describe(Superpowers power, WildLifeConfig c) {
        return switch (power) {
            case CHECKPOINT -> guide("Checkpoint",
                    "CHECKPOINT\n\nPress your Superpower key on safe, solid ground to save your position. Press again to return before the checkpoint expires.",
                    "While saved, you gain Speed I. Your HUD shows the time left, distance, direction and saved coordinates. Use it to find your way back.",
                    "Duration: " + time(c.SUPERPOWER_CHECKPOINT_DURATION.get()) + "\nRange: " + Math.max(1, c.SUPERPOWER_CHECKPOINT_RANGE.get()) + " blocks\nCooldown: " + time(c.SUPERPOWER_COOLDOWN_CHECKPOINT.get()) + "\n\nCooldown starts when the checkpoint ends.",
                    "Recall needs a safe, loaded destination in the same dimension. Being mounted or out of range prevents recall. Changing dimension invalidates the checkpoint.",
                    c.SUPERPOWER_CHECKPOINT_RESTORE_VITALS.get()
                            ? "Recall restores your saved health, hunger and saturation. It also clears your fall distance. Your inventory is not rewound."
                            : "Recall clears your fall distance, but health, hunger, saturation and inventory are not rewound.");
            case FALLEN_ANGEL -> guide("Fallen Angel",
                    "FALLEN ANGEL\n\nPress your Superpower key to randomly become an Angel or Demon. Each activation chooses a new form.",
                    "ANGEL\n\nGain Jump Boost II and Slow Falling. On activation, heal yourself and nearby eligible players by up to " + hearts(c.SUPERPOWER_FALLEN_ANGEL_HEAL.get()) + ".\nRadius: " + Math.max(0, c.SUPERPOWER_FALLEN_ANGEL_HEAL_RADIUS.get()) + " blocks.",
                    "DEMON\n\nGain creative-style flight and Night Vision. Press the power key again to dash in the direction you are looking.\nDash cooldown: " + time(c.SUPERPOWER_FALLEN_ANGEL_DASH_COOLDOWN.get()) + ".",
                    "Form duration: " + time(c.SUPERPOWER_FALLEN_ANGEL_DURATION.get()) + "\nCooldown: " + time(c.SUPERPOWER_COOLDOWN_FALLEN_ANGEL.get()) + "\n\nYour form survives dimension changes. Cooldown begins when it ends. Slow Falling helps a Demon land.");
            case BLOODLUST -> guide("Bloodlust",
                    "BLOODLUST\n\nA passive blood meter starts at 50%. Credited kills fill it. It drains over time, increasingly quickly above 50%. Press your key to refresh the HUD.",
                    "Hostile kill: +" + c.SUPERPOWER_BLOODLUST_HOSTILE_GAIN.get() + "%\nPassive kill: +" + c.SUPERPOWER_BLOODLUST_PASSIVE_GAIN.get() + "%\nPlayer kill: +" + c.SUPERPOWER_BLOODLUST_PLAYER_GAIN.get() + "%\n\nPassive mobs grant at most 10% per minute. Tamed pets and Garden summons do not count.",
                    "STARVED: 0-19%\nWeakness, Slowness, Hunger.\n\nHUNGRY: 20-39%\nWeakness.\n\nSATISFIED: 40-59%\nNo extra effects.",
                    "BLOODTHIRSTY: 60-79%\nStrength I, Speed I, Resistance I.\n\nFRENZY: 80-100%\nStrength II, Speed I, Resistance I.",
                    "While already in Frenzy, a hostile or player kill heals up to " + hearts(c.SUPERPOWER_BLOODLUST_FRENZY_HEAL.get()) + ". The meter resets to 50% on death. It pauses while offline or ineligible.",
                    "Base decay: " + c.SUPERPOWER_BLOODLUST_DECAY.get() + "% per minute.\nDecay curve: " + c.SUPERPOWER_BLOODLUST_DECAY_CURVE.get() + "\n\nThe higher the meter above 50%, the faster the extra decay.");
            case SPIRIT_BLOSSOM -> guide("Spirit Blossom",
                    "SPIRIT BLOSSOM\n\nPress your Superpower key to call the spirit suited to your current situation. The HUD previews which spirit is available.",
                    "DRAGON: burning or in lava. Extinguishes you, grants Fire Resistance and Speed II.\n\nCAT: falling more than 2 blocks. Night Vision, Speed I and Feather Falling IV-like protection.",
                    "AXOLOTL: in water. Refills air, grants Water Breathing and Dolphin's Grace.\n\nBEEGS: recently damaged. Summons Beegs, grants Resistance I and heals up to " + hearts(c.SUPERPOWER_SPIRIT_BLOSSOM_BEEGS_HEAL.get()) + ".",
                    "PHANTOM: underground, at least 8 blocks below the local surface. Night Vision and brief Invisibility.\n\nFOX: otherwise. Speed II and Jump Boost II.",
                    "Spirits are selected in the order listed: Dragon, Cat, Axolotl, Beegs, Phantom, Fox. Beegs requires damage within " + time(c.SUPERPOWER_SPIRIT_BLOSSOM_DAMAGE_WINDOW.get()) + ". You cannot hurt your own Beegs.",
                    "Duration: " + time(c.SUPERPOWER_SPIRIT_BLOSSOM_DURATION.get()) + "\nCooldown: " + time(c.SUPERPOWER_COOLDOWN_SPIRIT_BLOSSOM.get()) + "\n\nCooldown begins when your spirit ends. Phantom invisibility lasts at most 6 seconds.");
            case DUNGEON_MASTER -> guide("Dungeon Master",
                    "DUNGEON MASTER\n\nDefeat supported mobs to unlock their summon. Press your Superpower key to open the summon menu. Choose an unlocked mob that is ready.",
                    "Only one summon at a time. Your companion follows you and may attack threats. Press the power key again for its ability. Sneak + power key to dismiss.",
                    "BLAZE: ranged fire.\nCREEPER: explosive retaliation.\nSKELETON: ranged attack.\nZOMBIE: melee bodyguard.\n\nThese summons act automatically.",
                    "SPIDER: press power near it to mount or dismount; ride up walls.\n\nENDERMAN: press power to teleport or swap using the teleportation ability.",
                    "SLIME: launch upward with landing protection.\n\nWITCH: heal 2 hearts and slow enemies.\n\nSHULKER: 5s Resistance I; levitates enemies.",
                    "VEX: temporary flight and phasing for up to 8s, limited by summon duration. Phasing has safety restrictions; do not rely on it as unlimited flight.",
                    "Summon duration: " + time(c.SUPERPOWER_DUNGEON_MASTER_DURATION.get()) + "\nPer-mob cooldown: " + time(c.SUPERPOWER_COOLDOWN_DUNGEON_MASTER.get()) + "\nMost active summon abilities: 10s cooldown.\n\nUnlocked mobs persist in this world.");
            case LIFE_LINK -> guide("Life Link",
                    "LIFE LINK\n\nLook at a living player within 16 blocks and press your Superpower key to bond. Sneak + power while looking at a new player to change partner.",
                    "While bonded, press the power key normally to dash toward your partner. They must be nearby and unobstructed. A link does not stack with another link.",
                    "Both crouch while touching to heal each other by half a heart per second. Looking directly at your partner grants them Resistance I.",
                    "EMERGENCY GUARD\n\nIf either of you drops to 3 hearts or less, your remaining health may be redistributed evenly. This does not create health or guarantee survival from fatal hits.",
                    "BEDTIME\n\nWhen either partner sleeps, the other stands on their bed and repeatedly crouches. This accelerates the night in the Overworld and can heal you both.",
                    "Link range: " + Math.max(2, Math.min(64, c.SUPERPOWER_LIFE_LINK_RANGE.get())) + " blocks\nDash cooldown: " + time(c.SUPERPOWER_COOLDOWN_LIFE_LINK.get()) + "\nPartner change: " + time(c.SUPERPOWER_LIFE_LINK_CHANGE_COOLDOWN.get()) + "\nGuard cooldown: " + time(c.SUPERPOWER_LIFE_LINK_GUARD_COOLDOWN.get()) + "\n\nStay in the same dimension.");
            case EGGUH -> guide("Egguh Sanctuary",
                    "EGGUH SANCTUARY\n\nPress your Superpower key on solid ground with enough clear space. Your temporary egg appears facing you. Green HUD means placement is ready.",
                    "The sanctuary gives guests Resistance I, healing and food recovery. You receive Resistance II and faster recovery. It is not invulnerability.\n\nSneak + power to dismiss.",
                    "A gift chest appears only if loot is ready. Guests can request access by interacting with it. Approve or deny using the chat buttons. Denied guests cannot retry for this egg.",
                    "Sanctuary recovery: " + time(c.SUPERPOWER_EGGUH_DURATION.get()) + "\nEgg cooldown: " + time(c.SUPERPOWER_COOLDOWN_EGGUH.get()) + "\nLoot cooldown: " + time(c.SUPERPOWER_EGGUH_LOOT_COOLDOWN.get()) + "\n\nGift eggs remain 30s longer for collection.",
                    "Spawning an egg also grants you a random blessing. Utility blessings include speed, night vision, fire resistance, water breathing, and several armor-like effects.",
                    "Other possible blessings include Haste, Dolphin's Grace, Absorption, Feather Falling, Thorns and knockback resistance. The loot rarity and enchantment restrictions affect the pool.",
                    "Blessings usually last 30s (Haste and Thorns 15s), with 30s extra when loot is generated. Watch the HUD and collect gifts before the egg disappears.");
            default -> null;
        };
    }
}
