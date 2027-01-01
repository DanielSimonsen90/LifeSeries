package net.mat0u5.lifeseries.seasons.season.customlife;

import net.mat0u5.lifeseries.seasons.twist.TwistIds;
import net.mat0u5.lifeseries.seasons.season.VoteListControl;
import java.util.Collection;
import com.google.gson.Gson;
import net.mat0u5.lifeseries.config.modifiable.ModifiableText;
import net.mat0u5.lifeseries.network.LifeSeriesNetworkHandlerServer;
import net.mat0u5.lifeseries.seasons.season.nicelife.NiceLife;
import net.mat0u5.lifeseries.seasons.season.nicelife.NiceLifeConfig;
import net.mat0u5.lifeseries.seasons.season.nicelife.NiceLifeVotingManager;
import net.mat0u5.lifeseries.seasons.season.nicelife.NiceLifeVotingManager.VoteType;
import net.mat0u5.lifeseries.seasons.twist.Twist;
import net.mat0u5.lifeseries.seasons.twist.TwistActivationContext;
import net.mat0u5.lifeseries.utils.player.PlayerUtils;
import net.mat0u5.matlib.utils.player.TeamUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
//? if <= 26.1 {
/*import net.minecraft.ChatFormatting;
*///?} else {
import net.minecraft.world.scores.TeamColor;
//?}

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Runs the Nice Life ballots and membership rules independently of Trivia. */
final class CustomLifeVoting implements Twist, VoteListControl {
    static final String ID = TwistIds.NICE_NAUGHTY_VOTING;
    private static final String NICE_TEAM = "cl_nice_list";
    private static final String NAUGHTY_TEAM = "cl_naughty_list";
    private static final Gson GSON = new Gson();
    private final CustomLife season;
    private TwistActivationContext context;
    private final Map<UUID, UUID> ballots = new HashMap<>();
    private final Set<UUID> nice = new HashSet<>();
    private final Set<UUID> naughty = new HashSet<>();
    private final Map<UUID, MobEffectInstance> glows = new HashMap<>();
    private VoteType type = VoteType.NONE;
    private long closesAt;
    private boolean running;

    CustomLifeVoting(CustomLife season) {
        this.season = season;
    }

    @Override public String id() { return ID; }

    @Override public void activate(TwistActivationContext activation) {
        context = activation;
        season.voting = this;
        //~ if >= 26.2 'ChatFormatting' -> 'TeamColor' {
        TeamUtils.createTeam(NICE_TEAM, NiceLifeVotingManager.NICE_LIST_TEAM_NAME, TeamColor.LIGHT_PURPLE);
        TeamUtils.createTeam(NAUGHTY_TEAM, NiceLifeVotingManager.NAUGHTY_LIST_TEAM_NAME, TeamColor.DARK_PURPLE);
        //~}
        context.own(() -> {
            pause();
            season.voting = null;
            season.reloadAllPlayerTeams();
            TeamUtils.deleteTeam(NICE_TEAM);
            TeamUtils.deleteTeam(NAUGHTY_TEAM);
        });
        resume();
    }

    @Override public void pause() {
        running = false;
        NiceLifeVotingManager.sendVoteCounts(Map.of());
        PlayerUtils.getAllPlayers().forEach(this::releaseGlow);
        season.reloadAllPlayerTeams();
    }

    @Override public void resume() {
        running = true;
        if (type != VoteType.NONE && type != VoteType.NICE_LIST_LIFE) NiceLifeVotingManager.sendVoteCounts(tally());
        season.reloadAllPlayerTeams();
    }

    void start(boolean niceVote) {
        if (!running || type != VoteType.NONE) throw new IllegalStateException("An active session with no open vote is required");
        begin(niceVote ? VoteType.NICE_LIST : VoteType.NAUGHTY_LIST);
    }

    private void begin(VoteType newType) {
        type = newType;
        ballots.clear();
        NiceLifeVotingManager.sendVoteCounts(Map.of());
        closesAt = context.clock().elapsedTicks() + Math.max(20, 20L * NiceLifeConfig.get().VOTING_TIME.get());
        String label = switch (newType) {
            case NICE_LIST -> "Nice List";
            case NAUGHTY_LIST -> "Naughty List";
            case NICE_LIST_LIFE -> "Nice List reward";
            default -> throw new IllegalArgumentException("Invalid vote type");
        };
        var message = Component.literal(label + " vote opened. Use /vote.");
        if (type == VoteType.NICE_LIST_LIFE) {
            PlayerUtils.broadcastMessage(eligiblePlayers().stream().filter(this::canVote).toList(), message);
        } else {
            PlayerUtils.broadcastMessage(message);
        }
    }

