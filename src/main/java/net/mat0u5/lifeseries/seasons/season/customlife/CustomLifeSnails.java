package net.mat0u5.lifeseries.seasons.season.customlife;

import net.mat0u5.lifeseries.seasons.twist.TwistIds;
import com.google.gson.Gson;
import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.entity.snail.Snail;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.snails.Snails;
import net.mat0u5.lifeseries.seasons.twist.Twist;
import net.mat0u5.lifeseries.seasons.twist.TwistActivationContext;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.mat0u5.lifeseries.utils.other.TaskScheduler;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Adapts the native snail AI and player lookup to one Custom Life activation. */
public final class CustomLifeSnails implements Twist {
    static final String ID = TwistIds.SNAILS;
    private static final String TAG = "lifeseries_custom_snail";
    private static final Gson GSON = new Gson();
    private final CustomLife season;
    private final Map<UUID, Snail> owned = new HashMap<>();
    private final Map<UUID, Position> pending = new HashMap<>();
    private TwistActivationContext context;
    private long nextCheck;

    CustomLifeSnails(CustomLife season) {
        this.season = season;
    }

    @Override public String id() {
        return ID;
    }

    @Override public void activate(TwistActivationContext activation) {
        context = activation;
        season.snailBinding = this;
        Snails.loadSnailNames();
        context.own(() -> {
            context = null;
            season.snailBinding = null;
            TaskScheduler.schedulePriorityTask(1, () -> {
                if (context == null) {
                    var expired = new ArrayList<>(owned.values());
                    owned.clear();
                    pending.clear();
                    expired.forEach(snail -> snail.serverData.despawn());
                }
            });
        });
    }

    @Override public void onSessionTick() {
        long now = context.clock().elapsedTicks();
        if (now < nextCheck) return;
        nextCheck = now + 20;
        for (ServerPlayer player : PlayerUtils.getAllFunctioningPlayers()) {
            UUID id = player.getUUID();
            if (!eligible(player)) {
                remove(id);
                pending.remove(id);
                continue;
            }
            Snail previous = owned.get(id);
            if (previous != null && previous.isAlive() && previous.level() == player.level()) continue;
            remove(id);
            spawn(player);
        }
    }

    private static boolean eligible(ServerPlayer player) {
        return !((IPlayer) player).ls$isWatcher() && !((IPlayer) player).ls$isDead()
                && Snails.canHaveSnail(player);
    }

    private void spawn(ServerPlayer player) {
        var id = player.getUUID();
        var last = pending.get(id);
        var level = ((IPlayer) player).ls$getServerLevel();
        BlockPos at = last == null ? null : new BlockPos(last.x(), last.y(), last.z());
        var snail = at != null && last.level().equals(level.dimension().toString()) && level.hasChunkAt(at)
                ? Snails.spawnSnailFor(player, at) : Snails.spawnSnailFor(player);
        if (snail == null) return;
        snail.addTag(TAG);
        if (last != null) {
            snail.setAirSupply(last.air());
            snail.serverData.dontAttackFor = last.grace();
        }
        pending.remove(id);
        owned.put(id, snail);
    }

    void spawnFor(ServerPlayer player) {
        var snail = owned.get(player.getUUID());
        if (snail != null && snail.isAlive()) return;

        remove(player.getUUID());
        spawn(player);
    }

    void despawnFor(UUID player) {
        remove(player);
        pending.remove(player);
    }

    void onRespawn(ServerPlayer player) {
        var snail = owned.get(player.getUUID());
        if (snail != null && snail.level() == player.level() && player.distanceTo(snail) <= 15) {
            remove(player.getUUID());
        }
    }

    void onDisconnect(ServerPlayer player) {
        Snail snail = owned.get(player.getUUID());
        if (snail == null) return;
        pending.put(player.getUUID(), position(snail));
        remove(player.getUUID());
    }

    private void remove(UUID player) {
        var snail = owned.remove(player);
        if (snail == null) return;
        if (!snail.isRemoved()) snail.serverData.despawn();
        Snails.snails.computeIfPresent(player, (id, entries) -> {
            entries.remove(snail);
            return entries.isEmpty() ? null : entries;
        });
    }

    @Override public void pause() {
        owned.values().forEach(snail -> snail.serverData.resetAirPacket());
    }

    public static boolean canLinkAir() {
        return LifeSeries.currentSeason instanceof CustomLife custom
                && custom.snailBinding != null && custom.snailBinding.running();
    }

    private boolean running() {
        return context != null && context.valid() && context.clock().running();
    }

    public static boolean freezeOrDiscard(Snail snail) {
        if (snail.level().isClientSide()) return false;
        //? if <= 1.21.11 {
        /*if (!snail.getTags().contains(TAG)) return false;
        *///?} else {
        if (!snail.entityTags().contains(TAG)) return false;
        //?}
        var binding = LifeSeries.currentSeason instanceof CustomLife custom ? custom.snailBinding : null;
        if (binding == null || binding.owned.get(snail.serverData.getBoundPlayerUUID()) != snail) {
            snail.serverData.despawn();
            return true;
        }
        return !binding.running();
    }

    @Override public String saveState() {
        var positions = new HashMap<>(pending);
        owned.forEach((id, snail) -> {
            if (snail.isAlive()) positions.put(id, position(snail));
        });
        return GSON.toJson(new State(nextCheck, positions));
    }

    @Override public void restoreState(String data) {
        State saved = GSON.fromJson(data, State.class);
        nextCheck = saved.nextCheck();
        pending.clear();
        saved.positions().forEach((id, pos) -> {
            var snail = owned.get(id);
            if (snail == null || !snail.isAlive()) pending.put(id, pos);
        });
    }

    private static Position position(Snail snail) {
        BlockPos pos = snail.blockPosition();
        return new Position(snail.level().dimension().toString(), pos.getX(), pos.getY(), pos.getZ(),
                snail.getAirSupply(), snail.serverData.dontAttackFor);
    }

    private record State(long nextCheck, Map<UUID, Position> positions) {}
    private record Position(String level, int x, int y, int z, int air, int grace) {}
}
