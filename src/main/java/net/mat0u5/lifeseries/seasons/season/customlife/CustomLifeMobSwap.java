package net.mat0u5.lifeseries.seasons.season.customlife;

import net.mat0u5.lifeseries.seasons.twist.TwistIds;
import com.google.gson.Gson;
import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.config.modifiable.ModifiableSound;
import net.mat0u5.lifeseries.seasons.season.wildlife.WildLifeConfig;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.MobSwap;
import net.mat0u5.lifeseries.seasons.session.SessionTranscript;
import net.mat0u5.lifeseries.seasons.twist.Twist;
import net.mat0u5.lifeseries.seasons.twist.TwistActivationContext;
import net.mat0u5.lifeseries.utils.other.OtherUtils;
import net.mat0u5.lifeseries.utils.other.TaskScheduler;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.equine.TraderLlama;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;

import java.util.ArrayList;
import java.util.UUID;

import static net.mat0u5.matlib.MatLib.server;

/** Runs Wild Life's spawn and transform waves with per-activation timers and entity ownership. */
public final class CustomLifeMobSwap implements Twist {
    static final String ID = TwistIds.MOB_SWAP;
    private static final String PREFIX = "lifeseries.custom_mob_swap.";
    private static final Gson GSON = new Gson();
    private final CustomLife season;
    private TwistActivationContext context;
    private UUID generation = UUID.randomUUID();
    private long started = -1;
    private long nextWave = -1;
    private long waveStarted = -1;
    private int spawnMobs;
    private int spawnTicks;
    private boolean running;

    CustomLifeMobSwap(CustomLife season) {
        this.season = season;
    }

    @Override public String id() { return ID; }

    @Override public void activate(TwistActivationContext activation) {
        context = activation;
        if (started < 0) {
            started = context.clock().elapsedTicks();
            nextWave = started + Math.min(2400, nextDelay(0));
        }
        MobSwap.initializeEntityEntries();
        season.mobSwap = this;
        running = true;
        var world = server;
        context.own(() -> {
            running = false;
            season.mobSwap = null;
            TaskScheduler.schedulePriorityTask(1, () -> {
                if (world == null || server != world) return;
                for (var level : world.getAllLevels()) {
                    var expired = new ArrayList<Entity>();
                    for (var entity : level.getAllEntities()) if (expired(entity)) expired.add(entity);
                    expired.forEach(Entity::discard);
                }
            });
        });
    }

    @Override public void pause() { running = false; }

    @Override public void resume() { running = true; }

    @Override public void onSessionTick() {
        long now = context.clock().elapsedTicks();
        if (waveStarted >= 0) {
            updateWave(now - waveStarted);
        } else if (now >= nextWave && now + delayEnd() < sessionLength()) {
            startWave(now);
        }
    }

    boolean trigger() {
        if (!running) return false;

        if (waveStarted < 0) startWave(context.clock().elapsedTicks());
        return true;
    }

    private void startWave(long now) {
        waveStarted = now;
        spawnMobs = Math.max(0, MobSwap.SPAWN_MOBS.get());
        if (LifeSeries.currentSession.isFinale()) spawnMobs = (int) (spawnMobs / 1.5);
        spawnTicks = Math.max(120, (int) (spawnMobs / 2.5));
        SessionTranscript.mobSwap();
        ModifiableSound.WILDLIFE_WILDCARD_FADE.play(PlayerUtils.getAllPlayers());
        MobSwap.removeMobs(CustomLifeMobSwap::eligible);
    }

    private void updateWave(long age) {
        if ((age > 120 && age <= spawnTicks && (spawnTicks - age) % 20 == 0)
                || (age >= spawnTicks && age <= spawnTicks + 140 && MobSwap.eggSounds.contains((int) (age - spawnTicks)))) {
            ModifiableSound.WILDLIFE_MOBSWAP_SPAWN.play(PlayerUtils.getAllPlayers());
        }
        if (age >= spawnTicks + 240) {
            double progress = progress(waveStarted);
            long wavesLeft = Math.max(1, (sessionLength() - waveStarted) / nextDelay(progress));
            double bossOdds = spawnMobs == 0 ? 0 : 2.0 * MobSwap.BOSS_CHANCE_MULTIPLIER.get() / (wavesLeft * spawnMobs);
            var players = PlayerUtils.getAllPlayers();
            ModifiableSound.WILDLIFE_MOBSWAP_SWAP_1.play(players, 0.2f, 1);
            ModifiableSound.WILDLIFE_MOBSWAP_SWAP_2.play(players, 0.2f, 1);
            MobSwap.transformMobs(progress, bossOdds, tag(), CustomLifeMobSwap::eligible);
            nextWave = Math.max(waveStarted + nextDelay(progress), context.clock().elapsedTicks() + 1);
            waveStarted = -1;
        }
    }

    private long nextDelay(double progress) {
        long first = 20L * WildLifeConfig.get().WILDCARD_MOBSWAP_START_SPAWN_DELAY.get();
        return Math.max(1L, (long) (first - progress * (first - delayEnd())));
    }

    private static long delayEnd() {
        return 20L * WildLifeConfig.get().WILDCARD_MOBSWAP_END_SPAWN_DELAY.get();
    }

    private static long sessionLength() {
        var session = LifeSeries.currentSession;
        return session.isInfiniteSession() ? 144000 : session.getSessionLength().getTicks();
    }

    private double progress(long now) {
        return OtherUtils.clamp((double) (now - started) / Math.max(1L, sessionLength() - started), 0.0, 1.0);
    }

    int animalCapacity() {
        if (!running || waveStarted < 0) return -1;
        long age = context.clock().elapsedTicks() - waveStarted;
        if (age >= spawnTicks + 140) return -1;
        return age < 120 ? 0 : spawnMobs;
    }

    boolean fastSpawning() { return animalCapacity() > 0; }

    private String tag() { return PREFIX + generation; }

    private static boolean eligible(Entity entity) {
        return entity instanceof Mob && !(entity instanceof WanderingTrader) && !(entity instanceof TraderLlama);
    }

    private static boolean expired(Entity entity) {
        if (!(entity instanceof Mob)) return false;
        String activeTag = LifeSeries.currentSeason instanceof CustomLife custom && custom.mobSwap != null
                ? custom.mobSwap.tag() : null;
        //? if <= 1.21.11 {
        /*var tags = entity.getTags();
        *///?} else {
        var tags = entity.entityTags();
        //?}
        return tags.stream().anyMatch(tag -> tag.startsWith(PREFIX) && !tag.equals(activeTag));
    }

    public static boolean discardExpiredMob(Entity entity) {
        if (!expired(entity)) return false;
        entity.discard();
        return true;
    }

    @Override public String saveState() {
        return GSON.toJson(new State(generation, started, nextWave, waveStarted, spawnMobs, spawnTicks));
    }

    @Override public void restoreState(String data) {
        var state = GSON.fromJson(data, State.class);
        generation = state.generation();
        started = state.started();
        nextWave = state.nextWave();
        waveStarted = state.waveStarted();
        spawnMobs = state.spawnMobs();
        spawnTicks = state.spawnTicks();
    }

    private record State(UUID generation, long started, long nextWave, long waveStarted, int spawnMobs, int spawnTicks) {}
}
