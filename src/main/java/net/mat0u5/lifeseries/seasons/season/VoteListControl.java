package net.mat0u5.lifeseries.seasons.season;

import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.UUID;

/** Manual control over the Nice and Naughty Lists of whatever currently runs the voting. */
public interface VoteListControl {
    Collection<UUID> niceMembers();
    Collection<UUID> naughtyMembers();
    void addNice(ServerPlayer player);
    void removeNice(ServerPlayer player);
    void addNaughty(ServerPlayer player);
    void removeNaughty(ServerPlayer player);
    /** Whether the Nice List is currently voting on its reward. */
    boolean niceListOpen();
    void endNiceList();
    void endNaughtyList();
}
