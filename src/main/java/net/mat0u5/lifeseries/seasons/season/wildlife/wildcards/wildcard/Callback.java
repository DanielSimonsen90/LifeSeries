package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard;

import net.mat0u5.lifeseries.seasons.twist.WildcardRotation;
import net.mat0u5.lifeseries.config.modifiable.ModifiableSound;
import net.mat0u5.lifeseries.config.modifiable.ModifiableText;
import net.mat0u5.lifeseries.network.LifeSeriesNetworkHandlerServer;
import net.mat0u5.lifeseries.seasons.season.wildlife.WildLifeConfig;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.Wildcard;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.WildcardManager;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.Wildcards;
import net.mat0u5.lifeseries.seasons.session.SessionTranscript;
import net.mat0u5.lifeseries.utils.other.TaskScheduler;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.mat0u5.matlib.config.entry.ConfigRef;
import net.mat0u5.matlib.utils.other.Time;
import net.mat0u5.matlib.utils.player.PlayerListReference;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static net.mat0u5.lifeseries.LifeSeries.currentSession;

public class Callback extends Wildcard {
    private static final Random rnd = new Random();
    private static int activatedAt = -1;

    private static Time infiniteSessionFakeTime = Time.hours(2);
    public static final ConfigRef<Double> TURN_OFF = ConfigRef.of(() -> WildLifeConfig.get().WILDCARD_CALLBACK_TURN_OFF); // When all wildcards stop
    public static final int INITIAL_ACTIVATION_INTERVAL_DEFAULT = 300*20;
    public static int INITIAL_ACTIVATION_INTERVAL = 300*20;
    public static int INITIAL_DEACTIVATION_INTERVAL = 30*20;
    public static final ConfigRef<Boolean> NERFED_WILDCARDS = ConfigRef.of(() -> WildLifeConfig.get().WILDCARD_CALLBACK_NERFED_WILDCARDS);

    private int nextActivationTick = -1;
    private int nextDeactivationTick = -1;
    public static boolean allWildcardsPhaseReached = false;
    private boolean preAllWildcardsPhaseReached = false;

    private static List<Wildcards> blacklistedWildcards = List.of(Wildcards.HUNGER);

    public static void setBlacklist(List<String> blacklist) {
        blacklistedWildcards = new ArrayList<>();
        for (String wildcardName : blacklist) {
            Wildcards wildcard = Wildcards.getFromString(wildcardName.trim());
            if (wildcard == null || wildcard == Wildcards.NULL) continue;
            blacklistedWildcards.add(wildcard);
        }
    }

    @Override
    public Wildcards getType() {
        return Wildcards.CALLBACK;
    }

