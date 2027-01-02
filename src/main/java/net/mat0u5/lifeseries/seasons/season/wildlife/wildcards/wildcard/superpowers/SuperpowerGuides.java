package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers;

import net.mat0u5.lifeseries.seasons.season.wildlife.WildLifeConfig;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
//? if >= 1.20.5 {
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.component.WrittenBookContent;
//?} else {
/*import com.google.gson.JsonObject;
import com.google.gson.JsonArray;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
*///?}

import java.util.List;

/** Server-generated guides: configuration is read at claim time, never from a client. */
public final class SuperpowerGuides {
    private SuperpowerGuides() {}
    private record Guide(String title, ChatFormatting color, List<String> pages) {}

    public static int claim(ServerPlayer player) {
        if (player == null) return 0;
        WildLifeConfig config = WildLifeConfig.get();
        if (!config.SUPERPOWER_GUIDES_ENABLED.get()) return fail(player, "Superpower guides are disabled.");
        if (!player.isAlive() || player.isSpectator() || !((IPlayer) player).ls$isAlive() || ((IPlayer) player).ls$isWatcher()) {
            return fail(player, "Only living players can claim their superpower guide.");
        }
        boolean rotating = SuperpowersWildcard.getWildcardAssignment(player) != null;
        Superpower power = SuperpowersWildcard.getAssignedSuperpowerInstance(player);
        if (power == null || (!rotating && !power.getSuperpower().isGardenPower())) {
            return fail(player, "You do not have an assigned Garden superpower.");
        }
        if(power instanceof net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower.LifeLink link && link.assignedAsLastHeart()) return claimLastHeart(player);
        long remaining = rotating ? 0 : remainingMillis(power, config);
        if (remaining > 0) {
            return fail(player, "Your guide unlocks in " + countdown(remaining) + ". Try experimenting first!");
        }
        Guide guide = describe(power.getSuperpower(), config, player.getScoreboardName());
        if (rotating) {
            var name = net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower.WildcardPower.displayName(power);
            var description = net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower.WildcardPower.description(power);
            if (guide == null) guide = guide(name, ChatFormatting.LIGHT_PURPLE, player.getScoreboardName(), "Your current Wildcard power.", chapter("How To Use", description), chapter("Power Settings", "Cooldown: " + time(Math.max(1, power.getCooldownMillis()/1000))));
            else {
                var pages = new java.util.ArrayList<>(guide.pages());
                pages.set(0, name + "\n\nYour current Wildcard power.\n\n" + description);
                guide = new Guide(guide.title(), guide.color(), pages);
            }
        }
        if (guide == null) return fail(player, "No guide is available for this power.");
        ItemStack book = createBook(guide);
        if (!player.getInventory().add(book)) return fail(player, "Make room in your inventory and try again.");
        player.sendSystemMessage(Component.literal("Received your " + guide.title() + " guide."));
        return 1;
    }

    public static int claimLastHeart(ServerPlayer player) {
        if(player==null || !(SuperpowersWildcard.getAssignedSuperpowerInstance(player) instanceof net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower.LifeLink link)
            || !link.canClaimLastHeart()) return player==null?0:fail(player,"Guide unavailable.");
        Guide guide=link.assignedAsLastHeart()?guide("Last Heart",ChatFormatting.DARK_RED,player.getScoreboardName(),"Your strength lies in your own heart.",
            chapter("Introduction","You received Last Heart instead of Life Link. You fight independently, without a partner."),
            chapter("Survival","If you are missing at least 2 hearts, press power to heal 2 hearts and gain Resistance II for 10s. A fatal hit can also leave you with 1 heart. Both share a 90s cooldown."),
            chapter("Last Heart Dash","Press power to dash where you look. If healing is needed and ready, it takes priority. Otherwise, dash as usual. Dash and survival have separate cooldowns.")):
            guide("Last Heart",ChatFormatting.DARK_RED,player.getScoreboardName(),"Your strength is no longer tied to another heart.",
            chapter("A New Choice","Look at a living player and press power to bond. While unlinked, press power while looking away from players to dash or heal."),
            chapter("Survival","If you are missing at least 2 hearts, press power to heal 2 hearts and gain Resistance II for 10s. A fatal hit can also leave you with 1 heart. Both share a 90s cooldown."),
            chapter("Last Heart Dash","While unlinked, press power to dash where you look. If healing is needed and ready, it takes priority. Otherwise, dash as usual. Dash and survival have separate cooldowns."),
            chapter("Leaving A Bond","Sneak + power while looking away from players to unlink. Your partner receives a chat message that the link ended, but not why."),
            chapter("A Choice of Heart","Your bond has carried you through this world. Protect your partner until the end, or embrace your own strength.\n\nWhen your name is red, the choice to betray your partner is yours."));
        ItemStack book=createBook(guide);
        ItemStack reference=book.copy();
        if(!player.getInventory().add(book)) return fail(player,"Make room in your inventory and try again.");
        link.markLastHeartClaimed(reference);
        player.sendSystemMessage(Component.literal("Keep your guide or discreetly destroy it when finished. ")
            .append(Component.literal("[Destroy Last Heart guide]").withStyle(style->style.withColor(ChatFormatting.RED).withUnderlined(true).withClickEvent(
                //? if >= 1.21.5 {
                new net.minecraft.network.chat.ClickEvent.RunCommand("/superpower lastheart destroy")
                //?} else {
                /*new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND,"/superpower lastheart destroy")
                *///?}
            ))));
        return 1;
    }

