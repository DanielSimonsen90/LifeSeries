package net.mat0u5.lifeseries.command;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.server.level.ServerPlayer;
import net.mat0u5.lifeseries.command.manager.CustomCommand;
import net.mat0u5.lifeseries.seasons.season.customlife.CustomLifeEditor;
import net.mat0u5.lifeseries.config.CustomLifeProfileConfig;
import net.mat0u5.lifeseries.network.LifeSeriesNetworkHandlerServer;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfile;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfiles;
import net.mat0u5.matlib.utils.player.PermissionManager;
import net.minecraft.commands.CommandSourceStack;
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
                        .then(literal("secret_society").executes(context -> choose(context.getSource(), "secret_society")))));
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
