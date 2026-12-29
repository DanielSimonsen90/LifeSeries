package net.mat0u5.lifeseries.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import net.minecraft.server.level.ServerPlayer;
import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.abilities.SummonAbility;
import net.mat0u5.lifeseries.seasons.subin.SubInManager;
import net.mat0u5.lifeseries.command.manager.CustomCommand;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.Abilities;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.AbilityManager;
import net.mat0u5.lifeseries.seasons.twist.TrialSource;
import net.mat0u5.lifeseries.seasons.season.customlife.CustomLife;
import net.mat0u5.lifeseries.seasons.season.customlife.CustomLifeEditor;
import net.mat0u5.lifeseries.config.CustomLifeProfileConfig;
import net.mat0u5.lifeseries.network.LifeSeriesNetworkHandlerServer;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfiles;
import net.mat0u5.matlib.utils.player.PermissionManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

//? if <= 26.3 {
/*import static com.mojang.brigadier.arguments.LongArgumentType.longArg;
import static com.mojang.brigadier.arguments.LongArgumentType.getLong;
import static com.mojang.brigadier.arguments.StringArgumentType.word;
import static com.mojang.brigadier.arguments.StringArgumentType.getString;
*///?} else {
import static net.minecraft.commands.arguments.LongArgument.longArg;
import static net.minecraft.commands.arguments.LongArgument.getLong;
import static net.minecraft.commands.arguments.StringArgument.word;
import static net.minecraft.commands.arguments.StringArgument.getString;
//?}

public final class CustomLifeProfileCommand extends CustomCommand {
    @Override public boolean isAllowed() { return true; }

    @Override public Component getBannedText() { return Component.literal("Custom Life profiles are unavailable"); }

    @Override public List<String> getAdminCommands() { return List.of("custom-life"); }

    @Override public List<String> getNonAdminCommands() { return List.of("custom-vote", "custom-ability"); }

