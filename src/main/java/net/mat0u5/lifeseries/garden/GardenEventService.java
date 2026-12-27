package net.mat0u5.lifeseries.garden;

import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.command.LifeSeriesCommand;
import net.mat0u5.lifeseries.seasons.session.Session;
import net.mat0u5.lifeseries.seasons.season.doublelife.*;
import net.mat0u5.lifeseries.seasons.season.wildlife.WildLifeConfig;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.*;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.snails.Snails;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.*;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.trivia.TriviaQuestionPacks;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.mat0u5.lifeseries.utils.interfaces.IPlayer;
import net.mat0u5.lifeseries.network.LifeSeriesNetworkHandlerServer;
import net.mat0u5.matlib.utils.other.Time;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import java.util.*;

import static net.mat0u5.lifeseries.LifeSeries.*;
import static net.mat0u5.matlib.MatLib.server;

public final class GardenEventService {
    private static Session session;
    private static MinecraftServer ownerServer;
    private static String series;
    private static GardenEventConfig config;
    private static GardenEventScheduler scheduler;
    private static boolean initialRolled, finale, warned, rolling, lifeTradingAnnounced;
    private static long lastRoll;
    private static GardenFinale finaleController;
    private static final Map<UUID,String> participants=new HashMap<>();
    private static final Map<UUID,GardenFinale.Location> locations=new HashMap<>();
    private static Set<UUID> previous = Set.of();
    private static final Set<String> pendingWildcards=new LinkedHashSet<>();
    private static boolean wildcardAnimation;
    private GardenEventService() {}

