package net.mat0u5.lifeseries.seasons.season.finallife.inbetween;

import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.InBetweenChoice;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.ability.abilities.SummonAbility;
import net.mat0u5.lifeseries.seasons.season.finallife.inbetween.trivia.InBetweenTriviaManager;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.trivia.TriviaQuestion;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;

/** A season that sends dead players to the In-Between. The defaults are Final Life's Summon pairs. */
public interface InBetweenSeason {
    /** Whether players can be in the In-Between at all. Open visits end when this turns false. */
    boolean usesInBetween();

    /** Whether a death right now starts a new visit. */
    boolean entersInBetween();

    /** Whether this player's death starts a visit, for seasons that do not give one on every death. */
    default boolean offersVisit(ServerPlayer player) {
        return true;
    }

    int getDeaths(ServerPlayer player);

    void setDeaths(ServerPlayer player, int deaths);

    /** The player whose instance the given player visits. */
    default UUID visitOwner(UUID player) {
        return SummonAbility.getUUIDOrSummonerUUID(player);
    }

    /** The other players who travel with the given player. */
    default List<ServerPlayer> companions(UUID player) {
        ServerPlayer soulmate = SummonAbility.getSoulmate(player);
        return soulmate == null ? List.of() : List.of(soulmate);
    }

    /** Whether the player is in a visit that only finishes when both soulmates agree. */
    default boolean sharesVisit(UUID player) {
        return false;
    }

    /** Whether the player is still expected in a visit they are not in. */
    default boolean awaitsVisit(UUID player) {
        return false;
    }

    /** Whether the player's visit is over and they only have to get out. */
    default boolean visitClosed(UUID player) {
        return false;
    }

    default boolean usesInBetweenTrivia() {
        return InBetweenManager.ENABLED.get() && InBetweenTriviaManager.TRIVIA_ENABLED.get();
    }

    /** Whether this visit offers a Trivia Bot, on any death number, in place of new abilities. */
    default boolean replacesChoicesWithTrivia(ServerPlayer player) {
        return false;
    }

    /** Whether the Trivia Bot asks Wild Life's Easy questions and rewards a right answer with Hard loot. */
    default boolean usesWildLifeTrivia() {
        return false;
    }

    /** The answer to mark, or empty while the soulmates of a shared visit have not agreed. */
    default OptionalInt agreeOnAnswer(UUID player, int answer) {
        return OptionalInt.of(answer);
    }

    /** Whether the soulmates of a shared visit still owe their question an answer. */
    default boolean sharedTriviaPending(UUID player) {
        return false;
    }

    default void resolveSharedTrivia(UUID player) {}

    /** The question already asked in a shared visit, or null if there is none. */
    default TriviaQuestion sharedQuestion(UUID player) {
        return null;
    }

    default void setSharedQuestion(UUID player, TriviaQuestion question) {}

    default void onVisitStarted(ServerPlayer player) {}

    /** Grants a shared visit's reward once. False leaves the visit open, so the pick can be made again. */
    default boolean onSharedCommit(List<ServerPlayer> soulmates, UUID driver, InBetweenChoice choice) {
        return false;
    }

    /** Finishes a shared reward that was interrupted before the player received it. */
    default void deliverPendingReward(ServerPlayer player) {}

    /** The players who have to agree on a shared visit, or null while one of them is missing. */
    default List<ServerPlayer> agreeingSoulmates(UUID player) {
        return null;
    }

    default void onVisitLeft(UUID player) {}
}
