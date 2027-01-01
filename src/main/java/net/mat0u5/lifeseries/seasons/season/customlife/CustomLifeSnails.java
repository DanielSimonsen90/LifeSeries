package net.mat0u5.lifeseries.seasons.season.customlife;

import net.mat0u5.lifeseries.seasons.twist.TwistIds;
import com.google.gson.Gson;
import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.entity.snail.Snail;
import net.mat0u5.lifeseries.seasons.season.wildlife.WildLifeConfig;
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
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/** Adapts the native snail AI and player lookup to one Custom Life activation. */
public final class CustomLifeSnails implements Twist {
    static final String ID = TwistIds.SNAILS;
    private static final String TAG = "lifeseries_custom_snail";
    private static final Gson GSON = new Gson();
    private final CustomLife season;
    private final Map<UUID, List<Snail>> owned = new HashMap<>();
    private final Map<UUID, List<Position>> pending = new HashMap<>();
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
                    var expired = ownedSnails();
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
                despawnFor(id);
                continue;
            }
            removeWhere(id, snail -> !snail.isAlive() || snail.level() != player.level());
            fill(player);
        }
    }

    private static boolean eligible(ServerPlayer player) {
        return !((IPlayer) player).ls$isWatcher() && !((IPlayer) player).ls$isDead()
                && Snails.canHaveSnail(player);
    }

    private static int snailsPerPlayer() {
        return Math.max(1, WildLifeConfig.get().WILDCARD_SNAILS_PER_PLAYER.get());
    }

    private void fill(ServerPlayer player) {
        var id = player.getUUID();
        var snails = owned.computeIfAbsent(id, key -> new ArrayList<>());
        int limit = snailsPerPlayer();
        while (snails.size() > limit) discard(id, snails.remove(snails.size() - 1));
        while (snails.size() < limit) {
            var snail = spawn(player);
            if (snail == null) return;
            snails.add(snail);
        }
        pending.remove(id);
    }

    /** Resumes at the oldest position left behind by a disconnect or restart, if one is usable. */
    private Snail spawn(ServerPlayer player) {
        var positions = pending.get(player.getUUID());
        var last = positions == null || positions.isEmpty() ? null : positions.get(0);
        var level = ((IPlayer) player).ls$getServerLevel();
        BlockPos at = last == null ? null : new BlockPos(last.x(), last.y(), last.z());
        var snail = at != null && last.level().equals(level.dimension().toString()) && level.hasChunkAt(at)
                ? Snails.spawnSnailFor(player, at) : Snails.spawnSnailFor(player);
        if (snail == null) return null;

        snail.addTag(TAG);
        if (last != null) {
            snail.setAirSupply(last.air());
            snail.serverData.dontAttackFor = last.grace();
            positions.remove(0);
        }
        return snail;
    }

    void spawnFor(ServerPlayer player) {
        removeWhere(player.getUUID(), snail -> !snail.isAlive());
        fill(player);
    }

    /** Puts a teleported snail in the place of the one it replaces. False when the previous snail is not owned here. */
    boolean replace(ServerPlayer player, Snail previous, BlockPos pos) {
        var id = player.getUUID();
        var snails = owned.get(id);
        if (snails == null) return false;

        int index = snails.indexOf(previous);
        if (index < 0) return false;

        discard(id, previous);
        var snail = Snails.spawnSnailFor(player, pos);
        if (snail == null) {
            snails.remove(index);
            return true;
        }
        snail.addTag(TAG);
        snails.set(index, snail);
        return true;
    }

    void despawnFor(UUID player) {
        removeWhere(player, snail -> true);
        owned.remove(player);
        pending.remove(player);
    }

    void onRespawn(ServerPlayer player) {
        removeWhere(player.getUUID(), snail -> snail.level() == player.level() && player.distanceTo(snail) <= 15);
    }

    void onDisconnect(ServerPlayer player) {
        var id = player.getUUID();
        var snails = owned.get(id);
        if (snails == null || snails.isEmpty()) return;

        pending.put(id, new ArrayList<>(snails
                .stream()
                .map(CustomLifeSnails::position)
                .toList()));
        removeWhere(id, snail -> true);
        owned.remove(id);
    }

    private void removeWhere(UUID player, Predicate<Snail> condition) {
        var snails = owned.get(player);
        if (snails == null) return;

        snails.removeIf(snail -> {
            if (!condition.test(snail)) return false;

            discard(player, snail);
            return true;
        });
    }

    private void discard(UUID player, Snail snail) {
        if (!snail.isRemoved()) snail.serverData.despawn();
        Snails.snails.computeIfPresent(player, (id, entries) -> {
            entries.remove(snail);
            return entries.isEmpty() ? null : entries;
        });
    }

    private List<Snail> ownedSnails() {
        return owned
                .values()
                .stream()
                .flatMap(List::stream)
                .toList();
    }

    @Override public void pause() {
        ownedSnails().forEach(snail -> snail.serverData.resetAirPacket());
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
        if (binding == null || !binding.ownedSnails().contains(snail)) {
            snail.serverData.despawn();
            return true;
        }
        return !binding.running();
    }

    @Override public String saveState() {
        var positions = new HashMap<UUID, List<Position>>();
        pending.forEach((id, left) -> positions.put(id, new ArrayList<>(left)));
        owned.forEach((id, snails) -> snails
                .stream()
                .filter(Snail::isAlive)
                .forEach(snail -> positions
                        .computeIfAbsent(id, key -> new ArrayList<>())
                        .add(position(snail))));
        return GSON.toJson(new State(nextCheck, positions));
    }

    @Override public void restoreState(String data) {
        State saved = GSON.fromJson(data, State.class);
        nextCheck = saved.nextCheck();
        pending.clear();
        if (saved.snails() == null) return;

        saved.snails().forEach((id, positions) -> {
            var snails = owned.get(id);
            if (snails == null || snails.stream().noneMatch(Snail::isAlive)) pending.put(id, new ArrayList<>(positions));
        });
    }

    private static Position position(Snail snail) {
        BlockPos pos = snail.blockPosition();
        return new Position(snail.level().dimension().toString(), pos.getX(), pos.getY(), pos.getZ(),
                snail.getAirSupply(), snail.serverData.dontAttackFor);
    }

    private record State(long nextCheck, Map<UUID, List<Position>> snails) {}
    private record Position(String level, int x, int y, int z, int air, int grace) {}
}