    public static boolean active() { return session != null && session == currentSession && ownerServer == server; }
    public static Integer fixedStartingLives() { return active()?preset().startingLives:null; }
    public static boolean wildlife() { return active() && "wildlife".equals(series); }
    public static boolean finale() { return active() && finale; }
    private static GardenEventConfig.Preset preset() { return config.sessions.get(series); }
    private static long elapsed() { return currentSession.getPassedTime().getTicks(); }
    private static void reply(CommandSourceStack source, String text) { source.sendSuccess(()->Component.literal(text),false); }
    public static GardenEventConfig config() throws Exception {
        if(config==null) config=GardenEventConfig.load();
        return config;
    }
    public static String reload() throws Exception {
        GardenEventConfig candidate=GardenEventConfig.load();
        if(active() && wildlife() && candidate.sessions.get(series).triviaQuestions!=null
                && TriviaQuestionPacks.getFolder(candidate.sessions.get(series).triviaQuestions)==null)
            throw new IllegalArgumentException("Invalid trivia pack");
        String changes=GardenEventConfig.changes(config,candidate);
        config=candidate;
        if(wildlife()) for(ServerPlayer p:PlayerUtils.getAllPlayers()) personalize(p);
        return changes;
    }
    public static String addPlayers(Collection<ServerPlayer> players) throws Exception {
        GardenEventConfig candidate=config().copy();
        int added=0;
        for(ServerPlayer p:players) if(candidate.player(p.getScoreboardName())==null) {
            candidate.players.put(p.getScoreboardName(),new GardenEventConfig.Player()); added++;
        }
        applyConfig(candidate);
        return "Added "+added+" player(s); existing entries preserved.";
    }
    public static String setPlayer(String name,String property,String value) throws Exception {
        GardenEventConfig candidate=config().copy();
        GardenEventConfig.Player player=candidate.player(name);
        if(player==null) throw new IllegalArgumentException("Player is not registered");
        if(property.equals("superpower")) player.superpower=value.toLowerCase(Locale.ROOT);
        else if(property.equals("snailName")) player.snailName=value;
        else throw new IllegalArgumentException("Unknown property");
        applyConfig(candidate);
        return "Updated "+name+" "+property+" for future assignments.";
    }
    private static void applyConfig(GardenEventConfig candidate) throws Exception {
        candidate.validate(); candidate.save(); config=candidate;
        if(wildlife()) for(ServerPlayer player:PlayerUtils.getAllPlayers()) personalize(player);
    }
    public static void start(CommandSourceStack source,String id) throws Exception {
        if(active() || currentSession.statusStarted() || currentSession.statusPaused())
            throw new IllegalStateException("A session is already running");
        reload();
        GardenEventConfig.Preset p=config.sessions.get(id);
        if(p==null) throw new IllegalArgumentException("Unknown series");
        if(id.equals("wildlife") && p.triviaQuestions!=null && TriviaQuestionPacks.getFolder(p.triviaQuestions)==null)
            throw new IllegalArgumentException("Missing or incomplete trivia pack");
        if(!LifeSeries.getSeason().getId().equals(id)) new LifeSeriesCommand().setSeasonFinal(source,id,"-noGui");
        if(!LifeSeries.getSeason().getId().equals(id)) throw new IllegalStateException("Season switch failed");
        ownerServer=server; session=currentSession; series=id; scheduler=new GardenEventScheduler();
        initialRolled=false; rolling=false; finale=false; warned=false; lifeTradingAnnounced=false; participants.clear(); locations.clear(); pendingWildcards.clear(); wildcardAnimation=false; finaleController=null; lastRoll=-1; previous=Set.of();
        try {
            seasonConfig.BOOGEYMAN.set(p.boogeyman.enabled);
            seasonConfig.BOOGEYMAN_INFINITE.set(false);
            seasonConfig.BOOGEYMAN_ADVANCED_DEATHS.set(false);
            seasonConfig.BOOGEYMAN_STEAL_LIFE.set(false);
            seasonConfig.LIVES_RANDOMIZE.set(id.equals("lastlife"));
            seasonConfig.LIVES_RANDOMIZE_MINUTE.set(p.lifeAssignmentMinute);
            if(p.startingLives!=null) seasonConfig.DEFAULT_LIVES.set(p.startingLives);
            seasonConfig.LIVES_RANDOMIZE_MIN.set(p.startingLives!=null?p.startingLives:p.minimumLives);
            seasonConfig.LIVES_RANDOMIZE_MAX.set(p.startingLives!=null?p.startingLives:p.maximumLives);
            seasonConfig.LIVES_RANDOMIZE_CUSTOMAVG.set(false);
            //? if >= 1.20.3 {
            seasonConfig.TICK_FREEZE_NOT_IN_SESSION.set(true);
            //?}
            if(currentSeason instanceof DoubleLife doubleLife) {
                // Garden is a fresh match, not a continuation of saved offline links.
                doubleLife.resetAllSoulmates();
                DoubleLifeConfig.get().SOULBOUND_BOOGEYMAN.set(p.boogeyman.soulbound);
                DoubleLifeConfig.get().SOULBOUND_LIVES.set(true);
                DoubleLifeConfig.get().BREAKUP_LAST_PAIR_STANDING.set(false);
            }
            if(wildlife()) {
                if(p.triviaQuestions!=null) WildLifeConfig.get().WILDCARD_TRIVIA_QUESTION_PACK.set(p.triviaQuestions);
                for(ServerPlayer player:PlayerUtils.getAllPlayers()) personalize(player);
            }
            livesManager.reload();
            for(ServerPlayer player:PlayerUtils.getAllFunctioningPlayers()) {
                livesManager.setPlayerLives(player,id.equals("lastlife")?10:p.startingLives);
            }
            currentSession.setSessionLength(Time.infinite());
            if(!currentSession.sessionStart()) throw new IllegalStateException("Native session start failed");
        } catch(Exception e) { clear(); throw e; }
        reply(source,"Garden session starting: "+id);
    }
    public static void resetStartingWorld() {
        if(!active() || server==null) return;
        for(var level:server.getAllLevels()) {
            List<net.minecraft.world.entity.Entity> hostile=new ArrayList<>();
            for(var entity:level.getAllEntities()) {
                if(entity instanceof net.minecraft.world.entity.monster.Enemy || entity instanceof net.minecraft.world.entity.item.ItemEntity || entity instanceof net.minecraft.world.entity.ExperienceOrb) hostile.add(entity);
            }
            // Discard instead of generating drops and XP at the starting locations.
            hostile.forEach(net.minecraft.world.entity.Entity::discard);
        }
        net.mat0u5.lifeseries.utils.other.OtherUtils.executeCommand("time set 0");
        for(ServerPlayer player:PlayerUtils.getAllFunctioningPlayers()) {
            player.getInventory().clearContent();
            player.containerMenu.broadcastChanges();
            player.setExperienceLevels(0);
            player.setExperiencePoints(0);
            player.totalExperience=0;
            player.removeAllEffects();
            player.setHealth(player.getMaxHealth());
            player.getFoodData().setFoodLevel(20);
            player.getFoodData().setSaturation(20.0f);
            ((net.mat0u5.lifeseries.utils.interfaces.IHungerManager) player.getFoodData()).ls$setExhaustionLevel(0.0f);
            player.clearFire();
        }
    }
    public static void clear() {
        if(active()) for(ServerPlayer player:PlayerUtils.getAllPlayers()) {
            net.mat0u5.lifeseries.network.packets.simple.SimplePackets.EVACUATION_HUD.sendToClient("",player);
            net.mat0u5.lifeseries.network.packets.simple.SimplePackets.GARDEN_BOOGEYMAN_HUD.sendToClient("",player);
        }
        session=null; ownerServer=null; series=null; scheduler=null; config=null;
        finale=false; rolling=false; previous=Set.of(); finaleController=null; participants.clear(); locations.clear(); pendingWildcards.clear(); wildcardAnimation=false;
        SuperpowersWildcard.preAssignedSuperpowers.clear();
    }
    public static void stop() { requireActive(); currentSession.sessionEnd(); clear(); }
    private static void requireActive() { if(!active()) throw new IllegalStateException("No active Garden session"); }
    public static void pause() {
        requireActive();
        if(!currentSession.statusStarted()) throw new IllegalStateException("Session not running");
        currentSession.queuePause(currentSession.getPassedTime(),Time.hours(10000));
    }
    public static void resume() {
        requireActive();
        if(!currentSession.statusPaused()) throw new IllegalStateException("Session not paused");
        currentSession.discardAllQueuedPauses();
        if(currentSession.statusPaused()) currentSession.sessionPause();
    }
    public static String status() {
        if(!active()) return "No active Garden session";
        return series+" | "+(currentSession.statusPaused()?"paused":currentSession.statusStarted()?"running":"starting")
                +" | "+elapsed()/20+"s | finale="+finale+" | phases="+scheduler.activated()
                +(finaleController==null?"":" | "+finaleController.status());
    }
    public static void next() {
        requireActive();
        if(!wildlife() || !currentSession.statusStarted() || finale) throw new IllegalStateException("No available wildcard phase");
        if(!scheduler.next(elapsed(),preset().wildcards,GardenEventService::queueWildcard))
            throw new IllegalStateException("No remaining wildcard phases");
        playPendingWildcards();
    }
    public static void personalize(ServerPlayer player) {
        if(!wildlife()) return;
        var p=config.player(player.getScoreboardName());
        if(!SuperpowersWildcard.hasPower(player)) {
            SuperpowersWildcard.preAssignedSuperpowers.remove(player.getUUID());
            if(p!=null && p.superpower!=null && !p.superpower.equalsIgnoreCase("random"))
                SuperpowersWildcard.preAssignedSuperpowers.put(player.getUUID(),Superpowers.valueOf(p.superpower.toUpperCase(Locale.ROOT)));
        }
        if(!WildcardManager.isActiveWildcard(Wildcards.SNAILS)) {
            if(p==null || p.snailName==null || p.snailName.equalsIgnoreCase("default")) Snails.snailNames.remove(player.getUUID());
            else Snails.snailNames.put(player.getUUID(),p.snailName);
        }
    }
    public static String configuredSnailName(net.minecraft.world.entity.player.Player player) {
        if(!wildlife() || player==null) return null;
        var entry=config.player(player.getScoreboardName());
        return entry==null || entry.snailName==null ? "default":entry.snailName;
    }
    public static boolean deniedPair(ServerPlayer a,ServerPlayer b) {
        if(!active()) return false;
        for(var pair:config.sessions.get("doublelife").soulmates.deniedPairs)
            if(pair.get(0).equalsIgnoreCase(a.getScoreboardName()) && pair.get(1).equalsIgnoreCase(b.getScoreboardName())
                || pair.get(1).equalsIgnoreCase(a.getScoreboardName()) && pair.get(0).equalsIgnoreCase(b.getScoreboardName())) return true;
        return false;
    }
    private static void queueWildcard(String id) {
        if(finale && id.equals("size_shifting")) return;
        if(!WildcardManager.isActiveWildcard(Wildcards.valueOf(id.toUpperCase(Locale.ROOT)))) pendingWildcards.add(id);
    }
    private static void playPendingWildcards() {
        if(wildcardAnimation || pendingWildcards.isEmpty()) return;
        wildcardAnimation=true;
        Session expected=session;
        GardenEventScheduler generation=scheduler;
        WildcardManager.playActivation(()->{
            wildcardAnimation=false;
            var batch=new ArrayList<>(pendingWildcards);
            pendingWildcards.clear();
            for(String id:batch) activateWildcard(id);
        },()->active() && session==expected && scheduler==generation);
    }
    private static void activateWildcard(String id) {
        if(finale && id.equals("size_shifting")) return;
        Wildcards type=Wildcards.valueOf(id.toUpperCase(Locale.ROOT));
        if(WildcardManager.isActiveWildcard(type)) return;
        if(type==Wildcards.SUPERPOWERS) for(ServerPlayer p:PlayerUtils.getAllPlayers()) personalize(p);
        Wildcard wildcard=type.getInstance();
        if(wildcard==null) throw new IllegalStateException("Unsupported wildcard");
        WildcardManager.activeWildcards.put(type,wildcard);
        wildcard.activate();
        LifeSeriesNetworkHandlerServer.sendUpdatePackets();
    }
    public static void beginFinale() {
        requireActive();
        if(!currentSession.statusStarted()) throw new IllegalStateException("Session not running");
        if(finale) return;
        if(wildlife()) {
            pendingWildcards.clear();
            for(var phase:preset().wildcards) for(String id:phase.activate)
                if(!id.equalsIgnoreCase("size_shifting")) activateWildcard(id.toLowerCase(Locale.ROOT));
            Wildcard size=WildcardManager.activeWildcards.remove(Wildcards.SIZE_SHIFTING);
            if(size!=null) size.deactivate();
        }
        finale=true;
        finaleController=new GardenFinale(ownerServer,elapsed(),finaleSettings(),locations);
        if(wildlife()) PlayerUtils.broadcastMessage(Component.literal("Size shifting has ended. You will gradually return to normal size."));
        PlayerUtils.broadcastMessage(Component.literal("The finale has begun!"));
        LifeSeriesNetworkHandlerServer.sendUpdatePackets();
    }
    public static void remindFinale(ServerPlayer player) {
        if(!finale() || ((IPlayer)player).ls$isWatcher() || !((IPlayer)player).ls$isAlive()) return;
        boolean away=((IPlayer)player).ls$getServerLevel().dimension()!=net.minecraft.world.level.Level.OVERWORLD;
        player.sendSystemMessage(Component.literal(away
            ?"The finale is active! Return to the Overworld immediately. The dimension border will close."
            :"The finale is active! Stay in the Overworld and watch the world border.").withStyle(net.minecraft.ChatFormatting.RED));
    }
    public static boolean permitsDimension(net.minecraft.server.level.ServerLevel from,net.minecraft.server.level.ServerLevel to) {
        return !finale() || finaleController==null || finaleController.permits(from,to);
    }
    private static void trackParticipants() {
        for(ServerPlayer p:PlayerUtils.getAllPlayers()) rememberLocation(p);
    }
    public static void rememberLocation(ServerPlayer p) {
        if(!active()) return;
        IPlayer data=(IPlayer)p;
        if(!data.ls$isWatcher() && data.ls$isAlive()) {
            participants.put(p.getUUID(),p.getScoreboardName());
            locations.put(p.getUUID(),new GardenFinale.Location(p.getScoreboardName(),data.ls$getServerLevel().dimension(),p.blockPosition()));
        } else locations.remove(p.getUUID());
    }
    private static boolean finishIfWinner() {
        if(participants.size()<2) return false;
        List<UUID> remaining=new ArrayList<>();
        for(var e:participants.entrySet()) {
            Integer lives=livesManager.getScoreLives(e.getValue());
            if(lives==null || lives>0) remaining.add(e.getKey());
        }
        if(remaining.isEmpty()) {
            PlayerUtils.broadcastMessage(Component.literal("No survivors remain."));
            currentSession.sessionEnd(); return true;
        }
        if(remaining.size()==1 || remaining.size()==2 && currentSeason instanceof DoubleLife dl
            && Objects.equals(dl.getSoulmateUUID(remaining.get(0)),remaining.get(1))) {
            PlayerUtils.broadcastMessage(Component.literal("Winner"+(remaining.size()==2?"s":"")+": "+String.join(" & ",remaining.stream().map(participants::get).toList())));
            currentSession.sessionEnd(); return true;
        }
        return false;
    }
    private static boolean isDenied(ServerPlayer p) {
        return config.boogeyman.blacklistedPlayers.stream().anyMatch(n->n.equalsIgnoreCase(p.getScoreboardName()));
    }
    private static int count(ServerPlayer p) {
        return config.boogeyman.selectionCounts.entrySet().stream().filter(e->e.getKey().equalsIgnoreCase(p.getScoreboardName())).map(Map.Entry::getValue).findFirst().orElse(0);
    }
    public static long curseDeadline() {
        return active()?elapsed()+1200L*(finale?finaleSettings().curseDurationMinutes:preset().boogeyman.curseDurationMinutes):-1;
    }
    public static void tickCurse(net.mat0u5.lifeseries.seasons.boogeyman.Boogeyman curse) {
        if(!active() || !currentSession.statusStarted() || curse.gardenDeadline<0 || curse.cured || curse.failed || curse.died) return;
        long remaining=curse.gardenDeadline-elapsed();
        ServerPlayer player=curse.getPlayer();
        if(remaining<=0) {
            var manager=currentSeason.boogeymanManager;
            if(player!=null) manager.playerFailBoogeyman(player,true);
            else {
                curse.failed=true;
                Integer lives=livesManager.getScoreLives(curse.name);
                if(lives!=null && lives>1) livesManager.setScore(curse.name,1);
                PlayerUtils.broadcastMessage(Component.literal(curse.name+" failed the Boogeyman curse."));
            }
            return;
        }
        if(player!=null) {
            long seconds=(remaining+19)/20;
            if(seconds<=300 && !curse.gardenWarned) {
                curse.gardenWarned=true;
                player.sendSystemMessage(Component.literal("Boogeyman curse: "+(seconds/60)+"m "+(seconds%60)+"s left! Fail to cure it and you become red.").withStyle(net.minecraft.ChatFormatting.RED));
            }

        }
    }
    private static boolean hasActiveRoll() {
        return currentSeason.boogeymanManager.boogeymen.stream().anyMatch(x->!x.cured&&!x.failed&&!x.died);
    }
    private static List<List<UUID>> groups() {
        List<ServerPlayer> alive=livesManager.getAlivePlayers();
        if(alive.size()<2) return List.of();

        List<ServerPlayer> nonRed=new ArrayList<>(livesManager.getNonRedPlayers());
        List<ServerPlayer> eligible=new ArrayList<>(nonRed);
        eligible.removeIf(p->!alive.contains(p)||!((IPlayer)p).ls$isAlive()||isDenied(p));

        List<List<UUID>> groups=new ArrayList<>();
        for(ServerPlayer p:eligible) {
            List<UUID> group;
            if(currentSeason instanceof DoubleLife dl && DoubleLife.SOULBOUND_BOOGEYMAN.get()) {
                ServerPlayer other=dl.getSoulmate(p);
                if(other==null || !eligible.contains(other)) continue;
                group=List.of(p.getUUID(),other.getUUID());
            } else group=List.of(p.getUUID());

            // Match the native cure rule: red victims are only valid when
            // there is no other non-red player. A soulmate cannot be a victim.
            boolean hasOtherNonRed=nonRed.stream().anyMatch(other->other!=p);
            boolean hasVictim=alive.stream().anyMatch(other->
                !group.contains(other.getUUID()) && (!hasOtherNonRed || !((IPlayer)other).ls$isOnLastLife(true)));
            if(hasVictim) groups.add(group);
        }
        return groups;
    }
    public static boolean roll() throws Exception {
        requireActive();
        if(rolling || !currentSession.statusStarted() || hasActiveRoll() || !preset().boogeyman.enabled || initialRolled && !finale) return false;
        if(lastRoll>=0 && elapsed()-lastRoll<1200L*finaleSettings().rerollIntervalMinutes || groups().isEmpty()) return false;
        rolling=true;
        currentSeason.boogeymanManager.prepareGardenRoll();
        return true;
    }
    public static boolean rolling() { return active() && rolling; }
    public static boolean completeRoll() throws Exception {
        if(!rolling()) return false;
        rolling=false;
        return selectRoll();
    }
    private static boolean selectRoll() throws Exception {
        requireActive();
        if(!currentSession.statusStarted() || hasActiveRoll() || !preset().boogeyman.enabled) return false;
        if(initialRolled && !finale) return false;
        if(lastRoll>=0 && elapsed()-lastRoll<1200L*finaleSettings().rerollIntervalMinutes) return false;
        var candidates=groups();
        Map<UUID,Integer> counts=new HashMap<>();
        for(ServerPlayer p:PlayerUtils.getAllPlayers()) counts.put(p.getUUID(),count(p));
        var selected=GardenBoogeymanSelection.choose(candidates,Set.of(),counts,previous,new Random());
        if(selected.isEmpty()) return false;
        var manager=currentSeason.boogeymanManager;
        List<ServerPlayer> winners=new ArrayList<>(), others=new ArrayList<>();
        for(ServerPlayer p:livesManager.getAlivePlayers()) {
            if(selected.get().contains(p.getUUID())) winners.add(p); else others.add(p);
        }
        if(winners.size()!=selected.get().size()) return false;
        manager.resetBoogeymen();
        manager.handleBoogeymanLists(others,winners);
        Set<UUID> actual=new HashSet<>();
        for(var chosen:manager.boogeymen) {
            if(!actual.add(chosen.uuid)) continue;
            String name=GardenEventConfig.normalize(chosen.name);
            int old=config.boogeyman.selectionCounts.entrySet().stream().filter(e->e.getKey().equalsIgnoreCase(name)).map(Map.Entry::getValue).findFirst().orElse(0);
            config.boogeyman.selectionCounts.keySet().removeIf(k->k.equalsIgnoreCase(name));
            config.boogeyman.selectionCounts.put(name,old+1);
        }
        if(actual.isEmpty()) return false;
        initialRolled=true; lastRoll=elapsed(); previous=Set.copyOf(actual);
        config.save();
        return true;
    }
    private static GardenEventConfig.Finale finaleSettings() {
        return preset().finale==null?new GardenEventConfig.Finale():preset().finale;
    }
    public static void deny(String name,boolean deny) throws Exception {
        GardenEventConfig c=config();
        c.boogeyman.blacklistedPlayers.removeIf(n->n.equalsIgnoreCase(name));
        if(deny)c.boogeyman.blacklistedPlayers.add(name);
        c.save();
    }
    public static void reset() throws Exception {
        GardenEventConfig c=config(); c.boogeyman.blacklistedPlayers.clear(); c.boogeyman.selectionCounts.clear(); c.save(); previous=Set.of();
    }
    public static String list() throws Exception {
        GardenEventConfig c=config();
        return "Excluded: "+c.boogeyman.blacklistedPlayers+" | Counts: "+c.boogeyman.selectionCounts
            +(active()?" | Eligible groups: "+groups().stream().map(g->g.stream().map(PlayerUtils::getPlayer).filter(Objects::nonNull).map(ServerPlayer::getScoreboardName).toList()).toList():"");
    }
    public static void tick() {
        if(!active() || !currentSession.statusStarted()) return;
        try {
            long ticks=elapsed();
            trackParticipants();
            if("lastlife".equals(series) && livesManager.assignedLivesFinished && !lifeTradingAnnounced) {
                lifeTradingAnnounced=true;
                PlayerUtils.broadcastMessage(Component.literal("Life Trading").withStyle(net.minecraft.ChatFormatting.GOLD,net.minecraft.ChatFormatting.BOLD));
                PlayerUtils.broadcastMessage(Component.literal("You can give one of your lives to another player using ").append(Component.literal("/givelife <player>").withStyle(net.minecraft.ChatFormatting.YELLOW)).append(Component.literal(".")));
                PlayerUtils.broadcastMessage(Component.literal("Lives can be gifted, traded, or used to negotiate alliances. You cannot give away your final life or revive an eliminated player."));
            }
            if(ticks%20==0) {
                for(var curse:new ArrayList<>(currentSeason.boogeymanManager.boogeymen)) tickCurse(curse);
                for(ServerPlayer player:PlayerUtils.getAllPlayers()) {
                    String state="";
                    for(var curse:currentSeason.boogeymanManager.boogeymen) {
                        if(!curse.uuid.equals(player.getUUID()) || curse.gardenDeadline<0 || curse.cured || curse.failed || curse.died) continue;
                        long seconds=Math.max(0,(curse.gardenDeadline-ticks+19)/20);
                        state=String.format(Locale.ROOT,"%d:%02d",seconds/60,seconds%60);
                        break;
                    }
                    net.mat0u5.lifeseries.network.packets.simple.SimplePackets.GARDEN_BOOGEYMAN_HUD.sendToClient(state,player);
                }
            }
            if(ticks>2400 && finishIfWinner()) return;
            if(wildlife()&&!finale) {
                scheduler.tick(ticks,preset().wildcards,GardenEventService::queueWildcard);
                playPendingWildcards();
            }
            if(!initialRolled && preset().boogeyman.enabled && ticks>=preset().boogeyman.activationMinute*1200L && ticks%20==0) roll();
            if(preset().finale!=null && preset().finale.automatic && !finale) {
                long start=preset().finale.activationMinute*1200L;
                if(!warned && ticks>=start-6000) { warned=true; PlayerUtils.broadcastMessage(Component.literal("The finale approaches in five minutes!")); }
                if(ticks>=start) beginFinale();
            }
            if(finale && finaleController!=null) finaleController.tick(ticks);
            if(finale && ticks%20==0 && !hasActiveRoll()) roll();
        } catch(Exception e) {
            LifeSeries.LOGGER.error("Garden event tick failed",e);
        }
    }
}
