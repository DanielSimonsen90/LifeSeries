package net.mat0u5.lifeseries.seasons.season.customlife;

import net.mat0u5.lifeseries.seasons.twist.TwistIds;
import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.seasons.season.aprilfools.simplelife.SimpleTraders;
import net.mat0u5.lifeseries.seasons.twist.Twist;
import net.mat0u5.lifeseries.seasons.twist.TwistActivationContext;
import net.mat0u5.lifeseries.utils.other.TaskScheduler;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.equine.TraderLlama;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;

import java.util.ArrayList;
import java.util.UUID;

import static net.mat0u5.matlib.MatLib.server;

public final class CustomLifeTraders implements Twist {
    static final String ID = TwistIds.SIMPLE_TRADERS;
    private static final String TAG_PREFIX = "lifeseries.custom_traders.";
    private final CustomLife season;
    private UUID generation = UUID.randomUUID();
    private SimpleTraders traders = new SimpleTraders(tag(), true);

    CustomLifeTraders(CustomLife season) {
        this.season = season;
    }

    private String tag() {
        return TAG_PREFIX + generation;
    }

    @Override public String id() {
        return ID;
    }

    @Override public void activate(TwistActivationContext context) {
        season.traderTag = tag();
        var world = server;
        context.own(() -> {
            season.traderTag = null;
            TaskScheduler.schedulePriorityTask(1, () -> {
                if (world == null || world != server) return;
                // Reload and failed transitions can reattach the same generation before this task runs.
                var expired = new ArrayList<Entity>();
                for (var level : world.getAllLevels()) {
                    for (Entity entity : level.getAllEntities()) {
                        if (isExpiredTrader(entity)) expired.add(entity);
                    }
                }
                expired.forEach(Entity::discard);
            });
        });
    }

    @Override public void onSessionTick() {
        if (server != null) traders.tick(server);
    }

    @Override public String saveState() {
        return generation + ":" + traders.cooldown();
    }

    @Override public void restoreState(String state) {
        String[] parts = state.split(":", 2);
        if (parts.length != 2) throw new IllegalArgumentException("Invalid trader checkpoint");
        generation = UUID.fromString(parts[0]);
        traders = new SimpleTraders(tag(), true);
        traders.restoreCooldown(Integer.parseInt(parts[1]));
    }

    /** Tag ownership also covers entities whose chunks were unloaded at deactivation. */
    public static boolean discardExpiredTrader(Entity entity) {
        if (!isExpiredTrader(entity)) return false;
        entity.discard();
        return true;
    }

    private static boolean isExpiredTrader(Entity entity) {
        if (!(entity instanceof WanderingTrader || entity instanceof TraderLlama) || entity.level().isClientSide()) {
            return false;
        }
        String activeTag = LifeSeries.currentSeason instanceof CustomLife custom ? custom.traderTag : null;
        //? if <= 1.21.11 {
        /*var tags = entity.getTags();
        *///?} else {
        var tags = entity.entityTags();
        //?}
        for (String tag : tags) {
            if (tag.startsWith(TAG_PREFIX) && !tag.equals(activeTag)) {
                return true;
            }
        }
        return false;
    }
}