    @Override
    public void tick() {
        if (!currentSession.validTime()) return;
        int passedTimeTicks = currentSession.getPassedTime().getTicks();
        int sessionLengthTicks = currentSession.isInfiniteSession() ? infiniteSessionFakeTime.getTicks() : currentSession.getSessionLength().getTicks();

        double sessionProgress = (double) (passedTimeTicks - activatedAt) / (sessionLengthTicks - activatedAt);

        if (nextActivationTick == -1) {
            nextActivationTick = passedTimeTicks + INITIAL_ACTIVATION_INTERVAL; // First activation after 5 minutes
        }

        if (sessionProgress >= TURN_OFF.get() && active) {
            deactivate();
            allWildcardsPhaseReached = true;
            return;
        }

        if (allWildcardsPhaseReached) return;

        double approachingEndPhase = WildcardRotation.allWildcardsThreshold(TURN_OFF.get(), sessionLengthTicks); // 5 minutes before the end
        if (sessionProgress >= approachingEndPhase) {
            activateAllWildcards();
            allWildcardsPhaseReached = true;
            return;
        }

        if (preAllWildcardsPhaseReached) return;
        double furtherApproachingEndPhase = WildcardRotation.finalRotationThreshold(TURN_OFF.get(), sessionLengthTicks); // 5.5 minutes before the end - no more actions
        if (sessionProgress >= furtherApproachingEndPhase) {
            if (WildcardManager.isActiveWildcard(Wildcards.TIME_DILATION)) {
                // Disable Time Dilation if it's active...
                WildcardManager.fadedWildcard();
                Wildcard wildcardInstance = WildcardManager.activeWildcards.get(Wildcards.TIME_DILATION);
                wildcardInstance.deactivate();
                WildcardManager.activeWildcards.remove(Wildcards.TIME_DILATION);
                LifeSeriesNetworkHandlerServer.sendUpdatePackets();
            }
            preAllWildcardsPhaseReached = true;
            return;
        }

        int targetActiveCount = getTargetActiveWildcardCount(sessionProgress, sessionLengthTicks);
        int currentActiveCount = Wildcards.getActiveWildcards().size()-1;

        if ((currentActiveCount < targetActiveCount && passedTimeTicks >= nextActivationTick) ||
                (passedTimeTicks >= nextActivationTick && nextActivationTick > 0)) {

            activateRandomWildcard();

            nextActivationTick = passedTimeTicks + WildcardRotation.activationInterval(INITIAL_ACTIVATION_INTERVAL, sessionProgress);
            nextDeactivationTick = passedTimeTicks + WildcardRotation.deactivationInterval(
                    INITIAL_DEACTIVATION_INTERVAL, sessionProgress, TURN_OFF.get());
        }

        if (currentActiveCount > targetActiveCount && nextDeactivationTick > 0 && passedTimeTicks >= nextDeactivationTick) {

            deactivateRandomWildcard();
            nextDeactivationTick = -1;
        }
    }

    private int getTargetActiveWildcardCount(double sessionProgress, int sessionLengthTicks) {
        double approachingEndPhase = WildcardRotation.allWildcardsThreshold(TURN_OFF.get(), sessionLengthTicks);
        return WildcardRotation.activeTarget(sessionProgress, approachingEndPhase);
    }

    @Override
    public void activate() {
        renewCallbacks();
        activatedAt = currentSession.getPassedTime().getTicks();
        nextActivationTick = -1;
        nextDeactivationTick = -1;
        allWildcardsPhaseReached = false;
        preAllWildcardsPhaseReached = false;
        //? if <= 1.20.3 {
        /*softActivateWildcard(getRandomInactiveWildcard());
        *///?} else {
        if (!blacklistedWildcards.contains(Wildcards.SIZE_SHIFTING)) {
            softActivateWildcard(Wildcards.SIZE_SHIFTING);
        }
        else {
            softActivateWildcard(getRandomInactiveWildcard());
        }
        //?}
        super.activate();
    }

    @Override
    public void deactivate() {
        deactivateAllWildcards();
        WildcardManager.scheduleForSession(50, () -> {
            if (currentSession.statusStarted()) {
                showEndingTitles();
            }
        });
        super.deactivate();
    }

    public static void showEndingTitles() {
        SessionTranscript.endingIsYours();
        List<ServerPlayer> players = PlayerUtils.getAllPlayers();
        PlayerUtils.sendTitleToPlayers(players, ModifiableText.WILDLIFE_MAKEITWILD_PT1.get(), 0, 90, 0);
        PlayerListReference ref = PlayerListReference.of(players);
        WildcardManager.scheduleForSession(80, () -> {
            var listNew = ref.get();
            ModifiableSound.WILDLIFE_WILDCARD_MAKEITWILD_1.broadcast(0.4f, 1);
            PlayerUtils.sendTitleToPlayers(listNew, ModifiableText.WILDLIFE_MAKEITWILD_PT2.get(), 0, 40, 0);
        });
        WildcardManager.scheduleForSession(110, () -> {
            var listNew = ref.get();
            ModifiableSound.WILDLIFE_WILDCARD_MAKEITWILD_2.broadcast(0.4f, 1);
            PlayerUtils.sendTitleToPlayers(listNew, ModifiableText.WILDLIFE_MAKEITWILD_PT3.get(), 0, 40, 0);
        });
        WildcardManager.scheduleForSession(140, () -> {
            var listNew = ref.get();
            ModifiableSound.WILDLIFE_WILDCARD_MAKEITWILD_3.broadcast(0.2f, 1);
            PlayerUtils.sendTitleToPlayers(listNew, ModifiableText.WILDLIFE_MAKEITWILD_PT4.get(), 0, 90, 20);

        });
    }

