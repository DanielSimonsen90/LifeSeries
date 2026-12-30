package net.mat0u5.lifeseries.seasons.season.customlife;

import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.config.CustomLifeProfileConfig;
import net.mat0u5.lifeseries.network.LifeSeriesNetworkHandlerServer;
import net.mat0u5.lifeseries.network.packets.simple.SimplePackets;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.InBetweenManager;
import net.mat0u5.lifeseries.seasons.season.secretlife.CustomSecretTasks;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfileChanges;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfileCodec;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfileStore;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfiles;
import net.mat0u5.lifeseries.seasons.twist.EditorAction;
import net.mat0u5.lifeseries.seasons.twist.EditorActionType;
import net.mat0u5.lifeseries.seasons.twist.EditorRequestType;
import net.mat0u5.lifeseries.seasons.twist.EditorReview;
import net.mat0u5.lifeseries.seasons.twist.EditorSetting;
import net.mat0u5.lifeseries.seasons.twist.EditorSettingKind;
import net.mat0u5.lifeseries.seasons.twist.EditorState;
import net.mat0u5.lifeseries.seasons.twist.EditorTwist;
import net.mat0u5.lifeseries.seasons.twist.TwistOwnership;
import net.mat0u5.lifeseries.seasons.twist.TwistSelection;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.mat0u5.lifeseries.utils.other.OtherUtils;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.mat0u5.matlib.utils.player.PermissionManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import static net.mat0u5.matlib.MatLib.server;

/** Server side of the Custom Life executor GUI. Every request is validated here, whatever the client showed. */
public final class CustomLifeEditor {
    private static final String DEFAULT_PROFILE_ID = "custom";

    private CustomLifeEditor() {}

    /** Saves a profile, applying it to the running game when Custom Life is selected. */
    public static CustomLifeProfileStore.SavedProfile apply(
            BooleanSupplier canApply,
            CustomLifeProfiles profiles,
            long revision,
            CustomLifeProfile desired) throws IOException {
        CustomLife.validateBindings(desired);
        if (!(LifeSeries.currentSeason instanceof CustomLife custom)) {
            return profiles.saveDesired(canApply, revision, desired);
        }

        var saved = profiles.apply(canApply, revision, desired, (previous, next) -> custom.applyLive(next));
        PlayerUtils.getAllPlayers().forEach(LifeSeriesNetworkHandlerServer::tryKickFailedHandshake);
        refreshCommands();
        return saved;
    }

    public static void chooseObjective(
            BooleanSupplier canApply,
            CustomLifeProfiles profiles,
            String objective) throws IOException {
        CustomLife custom = requireCustomLife();
        var saved = profiles
                .read()
                .orElseThrow(() -> new IllegalStateException("No saved Custom Life profile"));
        var desired = custom.chooseObjective(saved.profile(), objective);
        profiles.apply(canApply, saved.revision(), desired, (previous, next) -> custom.applyLive(next));
        refreshCommands();
    }

    /** Which commands exist depends on the enabled twists. */
    private static void refreshCommands() {
        PlayerUtils.getAllPlayers().forEach(server.getCommands()::sendCommands);
    }

    /**
     * Opens the GUI in place of a session start that cannot work yet, because Custom Life has no saved profile.
     * Returns false when the start should go ahead, or report its own failure.
     */
    public static boolean openIfUnconfigured(ServerPlayer player) {
        if (player == null || !(LifeSeries.currentSeason instanceof CustomLife)) return false;
        else if (!LifeSeriesNetworkHandlerServer.wasHandshakeSuccessful(player)) return false;
        try {
            if (CustomLifeProfileConfig.profiles(server).read().isPresent()) return false;
        } catch (IOException | IllegalStateException failure) {
            return false;
        }
        sendState(player);
        ((IPlayer) player).ls$message(Component.literal(
                "Custom Life is not set up yet. Apply your twists, then run /session start again."));
        return true;
    }

