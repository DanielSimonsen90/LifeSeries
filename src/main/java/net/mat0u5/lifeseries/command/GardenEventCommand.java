package net.mat0u5.lifeseries.command;

import com.mojang.brigadier.CommandDispatcher;
import net.mat0u5.lifeseries.command.manager.CustomCommand;
import net.mat0u5.lifeseries.garden.GardenEventService;
import net.mat0u5.matlib.utils.player.PermissionManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import java.util.List;
import net.minecraft.commands.arguments.EntityArgument;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.Superpowers;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;

//? if <= 26.3 {
/*import static com.mojang.brigadier.arguments.StringArgumentType.word;
import static com.mojang.brigadier.arguments.StringArgumentType.getString;
import static com.mojang.brigadier.arguments.StringArgumentType.greedyString;
*///?} else {
import static net.minecraft.commands.arguments.StringArgument.word;
import static net.minecraft.commands.arguments.StringArgument.getString;
import static net.minecraft.commands.arguments.StringArgument.greedyString;
//?}

public final class GardenEventCommand extends CustomCommand {
    @Override public boolean isAllowed() { return true; }
    @Override public Component getBannedText() { return Component.literal("Garden Event unavailable"); }
    @Override public List<String> getAdminCommands() { return List.of("garden-event"); }
    @FunctionalInterface private interface Action { String run() throws Exception; }
    private int execute(CommandSourceStack source,Action action) {
        if(!PermissionManager.isAdmin(source) || checkBanned(source)) return 0;
        try {
            String result=action.run();
            if(result!=null) {
                for(String line:result.split("\\n")) {
                    if(line.isBlank()) continue;
                    for(int offset=0;offset<line.length();offset+=200) {
                        String chunk=line.substring(offset,Math.min(offset+200,line.length()));
                        source.sendSuccess(()->Component.literal(chunk),false);
                    }
                }
            }
            return 1;
        } catch(Exception e) { source.sendFailure(Component.literal("Garden Event: "+e.getMessage())); return 0; }
    }
    @Override public void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var start=literal("start");
        for(String id:List.of("doublelife","lastlife","wildlife")) start.then(literal(id).executes(c->execute(c.getSource(),()->{GardenEventService.start(c.getSource(),id);return null;})));
        dispatcher.register(literal("garden-event").requires(requireAdmin())
            .then(literal("session").then(start)
                .then(literal("stop").executes(c->execute(c.getSource(),()->{GardenEventService.stop();return "Stopped";})))
                .then(literal("pause").executes(c->execute(c.getSource(),()->{GardenEventService.pause();return "Pausing";})))
                .then(literal("resume").executes(c->execute(c.getSource(),()->{GardenEventService.resume();return "Resumed";})))
                .then(literal("next").executes(c->execute(c.getSource(),()->{GardenEventService.next();return "Advanced";})))
                .then(literal("finale").executes(c->execute(c.getSource(),()->{GardenEventService.beginFinale();return "Finale active";})))
                .then(literal("status").executes(c->execute(c.getSource(),GardenEventService::status))))
            .then(literal("boogeyman")
                .then(literal("activate").executes(c->execute(c.getSource(),()->GardenEventService.roll()?"Selected":"No eligible roll")))
                .then(literal("deny").then(argument("player",word()).executes(c->execute(c.getSource(),()->{GardenEventService.deny(getString(c,"player"),true);return "Excluded";}))))
                .then(literal("allow").then(argument("player",word()).executes(c->execute(c.getSource(),()->{GardenEventService.deny(getString(c,"player"),false);return "Allowed";}))))
                .then(literal("list").executes(c->execute(c.getSource(),GardenEventService::list)))
                .then(literal("reset").executes(c->execute(c.getSource(),()->{GardenEventService.reset();return "Cleared exclusions and history";}))))
            .then(literal("players")
                .then(literal("add").executes(c->execute(c.getSource(),()->GardenEventService.addPlayers(PlayerUtils.getAllFunctioningPlayers())))
                    .then(argument("targets",EntityArgument.players()).executes(c->execute(c.getSource(),()->GardenEventService.addPlayers(EntityArgument.getPlayers(c,"targets"))))))
                .then(literal("set").then(argument("player",word())
                    .suggests(suggestList(() -> {
                        try { return GardenEventService.config().players.keySet(); }
                        catch (Exception failure) { return List.of(); }
                    }))
                    .then(literal("superpower").then(argument("power",word())
                        .suggests(suggestList(() -> {
                            var powers = new java.util.ArrayList<>(Superpowers.getImplementedStr());
                            powers.add("random");
                            return powers;
                        }))
                        .executes(c->execute(c.getSource(),()->GardenEventService.setPlayer(getString(c,"player"),"superpower",getString(c,"power"))))))
                    .then(literal("snailName").then(argument("name",greedyString())
                        .executes(c->execute(c.getSource(),()->GardenEventService.setPlayer(getString(c,"player"),"snailName",getString(c,"name")))))))))
            .then(literal("config")
                .then(literal("reload").executes(c->execute(c.getSource(),GardenEventService::reload)))
                .then(literal("validate").executes(c->execute(c.getSource(),()->{net.mat0u5.lifeseries.garden.GardenEventConfig.load();return "Valid";})))
                .then(literal("info")
                    .then(argument("section",word())
                        .suggests(suggestList(List.of("players", "boogeyman", "doublelife", "lastlife", "wildlife")))
                        .executes(c->execute(c.getSource(),()->GardenEventService.config().details(getString(c,"section"))))))));
    }
}