    boolean open(ServerPlayer player) {
        if (!canVote(player)) return false;
        var targets = eligiblePlayers().stream().filter(target -> allowedTarget(player, target))
                .map(ServerPlayer::getScoreboardName).toList();
        if (targets.isEmpty()) return false;
        String label = switch (type) {
            case NICE_LIST -> "Nice List";
            case NAUGHTY_LIST -> "Naughty List";
            case NICE_LIST_LIFE -> ModifiableText.NICELIFE_NICELIST_VOTE_TITLE.getString();
            default -> throw new IllegalStateException("No open vote");
        };
        LifeSeriesNetworkHandlerServer.sendVoteScreenPacket(player, label, false, true, false, targets);
        return true;
    }

    boolean submit(ServerPlayer player, ServerPlayer target) {
        if (!canVote(player) || !allowedTarget(player, target)) return false;
        ballots.put(player.getUUID(), target.getUUID());
        if (type != VoteType.NICE_LIST_LIFE) NiceLifeVotingManager.sendVoteCounts(tally());
        return true;
    }

    private boolean canVote(ServerPlayer player) {
        if (!running || type == VoteType.NONE || !eligible(player)) return false;
        return type == VoteType.NICE_LIST_LIFE ? nice.contains(player.getUUID()) : !ballots.containsKey(player.getUUID());
    }

    private boolean allowedTarget(ServerPlayer voter, ServerPlayer candidate) {
        if (!eligible(candidate)) return false;
        return switch (type) {
            case NICE_LIST -> !candidate.getUUID().equals(voter.getUUID());
            case NAUGHTY_LIST -> NiceLifeVotingManager.REDS_ON_NAUGHTY_LIST.get()
                    || !season.livesManager.isOnLastLife(candidate, false);
            case NICE_LIST_LIFE -> !nice.contains(candidate.getUUID());
            default -> false;
        };
    }

    private boolean eligible(ServerPlayer player) {
        return player != null && !player.isSpectator() && season.livesManager.getPlayerLives(player) != null
                && season.livesManager.isAlive(player);
    }

    private List<ServerPlayer> eligiblePlayers() {
        return PlayerUtils.getAllFunctioningPlayers().stream().filter(this::eligible).toList();
    }

    @Override public void onSessionTick() {
        long now = context.clock().elapsedTicks();
        if (type != VoteType.NONE && now >= closesAt) finish();
        if (now % NiceLife.naughtyListGlowTimeInterval.getTicks() == 0) {
            for (var player : eligiblePlayers()) {
                if (!naughty.contains(player.getUUID()) || player.hasEffect(MobEffects.GLOWING)) continue;
                var glow = new MobEffectInstance(MobEffects.GLOWING, NiceLife.naughtyListGlowTime.getTicks(), 0);
                if (player.addEffect(glow)) glows.put(player.getUUID(), glow);
            }
        }
    }

    private Map<UUID, Integer> tally() {
        var totals = new HashMap<UUID, Integer>();
        ballots.forEach((voter, target) -> {
            var votingPlayer = PlayerUtils.getPlayer(voter);
            var targetedPlayer = PlayerUtils.getPlayer(target);
            if (eligible(votingPlayer) && allowedTarget(votingPlayer, targetedPlayer)) totals.merge(target, 1, Integer::sum);
        });
        return totals;
    }

