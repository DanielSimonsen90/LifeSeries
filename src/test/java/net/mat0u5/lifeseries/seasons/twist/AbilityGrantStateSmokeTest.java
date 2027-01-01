package net.mat0u5.lifeseries.seasons.twist;

import java.util.Set;

public final class AbilityGrantStateSmokeTest {
    public static void main(String[] args) {
        newGrantIsEquippedAndOwned();
        trialEndsWithItsSource();
        ownershipOutlivesTrials();
        sourcesEndIndependently();
        restoreReplacesEveryField();
        System.out.println("Ability grant state smoke test passed");
    }

    private static void newGrantIsEquippedAndOwned() {
        var grant = new AbilityGrantState();

        check(grant.owned(), "new grant is owned");
        check(grant.equipped(), "new grant is equipped");
        check(grant.held(), "new grant is held");
    }

    private static void trialEndsWithItsSource() {
        var grant = new AbilityGrantState();
        grant.trialOnly(TrialSource.TRIVIA_BOT);

        check(!grant.owned(), "trial is not owned");
        check(grant.held(), "trial is held");
        check(!grant.endTrial(TrialSource.SECRET_TASK), "another source ends nothing");
        check(grant.endTrial(TrialSource.TRIVIA_BOT), "own source ends the trial");
        check(!grant.held(), "ended trial is dropped");
    }

    private static void ownershipOutlivesTrials() {
        var lent = new AbilityGrantState();
        lent.addTrial(TrialSource.SECRET_TASK);
        lent.endTrial(TrialSource.SECRET_TASK);

        check(lent.held(), "trial of an owned ability leaves the ability");

        var earned = new AbilityGrantState();
        earned.trialOnly(TrialSource.SECRET_TASK);
        earned.own();
        earned.endTrial(TrialSource.SECRET_TASK);

        check(earned.owned() && earned.held(), "owning a trial makes it permanent");
    }

    private static void sourcesEndIndependently() {
        var grant = new AbilityGrantState();
        grant.trialOnly(TrialSource.TRIVIA_BOT);
        grant.addTrial(TrialSource.SECRET_TASK);
        grant.endTrial(TrialSource.TRIVIA_BOT);

        check(grant.held(), "the other source keeps the ability");
        check(grant.trials().equals(Set.of(TrialSource.SECRET_TASK)), "only the ended source is removed");
    }

    private static void restoreReplacesEveryField() {
        var grant = new AbilityGrantState();
        grant.addTrial(TrialSource.SECRET_TASK);
        grant.restore(false, false, Set.of(TrialSource.TRIVIA_BOT));

        check(!grant.owned(), "restored ownership");
        check(!grant.equipped(), "restored equipped flag");
        check(grant.trials().equals(Set.of(TrialSource.TRIVIA_BOT)), "restored trials replace the old ones");
    }

    private static void check(boolean passed, String label) {
        if (!passed) throw new AssertionError(label);
    }
}
