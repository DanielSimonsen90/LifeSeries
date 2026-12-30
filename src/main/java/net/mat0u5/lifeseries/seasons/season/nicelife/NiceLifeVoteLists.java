package net.mat0u5.lifeseries.seasons.season.nicelife;

import net.mat0u5.lifeseries.seasons.season.VoteListControl;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.UUID;

/** The Nice Life preset's lists, held by {@link NiceLifeVotingManager}. */
final class NiceLifeVoteLists implements VoteListControl {
    @Override public Collection<UUID> niceMembers() { return NiceLifeVotingManager.niceListMembers; }
    @Override public Collection<UUID> naughtyMembers() { return NiceLifeVotingManager.naughtyListMembers; }
    @Override public void addNice(ServerPlayer player) { NiceLifeVotingManager.manuallyAddNiceListMember(player); }
    @Override public void removeNice(ServerPlayer player) { NiceLifeVotingManager.manuallyRemoveNiceListMember(player); }
    @Override public void addNaughty(ServerPlayer player) { NiceLifeVotingManager.manuallyAddNaughtyListMember(player); }
    @Override public void removeNaughty(ServerPlayer player) { NiceLifeVotingManager.manuallyRemoveNaughtyListMember(player); }
    @Override public void endNiceList() { NiceLifeVotingManager.endNiceList(); }
    @Override public void endNaughtyList() { NiceLifeVotingManager.endNaughtyList(); }

    @Override public boolean niceListOpen() {
        return NiceLifeVotingManager.voteType == NiceLifeVotingManager.VoteType.NICE_LIST_LIFE;
    }
}
