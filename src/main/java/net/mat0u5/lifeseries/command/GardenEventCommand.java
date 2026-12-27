package net.mat0u5.lifeseries.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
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
/*import net.minecraft.commands.SharedSuggestionProvider;
*///?} else {
import net.minecraft.commands.suggestions.SuggestionContext;
//?}

public final class GardenEventCommand extends CustomCommand {
    @Override public boolean isAllowed() { return true; }
    @Override public Component getBannedText() { return Component.literal("Garden Event unavailable"); }
    @Override public List<String> getAdminCommands() { return List.of("garden-event"); }
    @FunctionalInterface private interface Action { String run() throws Exception; }
    private int execute(CommandSourceStack source,Action action) {
        if(checkBanned(source)) return 0;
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
            .then(literal("players")
                .then(literal("add").executes(c->execute(c.getSource(),()->GardenEventService.addPlayers(PlayerUtils.getAllFunctioningPlayers())))
                    .then(argument("targets",EntityArgument.players()).executes(c->execute(c.getSource(),()->GardenEventService.addPlayers(EntityArgument.getPlayers(c,"targets"))))))
                .then(literal("set").then(argument("player",StringArgumentType.word())
                    //~ if >= 26.4 'SharedSuggestionProvider' -> 'SuggestionContext' {
                    .suggests((c,b)-> {try{return SuggestionContext.suggest(GardenEventService.config().players.keySet(),b);}catch(Exception e){return b.buildFuture();}})
                    //~}
                    .then(literal("superpower").then(argument("power",StringArgumentType.word())
                        //~ if >= 26.4 'SharedSuggestionProvider' -> 'SuggestionContext' {
                        .suggests((c,b)-> {var powers=new java.util.ArrayList<>(Superpowers.getImplementedStr());powers.add("random");return SuggestionContext.suggest(powers,b);})
                        //~}
                        .executes(c->execute(c.getSource(),()->GardenEventService.setPlayer(StringArgumentType.getString(c,"player"),"superpower",StringArgumentType.getString(c,"power"))))))
                    .then(literal("snailName").then(argument("name",StringArgumentType.greedyString())
                        .executes(c->execute(c.getSource(),()->GardenEventService.setPlayer(StringArgumentType.getString(c,"player"),"snailName",StringArgumentType.getString(c,"name")))))))))
            .then(literal("config")
                .then(literal("reload").executes(c->execute(c.getSource(),GardenEventService::reload)))
                .then(literal("validate").executes(c->execute(c.getSource(),()->{net.mat0u5.lifeseries.garden.GardenEventConfig.load();return "Valid";})))
                .then(literal("info")
                    .then(argument("section",StringArgumentType.word())
                        //~ if >= 26.4 'SharedSuggestionProvider' -> 'SuggestionContext' {
                        .suggests((c,b)->SuggestionContext.suggest(List.of("players","boogeyman","doublelife","lastlife","wildlife"),b))
                        //~}
                        .executes(c->execute(c.getSource(),()->GardenEventService.config().details(StringArgumentType.getString(c,"section"))))))));
    }
}