    @Override
    public void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal("custom-life").requires(requireAdminIf(() -> true))
                .then(literal("gui").executes(context -> openEditor(context.getSource())))
                .then(literal("profile")
                        .then(literal("list").executes(context -> execute(context.getSource(), (source, profiles) ->
                                profiles.list().isEmpty() ? "No saved profile" : String.join(", ", profiles.list()))))
                        .then(literal("read").executes(context -> execute(context.getSource(), (source, profiles) ->
                                profiles.read().map(saved -> "Revision " + saved.revision() + ": " + saved.profile())
                                        .orElse("No saved profile. Use revision 0 for the first apply."))))
                        .then(literal("validate").executes(context -> execute(context.getSource(), (source, profiles) -> {
                            var errors = profiles.validate(candidate(source));
                            if (!errors.isEmpty()) throw new IllegalArgumentException(String.join("; ", errors));
                            return "Staged profile is valid";
                        })))
                        .then(literal("apply").then(argument("revision", longArg(0))
                                .executes(context -> execute(context.getSource(), (source, profiles) -> {
                                    long revision = getLong(context, "revision");
                                    CustomLifeProfile desired = candidate(source);
                                    var saved = CustomLifeEditor.apply(
                                            () -> PermissionManager.isAdmin(source), profiles, revision, desired);
                                    return "Saved profile " + saved.profile().id() + " at revision " + saved.revision();
                                })))))
                .then(literal("objective")
                        .then(literal("boogeyman").executes(context -> choose(context.getSource(), "boogeyman")))
                        .then(literal("secret_society").executes(context -> choose(context.getSource(), "secret_society"))))
                .then(literal("ability")
                        .then(literal("grant").then(argument("player", EntityArgument.player())
                                .then(abilityArgument().executes(context -> grant(context.getSource(),
                                        EntityArgument.getPlayer(context, "player"), getString(context, "ability"))))))
                        .then(literal("trial").then(argument("player", EntityArgument.player())
                                .then(sourceArgument().then(abilityArgument().executes(context -> trial(context.getSource(),
                                        EntityArgument.getPlayer(context, "player"),
                                        getString(context, "source"), getString(context, "ability")))))))
                        .then(literal("end-trials").then(argument("player", EntityArgument.player())
                                .then(sourceArgument().executes(context -> endTrials(context.getSource(),
                                        EntityArgument.getPlayer(context, "player"), getString(context, "source")))))))
                .then(literal("visit")
                        .then(literal("cancel").then(argument("player", EntityArgument.player())
                                .executes(context -> cancelVisit(context.getSource(),
                                        EntityArgument.getPlayer(context, "player")))))
                        .then(literal("cancel-trivia").then(argument("player", EntityArgument.player())
                                .executes(context -> cancelVisitTrivia(context.getSource(),
                                        EntityArgument.getPlayer(context, "player"))))))
                .then(literal("summon")
                        .then(literal("add").then(argument("player", EntityArgument.player())
                                .executes(context -> awaitSummon(context.getSource(),
                                        EntityArgument.getPlayer(context, "player")))))
                        .then(literal("remove").then(argument("player", EntityArgument.player())
                                .executes(context -> dropSummon(context.getSource(),
                                        EntityArgument.getPlayer(context, "player"))))))
                .then(literal("vote")
                        .then(literal("nice").executes(context -> startVote(context.getSource(), true)))
                        .then(literal("naughty").executes(context -> startVote(context.getSource(), false)))));
        dispatcher.register(literal("custom-ability")
                .then(literal("equip").then(abilityArgument().executes(context ->
                        equip(context.getSource(), getString(context, "ability"), true))))
                .then(literal("unequip").then(abilityArgument().executes(context ->
                        equip(context.getSource(), getString(context, "ability"), false)))));
        dispatcher.register(literal("custom-vote")
                .executes(context -> vote(context.getSource(), null))
                .then(argument("player", EntityArgument.player()).executes(context ->
                        vote(context.getSource(), EntityArgument.getPlayer(context, "player").getScoreboardName()))));

    }

    private RequiredArgumentBuilder<CommandSourceStack, String> abilityArgument() {
        return argument("ability", word()).suggests(suggestList(() -> Arrays.stream(Abilities.values())
                .filter(value -> value.isEnabled() && AbilityManager.isSupported(value))
                .map(CustomLifeProfileCommand::name)
                .toList()));
    }

    private RequiredArgumentBuilder<CommandSourceStack, String> sourceArgument() {
        return argument("source", word()).suggests(suggestList(() -> Arrays.stream(TrialSource.values())
                .map(CustomLifeProfileCommand::name)
                .toList()));
    }

    private static String name(Enum<?> value) { return value.name().toLowerCase(Locale.ROOT); }

    private static Abilities ability(String id) { return Abilities.valueOf(id.toUpperCase(Locale.ROOT)); }

    private static TrialSource source(String id) { return TrialSource.valueOf(id.toUpperCase(Locale.ROOT)); }

    private static void requireAbilities() {
        if (!AbilityManager.isAvailable()) {
            throw new IllegalStateException("Run a Custom Life session with Earned Abilities enabled first");
        }
    }

    private int grant(CommandSourceStack source, ServerPlayer player, String ability) {
        return execute(source, (executor, profiles) -> {
            requireAbilities();
            AbilityManager.addAbility(player, ability(ability), false);

            if (!AbilityManager.hasStoredAbility(player, ability(ability))) throw new IllegalStateException("That ability is unavailable");
            return "Granted " + ability + " to " + player.getScoreboardName();
        });
    }

    private int trial(CommandSourceStack source, ServerPlayer player, String trialSource, String ability) {
        return execute(source, (executor, profiles) -> {
            requireAbilities();

            if (!AbilityManager.grantTrial(player, ability(ability), source(trialSource))) {
                throw new IllegalStateException("That ability is unavailable");
            }
            return "Lent " + ability + " to " + player.getScoreboardName();
        });
    }

    private int endTrials(CommandSourceStack source, ServerPlayer player, String trialSource) {
        return execute(source, (executor, profiles) -> {
            requireAbilities();
            AbilityManager.endTrials(player, source(trialSource));
            return "Ended " + trialSource + " trials for " + player.getScoreboardName();
        });
    }

    private int equip(CommandSourceStack source, String ability, boolean equipped) {
        ServerPlayer player = source.getPlayer();
        if (checkBanned(source) || player == null) return 0;

        boolean known = Arrays.stream(Abilities.values()).anyMatch(value -> name(value).equals(ability));
        boolean changed = known
                && AbilityManager.isAvailable()
                && AbilityManager.setEquipped(player, ability(ability), equipped);

        if (!changed) {
            source.sendFailure(Component.literal("You cannot change that ability right now"));
            return 0;
        }
        source.sendSuccess(() -> Component.literal((equipped ? "Equipped " : "Unequipped ") + ability), false);
        return 1;
    }

    private static CustomLife requireInBetween() {
        if (!(LifeSeries.currentSeason instanceof CustomLife custom) || !custom.usesInBetween()) {
            throw new IllegalStateException("Enable The In-Between in Custom Life first");
        }
        return custom;
    }

    private int cancelVisit(CommandSourceStack source, ServerPlayer player) {
        return execute(source, (executor, profiles) -> {
            requireInBetween().cancelVisit(player);
            return "Cancelled the visit of " + player.getScoreboardName();
        });
    }

    private int cancelVisitTrivia(CommandSourceStack source, ServerPlayer player) {
        return execute(source, (executor, profiles) -> {
            requireInBetween().cancelVisitTrivia(player);
            return "Cancelled the Trivia Bot for " + player.getScoreboardName();
        });
    }

    private int awaitSummon(CommandSourceStack source, ServerPlayer player) {
        return execute(source, (executor, profiles) -> {
            requireInBetween();

            if (SummonAbility.isSummoned(player.getUUID())) {
                throw new IllegalStateException(player.getScoreboardName() + " is already summoned");
            }
            SummonAbility.addWaitingPlayer(SubInManager.subOrSubout(player.getUUID()), null);
            return player.getScoreboardName() + " can now be summoned";
        });
    }

    private int dropSummon(CommandSourceStack source, ServerPlayer player) {
        return execute(source, (executor, profiles) -> {
            requireInBetween();
            SummonAbility.removeWaitingPlayer(SubInManager.subOrSubout(player.getUUID()));
            return player.getScoreboardName() + " can no longer be summoned";
        });
    }

    private int startVote(CommandSourceStack source, boolean nice) {
        return execute(source, (executor, profiles) -> {
            if (!(LifeSeries.currentSeason instanceof CustomLife custom)) throw new IllegalStateException("Select Custom Life before starting a vote");
            custom.startVote(nice);
            return "Vote started";
        });
    }

    private int vote(CommandSourceStack source, String target) {
        if (checkBanned(source) || source.getPlayer() == null || !(LifeSeries.currentSeason instanceof CustomLife custom)) return 0;
        boolean accepted = target == null ? custom.openVote(source.getPlayer())
                : custom.submitVote(source.getPlayer(), PlayerUtils.getPlayer(target));
        if (!accepted) {
            source.sendFailure(Component.literal("You cannot cast that vote right now"));
            return 0;
        }
        if (target != null) source.sendSuccess(() -> Component.literal("Vote submitted"), false);
        return 1;
    }

    private int choose(CommandSourceStack source, String objective) {
        return execute(source, (executor, profiles) -> {
            CustomLifeEditor.chooseObjective(() -> PermissionManager.isAdmin(executor), profiles, objective);
            return "Selected objective " + objective;
        });
    }

    private int openEditor(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        if (checkBanned(source) || player == null || !PermissionManager.isAdmin(source)) return 0;
        else if (!LifeSeriesNetworkHandlerServer.wasHandshakeSuccessful(player)) {
            source.sendFailure(Component.literal(
                    "You need the Life Series mod installed client-side to open this GUI. Use /custom-life profile instead."));
            return 0;
        }
        CustomLifeEditor.sendState(player);
        return 1;
    }

    private static CustomLifeProfile candidate(CommandSourceStack source) throws IOException {
        return CustomLifeProfileConfig.stagedProfile(source.getServer()).load()
                .orElseThrow(() -> new IOException("Missing lifeseries/custom-life-profile.staged.properties in this world"))
                .profile();
    }

    @FunctionalInterface
    private interface Operation {
        String run(CommandSourceStack source, CustomLifeProfiles profiles) throws IOException;
    }

    private int execute(CommandSourceStack source, Operation operation) {
        if (checkBanned(source) || !PermissionManager.isAdmin(source)) return 0;
        try {
            String result = operation.run(source, CustomLifeProfileConfig.profiles(source.getServer()));
            source.sendSuccess(() -> Component.literal(result), false);
            return 1;
        } catch (IOException | IllegalArgumentException | IllegalStateException failure) {
            source.sendFailure(Component.literal("Custom Life profile: " + failure.getMessage()));
            return 0;
        }
    }
}