    static long remainingMillis(Superpower power, WildLifeConfig config) {
        long wait = Math.max(0L, config.SUPERPOWER_GUIDES_DELAY.get()) * 1000L;
        return Math.max(0L, wait - Math.max(0L, SuperpowerCooldownService.now() - power.getAssignedAt()));
    }

    static String countdown(long remaining) {
        long seconds = (remaining + 999L) / 1000L;
        return (seconds / 60) + "m " + (seconds % 60) + "s";
    }

    static boolean canNotify(ServerPlayer player, Superpower power, WildLifeConfig config) {
        return player != null && power.getSuperpower().isGardenPower()
                && config.SUPERPOWER_GUIDES_ENABLED.get()
                && player.isAlive() && !player.isSpectator()
                && ((IPlayer) player).ls$isAlive() && !((IPlayer) player).ls$isWatcher();
    }

    private static int fail(ServerPlayer player, String message) {
        player.sendSystemMessage(Component.literal(message));
        return 0;
    }

    private static ItemStack createBook(Guide guide) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        //? if >= 1.20.5 {
        List<Filterable<Component>> pages = guide.pages().stream()
                .map(page -> Filterable.<Component>passThrough(formatPage(page, guide.color()))).toList();
        book.set(DataComponents.CUSTOM_NAME, formatPage(guide.title(), guide.color()));
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(
                Filterable.passThrough(guide.title()), "Garden Superpowers", 0, pages, true));
        //?} else {
        /*CompoundTag tag = book.getOrCreateTag();
        CompoundTag display = new CompoundTag();
        display.putString("Name", legacyPage(guide.title(), guide.color()).toString());
        tag.put("display", display);
        tag.putString("title", guide.title());
        tag.putString("author", "Garden Superpowers");
        tag.putInt("generation", 0);
        tag.putBoolean("resolved", true);
        ListTag pages = new ListTag();
        for (String page : guide.pages()) {
            pages.add(StringTag.valueOf(legacyPage(page, guide.color()).toString()));
        }
        tag.put("pages", pages);
        *///?}
        return book;
    }

    private static Guide guide(String title, ChatFormatting color, String holder, String reason, String... pages) {
        java.util.ArrayList<String> chapters = new java.util.ArrayList<>();
        chapters.add(title + "\n\nFor " + holder + "\n\n" + reason);
        chapters.addAll(List.of(pages));
        return new Guide(title, color, chapters);
    }

    private static String chapter(String title, String body) { return title + "\n\n" + body; }
    private static String number(double value) { return java.math.BigDecimal.valueOf(value).stripTrailingZeros().toPlainString(); }
    private static String time(int seconds) {
        int duration = Math.max(1, seconds);
        return duration >= 60 && duration % 60 == 0 ? (duration / 60) + "m" : duration + "s";
    }
    private static String hearts(double hp) { return number(Math.max(0.0, hp) / 2.0) + " hearts"; }

    private static final java.util.regex.Pattern EMPHASIS = java.util.regex.Pattern.compile("(?m)Red players|(?<=^|• )(Duration|Range|Cooldown|Healing|Radius|Dash cooldown|Form duration|Hostile|Passive|Player|Starved|Hungry|Satisfied|Bloodthirsty|Frenzy|Base decay|Decay curve|Dragon|Cat|Axolotl|Beegs|Phantom|Fox|Blaze|Creeper|Skeleton|Zombie|Spider|Enderman|Slime|Witch|Chicken|Squid|Summon duration|Per-mob cooldown|Most active summon abilities|Link range|Partner change|Guard cooldown|Uptime|Gift chest|Guests|You|Sanctuary recovery|Egguh cooldown|Loot cooldown):|(?<![A-Za-z0-9])(?:[+]?\\d+(?:\\.\\d+)?(?:-\\d+(?:\\.\\d+)?)?(?:%|s|m)?|(?:IV|III|II)(?![A-Za-z]))");
    private record Run(String text, ChatFormatting color, boolean bold) {}

    private static List<Run> runs(String page, ChatFormatting color) {
        java.util.ArrayList<Run> result = new java.util.ArrayList<>();
        int split = page.indexOf('\n');
        if (split < 0) split = page.length();
        String heading = page.substring(0, split);
        ChatFormatting accent = heading.equals("Angel") ? ChatFormatting.LIGHT_PURPLE : heading.equals("Demon") ? ChatFormatting.DARK_RED : color;
        switch (heading) {
            case "Fallen Angel" -> titleRuns(result, "Fallen ", ChatFormatting.DARK_RED, "Angel", ChatFormatting.WHITE);
            case "Bloodlust" -> titleRuns(result, "Blood", ChatFormatting.DARK_RED, "lust", ChatFormatting.RED);
            case "Spirit Blossom" -> titleRuns(result, "Spirit ", ChatFormatting.GRAY, "Blossom", ChatFormatting.LIGHT_PURPLE);
            case "Dungeon Master" -> titleRuns(result, "Dungeon ", ChatFormatting.DARK_GRAY, "Master", ChatFormatting.DARK_PURPLE);
            case "Wildheart" -> titleRuns(result, "Wild", ChatFormatting.DARK_GREEN, "heart", ChatFormatting.GOLD);
            case "Life Link" -> titleRuns(result, "Life ", ChatFormatting.DARK_GREEN, "Link", ChatFormatting.GREEN);
            case "Egguh Sanctuary" -> titleRuns(result, "Egguh ", ChatFormatting.DARK_PURPLE, "Sanctuary", ChatFormatting.LIGHT_PURPLE);
            default -> result.add(new Run(heading, accent, true));
        }
        String body = page.substring(split);
        if (body.startsWith("\n\nFor ")) {
            int end = body.indexOf("\n\n", 2);
            if (end > 0) {
                result.add(new Run(body.substring(0, end), accent, true));
                body = body.substring(end);
            }
        }
        java.util.regex.Matcher matcher = EMPHASIS.matcher(body);
        int start = 0;
        while (matcher.find()) {
            if (matcher.start() > start) result.add(new Run(body.substring(start, matcher.start()), ChatFormatting.BLACK, false));
            result.add(new Run(matcher.group(), matcher.group().equals("Red players") ? ChatFormatting.RED : matcher.group(1) != null ? ChatFormatting.BLACK : accent, true));
            start = matcher.end();
        }
        if (start < body.length()) {
            String tail=body.substring(start), closing="When your name is red, the choice to betray your partner is yours.";
            if(tail.endsWith(closing)) { result.add(new Run(tail.substring(0,tail.length()-closing.length()),ChatFormatting.BLACK,false)); result.add(new Run(closing,ChatFormatting.BLACK,true)); }
            else result.add(new Run(tail, ChatFormatting.BLACK, false));
        }
        return result;
    }

    private static void titleRuns(List<Run> runs, String first, ChatFormatting firstColor, String second, ChatFormatting secondColor) {
        runs.add(new Run(first, firstColor, true));
        runs.add(new Run(second, secondColor, true));
    }

    private static Component formatPage(String page, ChatFormatting color) {
        MutableComponent result = Component.literal("").withStyle(style -> style.withItalic(false));
        for (Run run : runs(page, color)) {
            result.append(Component.literal(run.text()).withStyle(style -> style.withColor(run.color()).withBold(run.bold())));
        }
        return result;
    }

    //? if < 1.20.5 {
    /*private static JsonObject legacyPage(String page, ChatFormatting color) {
        JsonObject root = new JsonObject();
        root.addProperty("text", "");
        root.addProperty("italic", false);
        JsonArray extra = new JsonArray();
        for (Run run : runs(page, color)) {
            JsonObject part = new JsonObject();
            part.addProperty("text", run.text());
            part.addProperty("color", run.color().getName());
            part.addProperty("bold", run.bold());
            extra.add(part);
        }
        root.add("extra", extra);
        return root;
    }
    *///?}

    private static Guide describe(Superpowers power, WildLifeConfig c, String holder) {
        return switch (power) {
            case CHECKPOINT -> guide("Checkpoint", ChatFormatting.GOLD, holder, "For exploration, strategy and always having a way back.",
                    chapter("Introduction", "Save a position and return to it later. Checkpoint lets you explore, take risks and retreat to safety."),
                    chapter("How To Use", "Press your Superpower key on safe, solid ground to save your position. Press again to return before the checkpoint expires."),
                    chapter("Your HUD", "While saved, you gain Speed I. Your HUD shows the time left, distance, direction and saved coordinates. Use it to find your way back."),
                    chapter("Power Settings", "Duration: " + time(c.SUPERPOWER_CHECKPOINT_DURATION.get()) + "\nRange: " + Math.max(1, c.SUPERPOWER_CHECKPOINT_RANGE.get()) + " blocks\nCooldown: " + time(c.SUPERPOWER_COOLDOWN_CHECKPOINT.get()) + "\n\nCooldown starts when the checkpoint ends."),
                    chapter("Recall Rules", "Recall needs a safe, loaded destination in the same dimension. Being mounted or out of range prevents recall. Changing dimension invalidates the checkpoint."),
                    chapter("Restoring Vitals", c.SUPERPOWER_CHECKPOINT_RESTORE_VITALS.get() ? "Recall restores your saved health, hunger and saturation. It also clears your fall distance. Your inventory is not rewound." : "Recall clears your fall distance, but health, hunger, saturation and inventory are not rewound."));
            case FALLEN_ANGEL -> guide("Fallen Angel", ChatFormatting.DARK_RED, holder, "For chaotic adventures and the duality of angels and demons.",
                    chapter("Introduction", "Transform into one of two randomly chosen forms: a healing Angel or a flying Demon. Each offers a different way to face danger."),
                    chapter("How To Use", "Press your Superpower key to randomly become an Angel or Demon. Each activation chooses a new form."),
                    chapter("Angel", "• Jump Boost II\n• Slow Falling\n• Heal yourself and nearby eligible players on activation\n\nHealing: " + hearts(c.SUPERPOWER_FALLEN_ANGEL_HEAL.get()) + "\nRadius: " + Math.max(0, c.SUPERPOWER_FALLEN_ANGEL_HEAL_RADIUS.get()) + " blocks"),
                    chapter("Demon", "• Creative-style flight\n• Night Vision\n• Press power again to dash where you look\n\nDash cooldown: " + time(c.SUPERPOWER_FALLEN_ANGEL_DASH_COOLDOWN.get())),
                    chapter("Power Settings", "Form duration: " + time(c.SUPERPOWER_FALLEN_ANGEL_DURATION.get()) + "\nCooldown: " + time(c.SUPERPOWER_COOLDOWN_FALLEN_ANGEL.get()) + "\n\nYour form survives dimension changes. Cooldown begins when it ends. Slow Falling helps a Demon land."));
            case BLOODLUST -> guide("Bloodlust", ChatFormatting.DARK_RED, holder, "For an adventurous fighting spirit and adapting to danger.",
                    chapter("Introduction", "Bloodlust is a passive power that rewards fighting. Keep your blood meter high to gain buffs, or suffer penalties as it drains."),
                    chapter("The Blood Meter", "A passive blood meter starts at 50%. Credited kills fill it. It drains over time, increasingly quickly above 50%. The HUD updates automatically."),
                    chapter("Kill Rewards", "Hostile: +" + number(c.SUPERPOWER_BLOODLUST_HOSTILE_GAIN.get()) + "%\nPassive: +" + number(c.SUPERPOWER_BLOODLUST_PASSIVE_GAIN.get()) + "%\nPlayer: +" + number(c.SUPERPOWER_BLOODLUST_PLAYER_GAIN.get()) + "%\n\nOnly justified player kills count (not green-on-green violence)."),
                    chapter("Kill Restrictions", "Passive mobs grant at most 10% per minute. Tamed pets and Garden summons do not count."),
                    chapter("Low Blood", "Starved: 0-19%\n• Weakness, Slowness, Hunger\n\nHungry: 20-39%\n• Weakness\n\nSatisfied: 40-59%\n• No extra effects"),
                    chapter("High Blood", "Bloodthirsty: 60-79%\n• Speed I\n\nFrenzy: 80-100%\n• Speed I\n• Resistance I"),
                    chapter("Frenzy And Reset", "While already in Frenzy, a hostile or justified player kill heals up to " + hearts(c.SUPERPOWER_BLOODLUST_FRENZY_HEAL.get()) + ". The meter resets to 50% on death. It pauses while offline or ineligible."),
                    chapter("Decay Settings", "Base decay: " + number(c.SUPERPOWER_BLOODLUST_DECAY.get()) + "% per minute.\nDecay curve: " + number(c.SUPERPOWER_BLOODLUST_DECAY_CURVE.get()) + "\n\nThe higher the meter above 50%, the faster the extra decay."));
            case SPIRIT_BLOSSOM -> guide("Spirit Blossom", ChatFormatting.LIGHT_PURPLE, holder, "For the love of gacha, collecting characters and discovering abilities. Plus, a little tribute to Beegs ♥",
                    chapter("Introduction", "Call on a spirit whose abilities suit your current situation. Different spirits help you escape danger, recover or travel."),
                    chapter("How To Use", "Press your Superpower key to call the spirit suited to your current situation. The HUD previews which spirit is available."),
                    chapter("Dragon And Cat", "Dragon: burning or in lava. Extinguishes you, grants Fire Resistance and Speed II.\n\nCat: falling more than 2 blocks. Night Vision, Speed I and Feather Falling IV-like protection."),
                    chapter("Axolotl And Beegs", "Axolotl: in water. Refills air, grants Water Breathing and Dolphin's Grace.\n\nBeegs: recently damaged. Summons Beegs, grants Resistance I and heals up to " + hearts(c.SUPERPOWER_SPIRIT_BLOSSOM_BEEGS_HEAL.get()) + "."),
                    chapter("Phantom And Fox", "Phantom: underground, at least 8 blocks below the local surface. Night Vision and brief Invisibility.\n\nFox: otherwise. Speed II and Jump Boost II."),
                    chapter("Spirit Priority", "Spirits are selected in the order listed: Dragon, Cat, Axolotl, Beegs, Phantom, Fox. Beegs requires damage within " + time(c.SUPERPOWER_SPIRIT_BLOSSOM_DAMAGE_WINDOW.get()) + ". You cannot hurt your own Beegs."),
                    chapter("Power Settings", "Duration: " + time(c.SUPERPOWER_SPIRIT_BLOSSOM_DURATION.get()) + "\nCooldown: " + time(c.SUPERPOWER_COOLDOWN_SPIRIT_BLOSSOM.get()) + "\n\nCooldown begins when your spirit ends. Phantom invisibility lasts at most 6 seconds."));
            case DUNGEON_MASTER -> guide("Dungeon Master", ChatFormatting.DARK_PURPLE, holder, "For fantasy, planning ahead and taking a proactive approach.",
                    chapter("Introduction", "Build a collection of summonable mobs by defeating them. Each has unique abilities, but you can summon only one companion at a time."),
                    chapter("Unlocking Summons", "Defeat supported mobs to unlock their summon. Previous kills count too. Press your Superpower key to open the summon menu. Choose an unlocked mob that is ready."),
                    chapter("Menu Fallback", "If the menu will not open, use /dungeon list to see your summons, /dungeon summon <mob> to summon one, or /dungeon dismiss to dismiss it."),
                    chapter("Your Companion", "Only one summon at a time. Your companion follows you and may attack threats. Some summons have active abilities; others work automatically. Sneak + power key to dismiss."),
                    chapter("Combat Summons", "Blaze: ranged fire\nCreeper: explosive retaliation\nSkeleton: ranged attack\nZombie: melee bodyguard\n\nThese summons act automatically."),
                    chapter("Travel Summons", "Spider: press power nearby to mount or dismount; ride up walls.\n\nEnderman: press power to teleport or swap."),
                    chapter("Support Summons", "Slime: launch with landing protection.\n\nWitch: heal 2 hearts and slow enemies.\n\nChicken: reduces fall damage by 48% while summoned."),
                    chapter("Squid", "Squid: summon near open water. Dolphin’s Grace stays active while summoned."),
                    chapter("Power Settings", "Summon duration: " + time(c.SUPERPOWER_DUNGEON_MASTER_DURATION.get()) + "\nPer-mob cooldown: " + time(c.SUPERPOWER_COOLDOWN_DUNGEON_MASTER.get()) + "\nMost active summon abilities: 10s cooldown.\n\nUnlocked mobs persist in this world."));
            case LIFE_LINK -> guide("Life Link", ChatFormatting.DARK_GREEN, holder, "For a gentle, supportive playstyle and looking after a partner.",
                    chapter("Introduction", "Bond with another player to protect, heal and travel toward each other. Life Link rewards teamwork and staying close. Linked players cannot directly damage each other."),
                    chapter("Making A Bond", "Look at a living player within 16 blocks and press your Superpower key to bond. Sneak + power while looking at a new player to change partner."),
                    chapter("Loyalties", "Red players have no loyalties and cannot be chosen as partners. If your partner becomes red, your link automatically ends."),
                    chapter("Respawn Reunion", "After either partner respawns, both have " + Math.max(1,c.SUPERPOWER_LIFE_LINK_REUNION_DURATION.get()) + " seconds to click the private chat invitation and teleport to the other. Each may use the invitation once."),
                    chapter("Partner Dash", "While bonded, press the power key normally to dash toward your partner. They must be nearby and unobstructed. A link does not stack with another link."),
                    chapter("Healing Hug", "Both crouch while touching to heal each other by half a heart per second. Looking directly at your partner grants them Resistance I."),
                    chapter("Emergency Guard", "If either of you drops to 3 hearts or less, your remaining health may be redistributed evenly. This does not create health or guarantee survival from fatal hits."),
                    chapter("Bedtime", "When either partner sleeps, the other stands on their bed and repeatedly crouches. This accelerates the night in the Overworld and can heal you both."),
                    chapter("Power Settings", "Link range: " + Math.max(2, Math.min(64, c.SUPERPOWER_LIFE_LINK_RANGE.get())) + " blocks\nDash cooldown: " + time(c.SUPERPOWER_COOLDOWN_LIFE_LINK.get()) + "\nPartner change: " + time(c.SUPERPOWER_LIFE_LINK_CHANGE_COOLDOWN.get()) + "\nGuard cooldown: " + time(c.SUPERPOWER_LIFE_LINK_GUARD_COOLDOWN.get()) + "\n\nStay in the same dimension."));
            case WILDHEART -> guide("Wildheart", ChatFormatting.DARK_GREEN, holder, "For a love of animals, independence, adventure and looking after living creatures.",
                    chapter("Introduction", "Wildheart turns your animal adventures into Bond Energy. No pets are summoned, sacrificed or put at risk by your power."),
                    chapter("Building Your Bond", "New species: +" + c.SUPERPOWER_WILDHEART_DISCOVERY.get() + "% on your first interaction. Feeding, healing or attempting to tame with consumed animal food: +" + c.SUPERPOWER_WILDHEART_CARE.get() + "% per animal, once every 30s. Breeding food counts."),
                    chapter("Horseback Adventures", "Ride horses, donkeys or mules to collect +" + c.SUPERPOWER_WILDHEART_TRAVEL.get() + "% per 40 blocks travelled. Care and travel together give at most " + c.SUPERPOWER_WILDHEART_REPEAT_CAP.get() + "% per minute. New species are extra."),
                    chapter("Using Your Power", "Sneak + power to cycle your four abilities. Press power normally to use the selected ability. Your HUD shows energy, selection and cost. All abilities share a " + time(c.SUPERPOWER_WILDHEART_COOLDOWN.get()) + " cooldown."),
                    chapter("Mahonia And Ninus", "Mahonia's Freedom: Speed II and Jump Boost II for " + time(c.SUPERPOWER_WILDHEART_FREEDOM_DURATION.get()) + " (" + c.SUPERPOWER_WILDHEART_FREEDOM_COST.get() + "%).\n\nNinus' Escape: Leap from solid ground with Slow Falling for " + time(c.SUPERPOWER_WILDHEART_ESCAPE_DURATION.get()) + " (" + c.SUPERPOWER_WILDHEART_ESCAPE_COST.get() + "%)."),
                    chapter("Ruddie & Bailey", "Ruddie & Bailey's Instinct: Resistance I for " + time(c.SUPERPOWER_WILDHEART_GUARD_DURATION.get()) + " and Night Vision for " + time(c.SUPERPOWER_WILDHEART_NIGHT_VISION_DURATION.get()) + " (" + c.SUPERPOWER_WILDHEART_GUARD_COST.get() + "%)."),
                    chapter("Veterinarian's Touch", "Heal each animal within " + c.SUPERPOWER_WILDHEART_HEAL_RADIUS.get() + " blocks by " + hearts(c.SUPERPOWER_WILDHEART_HEAL_AMOUNT.get()) + " (" + c.SUPERPOWER_WILDHEART_HEAL_COST.get() + "%). Seeing an animal recover heals you for " + number(c.SUPERPOWER_WILDHEART_HEAL_SELF_RATIO.get() * 100) + "% of the largest actual heal given. Other players are unaffected. At least one animal must recover."),
                    chapter("Finale And Recovery", "Your meter starts at " + c.SUPERPOWER_WILDHEART_INITIAL.get() + "% and does not decay. Bond Energy and species discoveries survive ordinary deaths and logout while assigned. During the Garden finale, gain " + c.SUPERPOWER_WILDHEART_FINALE_GAIN.get() + "% every 5s, even away from your animals."));
            case EGGUH -> guide("Egguh Sanctuary", ChatFormatting.LIGHT_PURPLE, holder, "For creating a safe space, caring for others and our egguh joke.",
                    chapter("Introduction", "Create a temporary egguh where you and your guests can recover. It can also offer gifts and grant you a random blessing."),
                    chapter("Summoning", "Press power on solid ground with clear space. Your egguh appears facing you. Green HUD means placement is ready.\n\nUptime: " + time(c.SUPERPOWER_EGGUH_DURATION.get()) + "\nGift chest: +30s\nSneak + power to dismiss."),
                    chapter("Portable Blessing", "Sneak + power with no active egguh to gain a personal random blessing without placing blocks. No guests or loot. Shares the egguh cooldown."),
                    chapter("Sanctuary Effects", "Guests:\n• Resistance I\n• Half a heart every 3s\n• 1 food and saturation every 4s"),
                    chapter("Holder Recovery", "You:\n• Resistance II\n• Half a heart every 1.5s\n• 1 food and saturation every 2s"),
                    chapter("Gift Chest", "When loot is ready, a chest appears as a gift for you or your guests. You decide who can open it. Guests request access by interacting with the chest."),
                    chapter("Gift Access", "Approve or deny requests using the chat buttons. Denied guests cannot retry for this egguh.\n\nLoot comes in four rarity tiers: Common, Rare, Epic and Legendary."),
                    chapter("Power Settings", "Sanctuary recovery: " + time(c.SUPERPOWER_EGGUH_DURATION.get()) + "\nEgguh cooldown: " + time(c.SUPERPOWER_COOLDOWN_EGGUH.get()) + "\nLoot cooldown: " + time(c.SUPERPOWER_EGGUH_LOOT_COOLDOWN.get()) + "\n\nGift egguhs remain 30s longer for collection."),
                    chapter("Utility Blessings", "Spawning an egguh grants a random blessing, such as:\n• Speed\n• Night Vision\n• Fire Resistance\n• Water Breathing"),
                    chapter("Other Blessings", "• Haste\n• Dolphin's Grace\n• Absorption\n• Feather Falling\n• Thorns\n• Knockback Resistance\n\nLoot rarity and enchantment restrictions affect the pool."),
                    chapter("Blessing Duration", "Blessings usually last 30s (Haste and Thorns 15s), with 30s extra when loot is generated. Watch the HUD and collect gifts before the egguh disappears."));
            default -> null;
        };
    }
}