    /** Opens the GUI, or refreshes it when it is already open. */
    public static void sendState(ServerPlayer player) {
        try {
            var profiles = CustomLifeProfileConfig.profiles(server);
            SimplePackets.CUSTOM_LIFE_EDITOR_STATE.sendToClient(state(profiles).encode(), player);
        } catch (IOException | IllegalStateException failure) {
            ((IPlayer) player).ls$message(Component.literal("Custom Life: " + failure.getMessage()));
        }
    }

    /**
     * Handles one GUI request: the request type, followed by its arguments.
     * The caller has already checked that the player is an executor.
     */
    public static void handle(ServerPlayer player, List<String> request) {
        try {
            var profiles = CustomLifeProfileConfig.profiles(server);
            switch (EditorRequestType.valueOf(request.get(0))) {
                case OPEN -> sendState(player);
                case PREVIEW -> send(player, preview(profiles, Long.parseLong(request.get(1)), entries(request)));
                case APPLY -> {
                    var saved = apply(
                            () -> PermissionManager.isAdmin(player),
                            profiles,
                            Long.parseLong(request.get(1)),
                            CustomLifeProfileCodec.fromEntries(entries(request)));
                    send(player, new EditorReview(true, true, appliedLines(saved.revision())));
                    sendState(player);
                }
                case ACTION -> {
                    perform(player, profiles, EditorActionType.valueOf(request.get(1)), request.get(2));
                    sendState(player);
                }
            }
        } catch (IOException | IllegalArgumentException | IllegalStateException | IndexOutOfBoundsException failure) {
            reject(player, failure);
        } catch (RuntimeException failure) {
            LifeSeries.LOGGER.error("Custom Life GUI request failed", failure);
            reject(player, failure);
        }
    }

    private static List<String> appliedLines(long revision) {
        List<String> lines = new ArrayList<>();
        lines.add("Saved at revision " + revision);

        if (LifeSeries.currentSeason instanceof CustomLife && !LifeSeries.currentSession.statusStarted()) {
            lines.add("Run /session start when you are ready");
        }
        return lines;
    }

    private static void reject(ServerPlayer player, Exception failure) {
        send(player, new EditorReview(false, false, List.of(String.valueOf(failure.getMessage()))));
    }

    private static void send(ServerPlayer player, EditorReview review) {
        SimplePackets.CUSTOM_LIFE_EDITOR_REVIEW.sendToClient(review.encode(), player);
    }

    /** The profile entries of a preview or apply request, sent as {@code key=value} after the revision. */
    private static Map<String, String> entries(List<String> request) {
        Map<String, String> entries = new TreeMap<>();
        for (String line : request.subList(2, request.size())) {
            String[] parts = line.split("=", 2);
            if (parts.length == 2) entries.put(parts[0], parts[1]);
        }
        return entries;
    }

    private static EditorReview preview(CustomLifeProfiles profiles, long revision, Map<String, String> entries) {
        var candidate = CustomLifeProfileCodec.fromEntries(entries);
        var saved = profiles.read();
        List<String> errors = new ArrayList<>(profiles.validate(candidate));
        long savedRevision = saved.map(CustomLifeProfileStore.SavedProfile::revision).orElse(0L);

        if (revision != savedRevision) {
            errors.add("Profile changed since it was read. Discard your changes and make them again.");
        }
        if (errors.isEmpty()) {
            try {
                requireApplicable(candidate);
            } catch (IllegalArgumentException | IllegalStateException failure) {
                errors.add(failure.getMessage());
            }
        }
        if (!errors.isEmpty()) return new EditorReview(false, false, errors);

        Map<String, String> previous = saved
                .map(value -> CustomLifeProfileCodec.toEntries(value.profile()))
                .orElse(Map.of());
        List<String> lines = new ArrayList<>(CustomLifeProfileChanges.describe(previous, CustomLifeProfileCodec.toEntries(candidate)));

        if (lines.isEmpty()) lines.add("No changes");
        if (LifeSeries.currentSeason instanceof CustomLife) {
            saved.ifPresent(value -> lines.addAll(consequences(value.profile(), candidate)));
        }
        else lines.add("Custom Life is not selected: the profile is only saved");
        return new EditorReview(true, false, lines);
    }