    public void activateAllWildcards() {
        List<Wildcards> inactiveWildcards = Wildcards.getInactiveWildcards();
        for (Wildcards wildcard : inactiveWildcards) {
            if (wildcard == Wildcards.CALLBACK) continue;
            if (blacklistedWildcards.contains(wildcard)) continue;
            Wildcard wildcardInstance = wildcard.getInstance();
            if (wildcardInstance == null) continue;
            WildcardManager.activeWildcards.put(wildcard, wildcardInstance);
        }

        WildcardManager.showDots();
        scheduleOwned(90, () -> {
            for (Wildcard wildcard : WildcardManager.activeWildcards.values()) {
                if (wildcard.active) continue;
                wildcard.activate();
            }
            WildcardManager.showRainbowCryptTitle(ModifiableText.WILDLIFE_WILDCARD_ACTIVATE_ALL_TITLE.getString());
        });
        scheduleOwned(92, LifeSeriesNetworkHandlerServer::sendUpdatePackets);

    }

    public void deactivateAllWildcards() {
        for (Wildcard wildcard : WildcardManager.activeWildcards.values()) {
            if (wildcard.getType() == Wildcards.CALLBACK) continue;
            wildcard.deactivate();
            PlayerUtils.broadcastMessage(ModifiableText.WILDLIFE_WILDCARD_FADED.get());
        }
        WildcardManager.activeWildcards.clear();
        ModifiableSound.WILDLIFE_WILDCARD_FADE.broadcast();
        LifeSeriesNetworkHandlerServer.sendUpdatePackets();
    }
    private Wildcards lastActivatedWildcard;
    public void activateRandomWildcard() {
        Wildcards wildcard = getRandomInactiveWildcard();
        if (wildcard == null) return;
        Wildcard wildcardInstance = wildcard.getInstance();
        if (wildcardInstance == null) return;
        WildcardManager.activeWildcards.put(wildcard, wildcardInstance);
        WildcardManager.activateWildcards();
        lastActivatedWildcard = wildcard;
    }

    public void deactivateRandomWildcard() {
        Wildcards wildcard = getRandomActiveWildcard();
        if (wildcard == null) return;
        Wildcard wildcardInstance = WildcardManager.activeWildcards.get(wildcard);
        if (wildcardInstance == null) return;
        wildcardInstance.deactivate();
        WildcardManager.activeWildcards.remove(wildcard);
        WildcardManager.fadedWildcard();
        LifeSeriesNetworkHandlerServer.sendUpdatePackets();
    }

    public Wildcards getRandomInactiveWildcard() {
        return WildcardRotation.choose(Wildcards.getInactiveWildcards(), this::excludedFromRotation, null, rnd);
    }

    public Wildcards getRandomActiveWildcard() {
        return WildcardRotation.choose(Wildcards.getActiveWildcards(), this::excludedFromRotation, lastActivatedWildcard, rnd);
    }

    private boolean excludedFromRotation(Wildcards wildcard) {
        return wildcard == Wildcards.CALLBACK || wildcard == Wildcards.EMPTY || blacklistedWildcards.contains(wildcard);
    }

    public void softActivateWildcard(Wildcards wildcard) {
        if (WildcardManager.isActiveWildcard(wildcard)) return;
        Wildcard wildcardInstance = wildcard.getInstance();
        if (wildcardInstance == null) return;
        WildcardManager.activeWildcards.put(wildcard, wildcardInstance);
        wildcardInstance.activate();
        scheduleOwned(2, LifeSeriesNetworkHandlerServer::sendUpdatePackets);
    }
}
