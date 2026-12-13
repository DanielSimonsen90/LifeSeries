package net.mat0u5.lifeseries.garden;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import java.util.*;
import static net.mat0u5.lifeseries.LifeSeries.livesManager;

/** Owns finale border progression on the session clock, not the wall clock. */
public final class GardenFinale {
    public record Location(String name, ResourceKey<Level> dimension, BlockPos pos) {}
    private record BorderStart(double size,double x,double z) {}
    private final MinecraftServer server;
    private final long began, graceTicks, shrinkTicks;
    private final double minimum;
    private final Map<ServerLevel, BorderStart> initial = new HashMap<>();
    private final Map<UUID, Location> locations;
    private final Map<UUID, Location> away = new HashMap<>();
    private final Map<ServerLevel, BlockPos> portals = new HashMap<>();
    private final Set<ServerLevel> portalSearchAttempted = new HashSet<>();
    private long overworldTicks=0, lastTick;
    private boolean announced;
    private long remainingGrace;
    public GardenFinale(MinecraftServer server,long began,GardenEventConfig.Finale settings,Map<UUID, Location> locations) {
        this.server=server; this.began=began; this.lastTick=began; this.locations=locations;
        graceTicks=settings.evacuationMinutes*1200L;
        remainingGrace=graceTicks;
        shrinkTicks=settings.shrinkDurationMinutes*1200L;
        minimum=settings.minimumSize;
        for(ServerLevel level:server.getAllLevels()) {
            var border=level.getWorldBorder();
            initial.put(level,new BorderStart(border.getSize(),border.getCenterX(),border.getCenterZ()));
        }
        observe();
        if(!away.isEmpty()) PlayerUtils.broadcastMessage(Component.literal("Return to the Overworld within "+settings.evacuationMinutes+" minutes! Other dimensions will close."));
    }
    private void observe() {
        away.clear();
        for(var e:locations.entrySet()) {
            Location location=e.getValue();
            Integer lives=livesManager.getScoreLives(location.name());
            if(location.dimension()!=Level.OVERWORLD && (lives==null || lives>0)) away.put(e.getKey(),location);
        }
    }
    public boolean permits(ServerLevel from,ServerLevel to) {
        return from==to || to.dimension()==Level.OVERWORLD;
    }
    public void tick(long elapsed) {
        long delta=Math.max(0,elapsed-lastTick);
        lastTick=elapsed;
        observe();
        remainingGrace=Math.max(0,began+graceTicks-elapsed);
        if(!away.isEmpty()) {
            //? if >= 1.21.9 {
            for(ServerLevel level:initial.keySet())
                if(level.dimension()!=Level.OVERWORLD && elapsed>=began+graceTicks
                    && away.values().stream().anyMatch(location->location.dimension().equals(level.dimension())))
                    shrink(level,elapsed-began-graceTicks);
            //?}
            return;
        }
        if(!announced) {
            announced=true;
            PlayerUtils.broadcastMessage(Component.literal("Other dimensions are closed. The Overworld border is shrinking!"));
        }
        overworldTicks+=delta;
        shrink(server.overworld(),overworldTicks);
    }
    private BlockPos findPortal(ServerLevel level,BorderStart start) {
        //? if >= 1.21.9 {
        if(level.dimension()!=Level.NETHER) return null;
        double radius=start.size()/2;
        BlockPos origin=BlockPos.containing(start.x(),64,start.z());
        int searchRadius=(int)Math.min(2048,Math.ceil(radius));
        level.getPoiManager().ensureLoadedAndValid(level,origin,searchRadius);
        var candidates=level.getPoiManager().getInSquare(
                type->type.is(net.minecraft.world.entity.ai.village.poi.PoiTypes.NETHER_PORTAL),
                origin,searchRadius,net.minecraft.world.entity.ai.village.poi.PoiManager.Occupancy.ANY)
            .map(net.minecraft.world.entity.ai.village.poi.PoiRecord::getPos)
            .filter(pos->Math.abs(pos.getX()+0.5-start.x())<radius-1 && Math.abs(pos.getZ()+0.5-start.z())<radius-1)
            .filter(pos->level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.NETHER_PORTAL))
            .toList();
        return candidates.stream().min(Comparator.comparingDouble(pos->away.values().stream()
            .filter(location->location.dimension()==Level.NETHER)
            .mapToDouble(location->location.pos().distSqr(pos)).sum())).orElse(null);
        //?} else {
        //return null;
        //?}
    }
    private void shrink(ServerLevel level,long ticks) {
        BorderStart start=initial.get(level);
        if(start==null) return;
        double target=Math.min(start.size(),minimum);
        double fraction=Math.max(0,Math.min(1,ticks/(double)shrinkTicks));
        var border=level.getWorldBorder();
        if(level.dimension()==Level.NETHER) {
            BlockPos portal=portals.get(level);
            if(portalSearchAttempted.add(level) || portal!=null && !level.getBlockState(portal).is(net.minecraft.world.level.block.Blocks.NETHER_PORTAL)) {
                try {
                    portal=findPortal(level,start);
                    if(portal!=null) portals.put(level,portal);
                } catch(Exception ex) {
                    net.mat0u5.lifeseries.LifeSeries.LOGGER.warn("Garden portal lookup failed; continuing border shrink",ex);
                    portal=null;
                    portals.remove(level);
                }
            }
            if(portal!=null) {
            double margin=target/2;
            double x=Math.max(start.x()-start.size()/2+margin,Math.min(start.x()+start.size()/2-margin,portal.getX()+0.5));
            double z=Math.max(start.z()-start.size()/2+margin,Math.min(start.z()+start.size()/2-margin,portal.getZ()+0.5));
            border.setCenter(start.x()+(x-start.x())*fraction,start.z()+(z-start.z())*fraction);
            }
        }
        double size=start.size()+(target-start.size())*fraction;
        if(Math.abs(border.getSize()-size)>0.00001) border.setSize(size);
        // Explicitly refresh dimension border on clients in case native listeners miss changes.
        //? if >= 1.21.9 {
        if(ticks%20==0) for(var player:PlayerUtils.getAllPlayers()) {
            if(((net.mat0u5.lifeseries.utils.interfaces.IPlayer)player).ls$getServerLevel()==level)
                player.connection.send(new net.minecraft.network.protocol.game.ClientboundInitializeBorderPacket(border));
        }
        //?}
    }
    public String status() {
        if(away.isEmpty()) return "Overworld border shrinking";
        StringBuilder text=new StringBuilder("Evacuating dimensions ("+away.size()+" remaining; grace "+(remainingGrace+19)/20+"s)");
        for(ServerLevel level:initial.keySet()) if(level.dimension()!=Level.OVERWORLD)
            text.append(" | ").append(level.dimension()).append(": ").append(Math.round(level.getWorldBorder().getSize())).append(" blocks");
        return text.toString();
    }
}
