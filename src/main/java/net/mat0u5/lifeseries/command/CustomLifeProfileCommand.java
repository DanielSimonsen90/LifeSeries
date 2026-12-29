package net.mat0u5.lifeseries.command;

import com.mojang.brigadier.CommandDispatcher;
import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.command.manager.CustomCommand;
import net.mat0u5.lifeseries.seasons.season.customlife.CustomLife;
import net.mat0u5.lifeseries.config.CustomLifeProfileConfig;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfiles;
import net.mat0u5.matlib.utils.player.PermissionManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.util.List;

//? if <= 26.3 {
/*import static com.mojang.brigadier.arguments.LongArgumentType.longArg;
import static com.mojang.brigadier.arguments.LongArgumentType.getLong;
*///?} else {
import static net.minecraft.commands.arguments.LongArgument.longArg;
import static net.minecraft.commands.arguments.LongArgument.getLong;
//?}

public final class CustomLifeProfileCommand extends CustomCommand {
    @Override public boolean isAllowed() { return true; }

    @Override public Component getBannedText() { return Component.literal("Custom Life profiles are unavailable"); }

    @Override public List<String> getAdminCommands() { return List.of("custom-life"); }

    @Override public List<String> getNonAdminCommands() { return List.of("custom-vote"); }

    @Override
    public void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal("custom-life").requires(requireAdminIf(() -> true))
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
                                    var saved = LifeSeries.currentSeason instanceof CustomLife custom
                                            ? profiles.apply(() -> PermissionManager.isAdmin(source), revision, desired,
                                                    (previous, next) -> custom.applyLive(next))
                                            : profiles.saveDesired(() -> PermissionManager.isAdmin(source), revision, desired);
                                    return "Saved profile " + saved.profile().id() + " at revision " + saved.revision();
                                })))))
                .then(literal("objective")
                        .then(literal("boogeyman").executes(context -> choose(context.getSource(), "boogeyman")))
                        .then(literal("secret_society").executes(context -> choose(context.getSource(), "secret_society"))))
                .then(literal("vote")
                        .then(literal("nice").executes(context -> startVote(context.getSource(), true)))
                        .then(literal("naughty").executes(context -> startVote(context.getSource(), false)))));
        dispatcher.register(literal("custom-vote")
                .executes(context -> vote(context.getSource(), null))
                .then(argument("player", EntityArgument.player()).executes(context ->
                        vote(context.getSource(), EntityArgument.getPlayer(context, "player").getScoreboardName()))));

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
            if (!(LifeSeries.currentSeason instanceof CustomLife custom)) {
                throw new IllegalStateException("Select Custom Life before choosing an objective");
            }
            var saved = profiles.read().orElseThrow(() -> new IllegalStateException("No saved Custom Life profile"));
            var desired = custom.chooseObjective(saved.profile(), objective);
            profiles.apply(() -> PermissionManager.isAdmin(executor), saved.revision(), desired,
                    (previous, next) -> custom.applyLive(next));
            return "Selected objective " + objective;
        });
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
