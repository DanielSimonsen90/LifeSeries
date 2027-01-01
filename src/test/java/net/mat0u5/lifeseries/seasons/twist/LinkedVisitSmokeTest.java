package net.mat0u5.lifeseries.seasons.twist;

import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.Predicate;

public final class LinkedVisitSmokeTest {
    private static final UUID OWNER = new UUID(0, 1);
    private static final UUID PARTNER = new UUID(0, 2);
    private static final UUID OUTSIDER = new UUID(0, 3);
    private static final Predicate<UUID> EVERYONE = player -> true;

    public static void main(String[] args) {
        verifyMismatchedAnswersStayRevisable();
        verifyMatchingAnswersResolveOnce();
        verifyAbsentParticipantBlocksButKeepsAnswer();
        verifyClosedVisitResolvesNothing();
        verifyOutsiderIsIgnored();
        verifyDeparture();
        verifyVisitsAreToldApart();
        verifyMissingIdIsAssignedOnce();
        System.out.println("Linked visit smoke test passed");
    }

    private static void verifyMismatchedAnswersStayRevisable() {
        var visit = new LinkedVisit(OWNER, PARTNER);

        check(visit.answer(OWNER, 0, EVERYONE).isEmpty(), "one answer resolves nothing");
        check(visit.answer(PARTNER, 1, EVERYONE).isEmpty(), "mismatched answers resolve nothing");
        check(!visit.triviaResolved(), "question stays open");
        check(visit.answer(OWNER, 1, EVERYONE).equals(OptionalInt.of(1)), "a revised answer resolves");
    }

    private static void verifyMatchingAnswersResolveOnce() {
        var visit = new LinkedVisit(OWNER, PARTNER);
        visit.answer(OWNER, 2, EVERYONE);

        check(visit.answer(PARTNER, 2, EVERYONE).equals(OptionalInt.of(2)), "matching answers resolve");
        check(visit.answer(PARTNER, 2, EVERYONE).isEmpty(), "an answer is resolved once");
        check(visit.triviaResolved(), "question is resolved");
    }

    private static void verifyAbsentParticipantBlocksButKeepsAnswer() {
        var visit = new LinkedVisit(OWNER, PARTNER);
        visit.answer(PARTNER, 1, EVERYONE);

        check(visit.answer(OWNER, 1, OWNER::equals).isEmpty(), "nothing commits while a soulmate is away");
        check(visit.answer(OWNER, 1, EVERYONE).equals(OptionalInt.of(1)), "the away soulmate's answer was kept");
    }

    private static void verifyClosedVisitResolvesNothing() {
        var visit = new LinkedVisit(OWNER, PARTNER);
        visit.answer(OWNER, 0, EVERYONE);
        visit.close();

        check(visit.closed() && visit.answer(PARTNER, 0, EVERYONE).isEmpty(), "a closed visit resolves nothing");
    }

    private static void verifyOutsiderIsIgnored() {
        var visit = new LinkedVisit(OWNER, PARTNER);
        visit.answer(OWNER, 0, EVERYONE);

        check(!visit.includes(OUTSIDER), "an outsider is not part of the visit");
        check(visit.answer(OUTSIDER, 0, EVERYONE).isEmpty(), "an outsider cannot answer");
        check(!visit.triviaResolved(), "an outsider resolves nothing");
    }

    private static void verifyDeparture() {
        var visit = new LinkedVisit(OWNER, PARTNER);

        check(!visit.depart(OWNER), "the visit waits for the other soulmate");
        check(visit.departed(OWNER) && !visit.departed(PARTNER), "only the one who left has departed");
        check(visit.depart(PARTNER), "nobody is left");
    }

    private static void verifyVisitsAreToldApart() {
        var first = new LinkedVisit(OWNER, PARTNER);
        var later = new LinkedVisit(OWNER, PARTNER);

        check(!first.id().equals(later.id()), "a later visit of the same soulmates is another visit");
    }

    private static void verifyMissingIdIsAssignedOnce() {
        var visit = new LinkedVisit(OWNER, PARTNER);
        clearId(visit);

        check(visit.assignMissingId() && visit.id() != null, "a visit without an id gets one");
        var assigned = visit.id();
        check(!visit.assignMissingId() && visit.id().equals(assigned), "an id is kept once assigned");
    }

    /** Leaves the visit as Gson loads one that was saved without an id. */
    private static void clearId(LinkedVisit visit) {
        try {
            var field = LinkedVisit.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(visit, null);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        }
    }

    private static void check(boolean passed, String label) {
        if (!passed) throw new AssertionError(label);
    }
}