    private static void requireApplicable(CustomLifeProfile candidate) {
        if (LifeSeries.currentSeason instanceof CustomLife custom) custom.requireLiveApplicable(candidate);
        else CustomLife.validateBindings(candidate);
    }

    /** What players lose when the new profile replaces the previous one. */
    private static List<String> consequences(CustomLifeProfile previous, CustomLifeProfile next) {
        List<String> lines = new ArrayList<>();

        if (removes(previous, next, CustomLifeInBetween.ID)) {
            lines.add("Warning: open In-Between visits end without a reward, and summons end");
        }
        if (removes(previous, next, CustomLifeTrivia.ID)) {
            lines.add("Warning: unanswered Trivia Bot visits are cancelled and Trivia trials end");
        }
        for (String strategy : List.of("scheduled", "nighttime", "in_between")) {
            if (keeps(previous, next, CustomLifeTrivia.ID) && turnsOff(previous, next, strategy)) {
                lines.add("Warning: " + strategy + " Trivia encounters are cancelled");
            }
        }
        if (removes(previous, next, CustomSecretTasks.ID)) {
            lines.add("Warning: Secret Task trials end");
        }
        if (removes(previous, next, CustomLifeSuperpowers.ID)) {
            lines.add("Warning: rolled superpowers are removed");
        }
        return lines;
    }

    private static boolean selects(CustomLifeProfile profile, String twist) {
        return profile.selection().ownership().getOrDefault(twist, TwistOwnership.DISABLED) != TwistOwnership.DISABLED;
    }

    private static boolean removes(CustomLifeProfile previous, CustomLifeProfile next, String twist) {
        return selects(previous, twist) && !selects(next, twist);
    }

    private static boolean keeps(CustomLifeProfile previous, CustomLifeProfile next, String twist) {
        return selects(previous, twist) && selects(next, twist);
    }

    private static boolean turnsOff(CustomLifeProfile previous, CustomLifeProfile next, String strategy) {
        return triviaStrategy(previous, strategy) && !triviaStrategy(next, strategy);
    }

    private static boolean triviaStrategy(CustomLifeProfile profile, String strategy) {
        var settings = profile.settings().getOrDefault(CustomLifeTrivia.ID, Map.of());
        return !(settings.get(strategy) instanceof CustomLifeProfile.Flag flag) || flag.value();
    }

    private static void perform(
            ServerPlayer executor,
            CustomLifeProfiles profiles,
            EditorActionType type,
            String argument) throws IOException {
        switch (type) {
            case OBJECTIVE -> chooseObjective(() -> PermissionManager.isAdmin(executor), profiles, argument);
            case VOTE -> requireCustomLife().startVote(Boolean.parseBoolean(argument));
            case CANCEL_VISIT -> requireCustomLife().cancelVisit(requireOnline(argument));
            case CANCEL_TRIVIA -> requireCustomLife().cancelVisitTrivia(requireOnline(argument));
        }
    }

    private static CustomLife requireCustomLife() {
        if (!(LifeSeries.currentSeason instanceof CustomLife custom)) {
            throw new IllegalStateException("Select Custom Life first");
        }
        return custom;
    }

    private static ServerPlayer requireOnline(String uuid) {
        ServerPlayer player = PlayerUtils.getPlayer(UUID.fromString(uuid));
        if (player == null) throw new IllegalStateException("That player is no longer online");
        return player;
    }

    private static EditorState state(CustomLifeProfiles profiles) {
        var saved = profiles.read();
        Map<String, String> entries = saved
                .map(value -> CustomLifeProfileCodec.toEntries(value.profile()))
                .orElseGet(CustomLifeEditor::startingDraft);
        List<String> warnings = new ArrayList<>();

        if (saved.isEmpty()) warnings.add("No profile is saved yet. Preview and apply to create one.");
        if (!(LifeSeries.currentSeason instanceof CustomLife)) {
            warnings.add("Custom Life is not selected. Changes are saved for when it is.");
        }
        saved.ifPresent(value -> {
            try {
                requireApplicable(value.profile());
            } catch (IllegalArgumentException | IllegalStateException failure) {
                warnings.add(failure.getMessage());
            }
        });
        return new EditorState(
                saved.map(CustomLifeProfileStore.SavedProfile::revision).orElse(0L),
                LifeSeries.currentSeason.getSeason().getName(),
                entries,
                twists(),
                warnings,
                actions(saved.map(CustomLifeProfileStore.SavedProfile::profile).orElse(null)));
    }

