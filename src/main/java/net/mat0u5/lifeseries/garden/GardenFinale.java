package net.mat0u5.lifeseries.garden;

import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import java.util.*;
import static net.mat0u5.lifeseries.LifeSeries.livesManager;

/** Owns finale border progression on the session clock, not the wall clock. */
public final class GardenFinale {
    private final MinecraftServer server;
    private final long began;
    private final long graceTicks, shrinkTicks;
    private final double minimum;
    private final Map<ServerLevel, Double> initial = new HashMap<>();
    private final Map<UUID, String> away = new HashMap<>();
    private long overworldStart = -1;
    public GardenFinale(MinecraftServer server,long began,GardenEventConfig.Finale settings) {
        this.server=server; this.began=began;
        graceTicks=settings.evacuationMinutes*1200L;
        shrinkTicks=settings.shrinkDurationMinutes*1200L;
        minimum=settings.minimumSize;
        for(ServerLevel level:server.getAllLevels()) initial.put(level,level.getWorldBorder().getSize());
        observe();
        if(!away.isEmpty()) PlayerUtils.broadcastMessage(Component.literal("Return to the Overworld within "+settings.evacuationMinutes+" minutes! Other dimensions will close."));
    }
    private void observe() {
        for(ServerPlayer player:PlayerUtils.getAllPlayers()) {
            IPlayer data=(IPlayer)player;
            if(data.ls$isAlive() && !data.ls$isWatcher() && !player.isSpectator() && data.ls$getServerLevel().dimension()!=Level.OVERWORLD)
                away.put(player.getUUID(),player.getScoreboardName());
            else away.remove(player.getUUID());
        }
        away.entrySet().removeIf(e->{Integer lives=livesManager.getScoreLives(e.getValue());return lives!=null && lives<=0;});
    }
    public boolean permits(ServerLevel from,ServerLevel to) {
        return from==to || to.dimension()==Level.OVERWORLD;
    }
    public void tick(long elapsed) {
        observe();
        if(!away.isEmpty()) {
            // Independent dimension borders were added in 1.21.9.
            //? if >= 1.21.9 {
            for(ServerLevel level:initial.keySet())
                if(level.dimension()!=Level.OVERWORLD && elapsed>=began+graceTicks)
                    shrink(level,elapsed-began-graceTicks);
            //?}
            return;
        }
        if(overworldStart<0) {
            overworldStart=elapsed;
            PlayerUtils.broadcastMessage(Component.literal("Other dimensions are closed. The Overworld border is shrinking!"));
        }
        shrink(server.overworld(),elapsed-overworldStart);
    }
    private void shrink(ServerLevel level,long ticks) {
        double start=initial.getOrDefault(level,level.getWorldBorder().getSize());
        double target=Math.min(start,minimum);
        double fraction=Math.max(0,Math.min(1,ticks/(double)shrinkTicks));
        double size=start+(target-start)*fraction;
        if(Math.abs(level.getWorldBorder().getSize()-size)>0.00001) level.getWorldBorder().setSize(size);
    }
    public String status() { return overworldStart<0?"Evacuating dimensions ("+away.size()+" remaining)":"Overworld border shrinking"; }
}
