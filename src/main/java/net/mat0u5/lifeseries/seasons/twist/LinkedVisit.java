package net.mat0u5.lifeseries.seasons.twist;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/** One In-Between visit that both soulmates have to finish together. */
public final class LinkedVisit {
    private UUID id = UUID.randomUUID();
    private final List<UUID> participants;
    private final Map<UUID, Integer> answers = new HashMap<>();
    private final Set<UUID> departed = new HashSet<>();
    private boolean triviaResolved;
    private boolean closed;

    public LinkedVisit(UUID owner, UUID partner) {
        participants = List.of(owner, partner);
    }

    /** Tells this visit apart from a later one between the same soulmates. */
    public UUID id() {
        return id;
    }

    /** Gives a visit that was saved without an id one of its own. Returns whether it was missing. */
    public boolean assignMissingId() {
        if (id != null) return false;
        id = UUID.randomUUID();
        return true;
    }

    public UUID owner() {
        return participants.get(0);
    }

    public List<UUID> participants() {
        return participants;
    }

    public boolean includes(UUID player) {
        return participants.contains(player);
    }

    /** Records a revisable answer. Returns it once, when every present participant has picked the same one. */
    public OptionalInt answer(UUID player, int answer, Predicate<UUID> present) {
        if (closed || triviaResolved || !includes(player)) return OptionalInt.empty();
        answers.put(player, answer);
        boolean agreed = participants
                .stream()
                .allMatch(participant -> present.test(participant)
                        && Integer.valueOf(answer).equals(answers.get(participant)));
        if (!agreed) return OptionalInt.empty();
        triviaResolved = true;
        return OptionalInt.of(answer);
    }

    public void resolveTrivia() {
        triviaResolved = true;
    }

    public boolean triviaResolved() {
        return triviaResolved;
    }

    /** A closed visit grants nothing more, and whoever is still inside only has to get out. */
    public void close() {
        closed = true;
    }

    public boolean closed() {
        return closed;
    }

    /** True once nobody is left to get out. */
    public boolean depart(UUID player) {
        departed.add(player);
        return departed.containsAll(participants);
    }

    public boolean departed(UUID player) {
        return departed.contains(player);
    }
}