    private static Map<String, String> startingDraft() {
        var profile = new CustomLifeProfile(
                CustomLifeProfile.CURRENT_SCHEMA_VERSION,
                DEFAULT_PROFILE_ID,
                new TwistSelection(Map.of(CustomLife.COUNT_LIVES, TwistOwnership.PERSISTENT)),
                new CustomLifeProfile.Rotation(false, 1),
                Map.of());
        return CustomLifeProfileCodec.toEntries(profile);
    }

    private static List<EditorTwist> twists() {
        boolean running = LifeSeries.currentSeason instanceof CustomLife && LifeSeries.currentSession != null;
        var rules = CustomLifeProfileConfig.settingRules();
        return CustomLifeProfileConfig
                .definitions()
                .keySet()
                .stream()
                .sorted()
                .map(id -> new EditorTwist(
                        id,
                        running && LifeSeries.currentSession.getTwistRuntime().manager().isActive(id),
                        CustomLife.allowedModes(id),
                        settings(id, rules.getOrDefault(id, Map.of()))))
                .toList();
    }

    private static List<EditorSetting> settings(String twist, Map<String, CustomLifeProfile.SettingRule> rules) {
        return rules
                .entrySet()
                .stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> new EditorSetting(
                        entry.getKey(),
                        kind(entry.getValue()),
                        entry.getValue().expected(),
                        entry.getValue().choices(),
                        CustomLifeSettingDefaults.of(twist, entry.getKey())))
                .toList();
    }

    private static EditorSettingKind kind(CustomLifeProfile.SettingRule rule) {
        if (rule.type() == CustomLifeProfile.Flag.class) return EditorSettingKind.FLAG;
        return rule.choices().isEmpty() ? EditorSettingKind.NUMBER : EditorSettingKind.CHOICE;
    }

    private static List<EditorAction> actions(CustomLifeProfile saved) {
        if (!(LifeSeries.currentSeason instanceof CustomLife custom) || saved == null) return List.of();
        List<EditorAction> actions = new ArrayList<>(objectiveActions(saved));

        if (custom.votingActive()) {
            actions.add(new EditorAction(EditorActionType.VOTE, Boolean.toString(true), "Start Nice vote"));
            actions.add(new EditorAction(EditorActionType.VOTE, Boolean.toString(false), "Start Naughty vote"));
        }
        for (ServerPlayer player : PlayerUtils.getAllPlayers()) {
            if (!InBetweenManager.isInInBetween(player)) continue;
            String uuid = player.getUUID().toString();
            actions.add(new EditorAction(EditorActionType.CANCEL_VISIT, uuid, "Cancel visit: " + player.getScoreboardName()));

            if (custom.usesInBetweenTrivia() && InBetweenManager.getInstance(player) != null) {
                actions.add(new EditorAction(
                        EditorActionType.CANCEL_TRIVIA, uuid, "Cancel Trivia: " + player.getScoreboardName()));
            }
        }
        return actions;
    }

    private static List<EditorAction> objectiveActions(CustomLifeProfile saved) {
        var mode = saved
                .settings()
                .getOrDefault(CustomLifeObjectives.BOOGEYMAN, Map.of())
                .get("activation_mode");
        if (mode instanceof CustomLifeProfile.Text text && !text.value().equals("executor_choice")) return List.of();
        return List
                .of(CustomLifeObjectives.BOOGEYMAN, CustomLifeObjectives.SOCIETY)
                .stream()
                .filter(id -> saved.selection().ownership().get(id) == TwistOwnership.PERSISTENT)
                .map(id -> new EditorAction(
                        EditorActionType.OBJECTIVE, id, "Choose " + OtherUtils.titleCase(id)))
                .toList();
    }
}
