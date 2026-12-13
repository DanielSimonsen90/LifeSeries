package net.mat0u5.lifeseries.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.mat0u5.lifeseries.command.manager.CustomCommand;
import net.mat0u5.lifeseries.garden.GardenEventService;
import net.mat0u5.matlib.utils.player.PermissionManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import java.util.List;

public final class GardenEventCommand extends CustomCommand {
    @Override public boolean isAllowed() { return true; }
    @Override public Component getBannedText() { return Component.literal("Garden Event unavailable"); }
    @Override public List<String> getAdminCommands() { return List.of("garden-event"); }
    @FunctionalInterface private interface Action { String run() throws Exception; }
    private int execute(CommandSourceStack source,Action action) {
        if(checkBanned(source)) return 0;
        try {
            String result=action.run();
            if(result!=null) source.sendSuccess(()->Component.literal(result),false);
            return 1;
        } catch(Exception e) { source.sendFailure(Component.literal("Garden Event: "+e.getMessage())); return 0; }
    }
    @Override public void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var start=literal("start");
        for(String id:List.of("doublelife","lastlife","wildlife")) start.then(literal(id).executes(c->execute(c.getSource(),()->{GardenEventService.start(c.getSource(),id);return null;})));
        dispatcher.register(literal("garden-event").requires(PermissionManager::isAdmin)
            .then(literal("session").then(start)
                .then(literal("stop").executes(c->execute(c.getSource(),()->{GardenEventService.stop();return "Stopped";})))
                .then(literal("pause").executes(c->execute(c.getSource(),()->{GardenEventService.pause();return "Pausing";})))
                .then(literal("resume").executes(c->execute(c.getSource(),()->{GardenEventService.resume();return "Resumed";})))
                .then(literal("next").executes(c->execute(c.getSource(),()->{GardenEventService.next();return "Advanced";})))
                .then(literal("finale").executes(c->execute(c.getSource(),()->{GardenEventService.beginFinale();return "Finale active";})))
                .then(literal("status").executes(c->execute(c.getSource(),GardenEventService::status))))
            .then(literal("boogeyman")
                .then(literal("activate").executes(c->execute(c.getSource(),()->GardenEventService.roll()?"Selected":"No eligible roll")))
                .then(literal("deny").then(argument("player",StringArgumentType.word()).executes(c->execute(c.getSource(),()->{GardenEventService.deny(StringArgumentType.getString(c,"player"),true);return "Excluded";}))))
                .then(literal("allow").then(argument("player",StringArgumentType.word()).executes(c->execute(c.getSource(),()->{GardenEventService.deny(StringArgumentType.getString(c,"player"),false);return "Allowed";}))))
                .then(literal("list").executes(c->execute(c.getSource(),GardenEventService::list)))
                .then(literal("reset").executes(c->execute(c.getSource(),()->{GardenEventService.reset();return "Cleared exclusions and history";}))))
            .then(literal("config")
                .then(literal("reload").executes(c->execute(c.getSource(),()->{GardenEventService.reload();return "Reloaded";})))
                .then(literal("validate").executes(c->execute(c.getSource(),()->{net.mat0u5.lifeseries.garden.GardenEventConfig.load();return "Valid";})))
                .then(literal("info").executes(c->execute(c.getSource(),()->"Configured players: "+GardenEventService.config().players.size())))));
    }
}
