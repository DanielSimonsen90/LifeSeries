package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers;

import net.mat0u5.lifeseries.compatibilities.CompatibilityManager;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.superpower.*;
import net.mat0u5.lifeseries.utils.other.OtherUtils;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public enum Superpowers {
    NULL,

    TIME_CONTROL,
    CREAKING,
    WIND_CHARGE,
    ASTRAL_PROJECTION,
    SUPER_PUNCH,
    MIMICRY,
    TELEPORTATION,
    LISTENING,
    SHADOW_PLAY,
    FLIGHT,
    PLAYER_DISGUISE,
    ANIMAL_DISGUISE,
    TRIPLE_JUMP,
    INVISIBILITY,
    SUPERSPEED,
    NECROMANCY,
    FALLEN_ANGEL,
    SPIRIT_BLOSSOM,
    CHECKPOINT,
    DUNGEON_MASTER,
    BLOODLUST,
    LIFE_LINK,
    EGGUH,
    WILDCARD,
    WILDHEART;

    @Nullable
    public Superpower getInstance(ServerPlayer player) {
        if (this == WILDHEART) return new Wildheart(player);
        if (this == WILDCARD) return new WildcardPower(player);
        if (this == LIFE_LINK) return new LifeLink(player);
        if (this == EGGUH) return new Egguh(player);
        if (this == DUNGEON_MASTER) return new DungeonMaster(player);
        if (this == SPIRIT_BLOSSOM) return new SpiritBlossom(player);
        if (this == BLOODLUST) return new Bloodlust(player);
        if (this == FALLEN_ANGEL) return new FallenAngel(player);
        if (this == CHECKPOINT) return new Checkpoint(player);
        if (this == ASTRAL_PROJECTION) return new AstralProjection(player);
        if (this == PLAYER_DISGUISE) return new PlayerDisguise(player);
        if (this == ANIMAL_DISGUISE) return new AnimalDisguise(player);
        if (this == SUPER_PUNCH) return new SuperPunch(player);
        if (this == MIMICRY) return new Mimicry(player);
        if (this == TELEPORTATION) return new Teleportation(player);
        if (this == SHADOW_PLAY) return new ShadowPlay(player);
        if (this == INVISIBILITY) return new Invisibility(player);
        if (this == TRIPLE_JUMP) return new TripleJump(player);
        if (this == SUPERSPEED) return new Superspeed(player);
        if (this == NECROMANCY) return new Necromancy(player);
        //? if >= 1.20.3 {
        if (this == TIME_CONTROL) return new TimeControl(player);
        //?}
        //? if >= 1.21 {
        if (this == WIND_CHARGE) return new WindCharge(player);
        //?}
        //? if >= 1.21.2 {
        if (this == CREAKING) return new CreakingPower(player);
        if (this == FLIGHT) return new Flight(player);
        //?}
        if (CompatibilityManager.voicechatLoaded()) {
            if (this == LISTENING) return new Listening(player);
        }
        return null;
    }

    public boolean isGardenPower() {
        return switch (this) {
            case FALLEN_ANGEL, SPIRIT_BLOSSOM, CHECKPOINT, DUNGEON_MASTER, BLOODLUST, LIFE_LINK, EGGUH, WILDCARD, WILDHEART -> true;
            default -> false;
        };
    }

    /** Whether the power does nothing unless another living player can be targeted by it. */
    public boolean requiresOtherPlayer() {
        return switch (this) {
            case SUPER_PUNCH, MIMICRY, LISTENING, PLAYER_DISGUISE, LIFE_LINK, CREAKING -> true;
            default -> false;
        };
    }

    // Enable each entry only in the same change that adds its factory.
    public boolean isGardenImplemented() {
        return this == CHECKPOINT || this == FALLEN_ANGEL || this == BLOODLUST || this == SPIRIT_BLOSSOM || this == DUNGEON_MASTER || this == EGGUH || this == LIFE_LINK || this == WILDCARD || this == WILDHEART;
    }

    public String getString() {
        return this.toString().toLowerCase(Locale.ROOT);
    }

    public String title() {
        if (this == EGGUH) return "Egguh Sanctuary";
        return OtherUtils.titleCase(getString());
    }

    public String description() {
        return switch (this) {
            case TIME_CONTROL -> "Press power to briefly slow the world.";
            case CREAKING -> "Press power to summon friendly Creakings.";
            case WIND_CHARGE -> "Toggle a wind-charge and mace kit with fall protection.";
            case ASTRAL_PROJECTION -> "Toggle a spectator projection while leaving your body behind.";
            case SUPER_PUNCH -> "Toggle powerful knockback and the ability to ride other players.";
            case TELEPORTATION -> "Look at a destination to teleport, or a player to swap places.";
            case LISTENING -> "Toggle and look toward a distant location to listen through voice chat.";
            case SHADOW_PLAY -> "Press power to blind nearby players and briefly become invisible.";
            case FLIGHT -> "Press power to launch into elytra-style flight.";
            case PLAYER_DISGUISE -> "Look at another player and activate to copy their appearance.";
            case ANIMAL_DISGUISE -> "Toggle an animal disguise; look at a mob to choose its form.";
            case TRIPLE_JUMP -> "Toggle the ability to jump again in midair.";
            case INVISIBILITY -> "Toggle invisibility.";
            case SUPERSPEED -> "Toggle increased movement speed at the cost of hunger.";
            case NECROMANCY -> "Press power to temporarily resurrect eliminated players as allies.";
            case FALLEN_ANGEL -> "Transform randomly into a healing Angel or a flying Demon.";
            case SPIRIT_BLOSSOM -> "Call the spirit suited to your current situation.";
            case CHECKPOINT -> "Create a checkpoint and recall before it expires.";
            case DUNGEON_MASTER -> "Open the summon menu; defeat supported mobs to unlock companions.";
            case BLOODLUST -> "Kill mobs and justified players to fill your passive blood meter.";
            case LIFE_LINK -> "Look at a player and bond to protect, heal and travel toward them.";
            case WILDHEART -> "Care for animals to earn Bond Energy; sneak + power to select a survival ability, press power to use it.";
            case EGGUH -> "Summon a recovery sanctuary, or sneak and activate for a portable blessing.";
            default -> "Use your superpower key to activate your current power.";
        };
    }

    public int getIndex() {
        return this.ordinal();
    }

    public static Superpowers getFromIndex(int index) {
        for (Superpowers power : Superpowers.values()) {
            if (power.getIndex() == index) return power;
        }
        return Superpowers.NULL;
    }

    public static List<Superpowers> getImplemented() {
        List<Superpowers> result = getAll();
        if (!CompatibilityManager.voicechatLoaded()) {
            result.remove(LISTENING);
        }
        return result;
    }

    public static List<String> getImplementedStr() {
        List<String> result = new ArrayList<>();
        for (Superpowers superpower : getImplemented()) {
            result.add(superpower.getString());
        }
        result.sort(String::compareTo);
        return result;
    }

    public static List<Superpowers> getAll() {
        List<Superpowers> result = new ArrayList<>(List.of(Superpowers.values()));
        result.remove(NULL);
        result.removeIf(power -> power.isGardenPower() && !power.isGardenImplemented());
        //? if < 1.20.3 {
        /*result.remove(TIME_CONTROL);
        *///?}
        //? if < 1.21 {
        /*result.remove(WIND_CHARGE);
        *///?}
        //? if < 1.21.2 {
        /*result.remove(CREAKING);
        result.remove(FLIGHT);
        *///?}
        return result;
    }

    public static List<String> getAllStr() {
        List<String> result = new ArrayList<>();
        for (Superpowers superpower : getAll()) {
            result.add(superpower.getString());
        }
        result.sort(String::compareTo);
        return result;
    }

    public static Superpowers fromString(String superpower) {
        try {
            return Enum.valueOf(Superpowers.class, superpower.toUpperCase(Locale.ROOT));
        } catch(Exception e) {}
        return Superpowers.NULL;
    }
}
