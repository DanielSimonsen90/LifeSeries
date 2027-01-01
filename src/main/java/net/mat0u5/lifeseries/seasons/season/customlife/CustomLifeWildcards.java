package net.mat0u5.lifeseries.seasons.season.customlife;

import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.config.CustomLifeProfileConfig;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.Wildcards;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.sponsors.SponsorGames;
import net.mat0u5.lifeseries.seasons.twist.CallbackRotation;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfileStore;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfiles;
import net.mat0u5.lifeseries.seasons.twist.TwistOwnership;
import net.mat0u5.lifeseries.seasons.twist.TwistSelection;

import java.io.IOException;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

import static net.mat0u5.matlib.MatLib.server;

/**
 * The Wild Life wildcards as Custom Life knows them: twists owned by the saved profile.
 * Turning one on or off edits that profile, so the choice applies to a running session and stays for later ones.
 */
public final class CustomLifeWildcards {
    private static final Map<Wildcards, String> TWISTS = Collections.unmodifiableMap(new EnumMap<>(Map.of(
            Wildcards.SIZE_SHIFTING, CustomLifeSizeShifting.ID,
            Wildcards.HUNGER, CustomLifeHunger.ID,
            Wildcards.SNAILS, CustomLifeSnails.ID,
            Wildcards.TIME_DILATION, CustomLife.TIME_DILATION,
            Wildcards.TRIVIA, CustomLifeTrivia.ID,
            Wildcards.MOB_SWAP, CustomLifeMobSwap.ID,
            Wildcards.SUPERPOWERS, CustomLifeSuperpowers.ID,
            Wildcards.CALLBACK, CallbackRotation.ID,
            Wildcards.SPONSOR_GAMES, SponsorGames.CUSTOM_ID)));

    private CustomLifeWildcards() {}

    /** Every wildcard this Minecraft version can run. */
    public static List<Wildcards> available() {
        return TWISTS
                .keySet()
                .stream()
                .filter(wildcard -> CustomLife.allowedModes(TWISTS.get(wildcard)).contains(TwistOwnership.PERSISTENT))
                .toList();
    }

    /** Wildcards running now, or outside a session the ones that are on from the start. */
    public static List<Wildcards> active() {
        var session = LifeSeries.currentSession;
        var running = session.statusStarted() || session.statusPaused()
                ? session.getTwistRuntime().manager().activeIds()
                : savedSelection().persistent();

        return available()
                .stream()
                .filter(wildcard -> running.contains(TWISTS.get(wildcard)))
                .toList();
    }

    /** Wildcards that are not permanently on, so activating them changes something. */
    public static List<Wildcards> activatable() {
        var persistent = savedSelection().persistent();

        return available()
                .stream()
                .filter(wildcard -> !persistent.contains(TWISTS.get(wildcard)))
                .toList();
    }

    /** Wildcards that are permanently on or in the rotation pool. */
    public static List<Wildcards> deactivatable() {
        var ownership = savedSelection().ownership();

        return available()
                .stream()
                .filter(wildcard -> ownership.getOrDefault(TWISTS.get(wildcard), TwistOwnership.DISABLED) != TwistOwnership.DISABLED)
                .toList();
    }

    /**
     * Saves the given ownership for the wildcards and applies it to a running session.
     *
     * @throws IllegalStateException when no profile is saved yet, or the edit cannot be applied right now.
     * @throws IllegalArgumentException when the resulting profile is invalid, such as an emptied rotation pool.
     */
    public static void setOwnership(
            BooleanSupplier canApply,
            Collection<Wildcards> wildcards,
            TwistOwnership mode) throws IOException {
        var profiles = profiles();
        var saved = read(profiles);
        var desired = saved.profile();
        var ownership = new LinkedHashMap<>(desired.selection().ownership());
        wildcards.forEach(wildcard -> ownership.put(TWISTS.get(wildcard), mode));

        var edited = new CustomLifeProfile(
                desired.schemaVersion(),
                desired.id(),
                new TwistSelection(ownership),
                desired.rotation(),
                desired.settings());
        CustomLifeEditor.apply(canApply, profiles, saved.revision(), edited);
    }

    private static TwistSelection savedSelection() {
        try {
            return read(profiles()).profile().selection();
        } catch (IOException | IllegalStateException unavailable) {
            return new TwistSelection(Map.of());
        }
    }

    private static CustomLifeProfiles profiles() throws IOException {
        return CustomLifeProfileConfig.profiles(server);
    }

    private static CustomLifeProfileStore.SavedProfile read(CustomLifeProfiles profiles) throws IOException {
        return profiles
                .read()
                .orElseThrow(() -> new IllegalStateException("No saved Custom Life profile. Set one up with /custom-life gui"));
    }
}