    private void finish() {
        var totals = tally();
        switch (type) {
            case NAUGHTY_LIST -> {
                PlayerUtils.getAllPlayers().forEach(this::releaseGlow);
                naughty.clear();
                naughty.addAll(NiceLifeVotingManager.getMostVotedForPlayers(totals, NiceLifeVotingManager.NAUGHTY_LIST_COUNT.get()));
                announce(naughty, "Naughty List");
            }
            case NICE_LIST -> {
                nice.clear();
                nice.addAll(NiceLifeVotingManager.getMostVotedForPlayers(totals, NiceLifeVotingManager.NICE_LIST_COUNT.get()));
                announce(nice, "Nice List");
                if (!nice.isEmpty()) {
                    begin(VoteType.NICE_LIST_LIFE);
                    season.reloadAllPlayerTeams();
                    return;
                }
            }
            case NICE_LIST_LIFE -> {
                long required = eligiblePlayers().stream().filter(player -> nice.contains(player.getUUID())).count();
                totals.entrySet().stream().filter(vote -> vote.getValue() > required / 2).findFirst().ifPresent(vote -> {
                    var winner = PlayerUtils.getPlayer(vote.getKey());
                    if (eligible(winner)) {
                        int reward = season.giftLifeAmount();
                        season.livesManager.setPlayerLives(winner, (int) Math.min(Integer.MAX_VALUE,
                                (long) season.livesManager.getPlayerLives(winner) + reward));
                        announce(Set.of(winner.getUUID()), "Nice List reward");
                    }
                });
                nice.clear();
            }
            default -> { }
        }
        type = VoteType.NONE;
        ballots.clear();
        NiceLifeVotingManager.sendVoteCounts(Map.of());
        season.reloadAllPlayerTeams();
    }

    private void announce(Set<UUID> players, String label) {
        var names = eligiblePlayers().stream().filter(player -> players.contains(player.getUUID()))
                .map(ServerPlayer::getScoreboardName).toList();
        if (!names.isEmpty()) PlayerUtils.broadcastMessage(Component.literal(label + ": " + String.join(", ", names)));
    }

    @Override public Collection<UUID> niceMembers() { return nice; }
    @Override public Collection<UUID> naughtyMembers() { return naughty; }
    @Override public boolean niceListOpen() { return running && type == VoteType.NICE_LIST_LIFE; }

    @Override public void addNice(ServerPlayer player) {
        nice.add(player.getUUID());
        season.reloadPlayerTeam(player);
    }

    @Override public void removeNice(ServerPlayer player) {
        nice.remove(player.getUUID());
        season.reloadPlayerTeam(player);
    }

    @Override public void addNaughty(ServerPlayer player) {
        naughty.add(player.getUUID());
        season.reloadPlayerTeam(player);
    }

    @Override public void removeNaughty(ServerPlayer player) {
        naughty.remove(player.getUUID());
        releaseGlow(player);
        season.reloadPlayerTeam(player);
    }

    @Override public void endNiceList() {
        if (niceListOpen()) finish();
    }

    @Override public void endNaughtyList() {
        PlayerUtils.getAllPlayers().forEach(this::releaseGlow);
        naughty.clear();
        season.reloadAllPlayerTeams();
    }

    String team(ServerPlayer player) {
        if (!running || !eligible(player)) return null;
        if (naughty.contains(player.getUUID())) return NAUGHTY_TEAM;
        return nice.contains(player.getUUID()) ? NICE_TEAM : null;
    }

    Boolean attackRule(ServerPlayer victim) {
        if (!running) return null;
        if (nice.contains(victim.getUUID())) return false;
        if (naughty.contains(victim.getUUID())) return true;
        return null;
    }

    void death(ServerPlayer player) {
        naughty.remove(player.getUUID());
        if (!season.livesManager.isAlive(player)) nice.remove(player.getUUID());
        releaseGlow(player);
        season.reloadPlayerTeam(player);
    }

    void releaseGlow(ServerPlayer player) {
        var glow = glows.remove(player.getUUID());
        if (glow != null && glow == player.getEffect(MobEffects.GLOWING)
                && glow.getAmplifier() == 0 && glow.getDuration() <= NiceLife.naughtyListGlowTime.getTicks()) {
            player.removeEffect(MobEffects.GLOWING);
        }
    }

    @Override public String saveState() {
        return GSON.toJson(new State(type, closesAt, Map.copyOf(ballots), Set.copyOf(nice), Set.copyOf(naughty)));
    }

    @Override public void restoreState(String data) {
        var state = GSON.fromJson(data, State.class);
        type = state.type();
        closesAt = state.closesAt();
        ballots.clear();
        ballots.putAll(state.ballots());
        nice.clear();
        nice.addAll(state.nice());
        naughty.clear();
        naughty.addAll(state.naughty());
    }

    private record State(VoteType type, long closesAt, Map<UUID, UUID> ballots, Set<UUID> nice, Set<UUID> naughty) {}
}
