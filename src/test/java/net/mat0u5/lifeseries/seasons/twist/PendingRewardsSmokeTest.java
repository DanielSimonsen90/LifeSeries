package net.mat0u5.lifeseries.seasons.twist;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

public final class PendingRewardsSmokeTest {
    private static final UUID OWNER = new UUID(0, 1);
    private static final UUID PARTNER = new UUID(0, 2);
    private static final String REWARD = "DASH";

    public static void main(String[] args) throws IOException {
        Path directory = Files.createTempDirectory("pending-rewards-test");
        try {
            verifyRecoveryBeforeAndBetweenGrants(directory.resolve("rewards.properties"));
            verifyUnsavableRewardIsRefused(directory);
            verifyRewardKeepsItsVisit(directory.resolve("visit-rewards.properties"));
        } finally {
            try (var files = Files.walk(directory)) {
                files
                        .sorted(Comparator.reverseOrder())
                        .forEach(file -> file.toFile().delete());
            }
        }
        System.out.println("Pending rewards smoke test passed");
    }

    private static void verifyRecoveryBeforeAndBetweenGrants(Path path) throws IOException {
        check(load(path).add(List.of(OWNER, PARTNER), REWARD), "the reward is saved");

        var beforeGrants = load(path);
        check(beforeGrants.has(OWNER) && beforeGrants.has(PARTNER), "both survive a stop before the first grant");

        beforeGrants.deliver(OWNER, reward -> false);
        check(load(path).has(OWNER), "an unsaved grant is kept");

        beforeGrants.deliver(OWNER, reward -> true);
        var betweenGrants = load(path);
        check(!betweenGrants.has(OWNER) && betweenGrants.has(PARTNER), "only the missing grant survives");

        var granted = new ArrayList<String>();
        Predicate<String> grant = granted::add;
        betweenGrants.deliver(OWNER, grant);
        betweenGrants.deliver(PARTNER, grant);
        betweenGrants.deliver(PARTNER, grant);
        check(granted.equals(List.of(REWARD)), "each reward is granted once");
        check(!load(path).has(PARTNER), "nothing is left");
    }

    private static void verifyUnsavableRewardIsRefused(Path directory) throws IOException {
        Path blocked = directory.resolve("blocked");
        Files.writeString(blocked, "a file where a folder is needed");
        var rewards = load(blocked.resolve("rewards.properties"));

        check(!rewards.add(List.of(OWNER, PARTNER), REWARD), "an unsaved reward is refused");
        check(!rewards.has(OWNER) && !rewards.has(PARTNER), "a refused reward is forgotten");
    }

    private static void verifyRewardKeepsItsVisit(Path path) throws IOException {
        var reward = new VisitReward(new UUID(0, 3), REWARD);
        check(load(path).add(List.of(OWNER), reward.encode()), "the reward is saved");

        var restored = new ArrayList<VisitReward>();
        load(path).deliver(OWNER, encoded -> restored.add(VisitReward.decode(encoded)));
        check(restored.equals(List.of(reward)), "the reward keeps its visit over a restart");
        check(VisitReward.decode(REWARD).equals(new VisitReward(null, REWARD)), "a reward without a visit is readable");
    }

    private static PendingRewards load(Path path) throws IOException {
        var rewards = new PendingRewards();
        rewards.load(path);
        return rewards;
    }

    private static void check(boolean passed, String label) {
        if (!passed) throw new AssertionError(label);
    }
}
