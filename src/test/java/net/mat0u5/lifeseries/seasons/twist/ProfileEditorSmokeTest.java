package net.mat0u5.lifeseries.seasons.twist;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Smoke test for the profile rules and wire forms behind the executor GUI. It does not cover the screen. */
public final class ProfileEditorSmokeTest {
    private static final Map<String, TwistDefinition> DEFINITIONS = Map.of(
            "count", new TwistDefinition("count", Set.of(), Set.of("time")),
            "time", new TwistDefinition("time", Set.of(), Set.of("count")),
            "visit", new TwistDefinition("visit", Set.of("count"), Set.of()));
    private static final Map<String, Map<String, CustomLifeProfile.SettingRule>> RULES = Map.of(
            "visit", Map.of("cap", new CustomLifeProfile.SettingRule(
                    CustomLifeProfile.WholeNumber.class,
                    value -> ((CustomLifeProfile.WholeNumber) value).value() >= 0,
                    "0 or more")));

    public static void main(String[] args) throws Exception {
        entriesKeepEveryValueType();
        profilesFollowTheSavedRevision();
        liveChangesCommitOnlyOnceSaved();
        changesAreDescribed();
        messagesSurviveTheWire();
        randomEventsStartAndEnd();
        randomEventsRunBesideTheProfile();
    }

    private static void randomEventsRunBesideTheProfile() {
        var rules = new RandomEventSchedule.Rules(100, 10, 20);
        var schedule = new RandomEventSchedule();
        var registry = new TwistRegistry();
        var runtime = new TwistRuntime(registry);
        runtime.register(new TwistDefinition(TwistIds.HUNGER, Set.of(), Set.of()), () -> () -> TwistIds.HUNGER);
        runtime.register(new TwistDefinition(TwistIds.RANDOM_EVENTS, Set.of(), Set.of()), () -> new Twist() {
            @Override public String id() { return TwistIds.RANDOM_EVENTS; }

            @Override public String saveState() { return schedule.save(); }

            @Override public void restoreState(String state) { schedule.restore(state); }
        });
        var controller = new CustomLifeRotationController(runtime, new java.util.Random(1), 100);
        var saved = profile(Map.of(TwistIds.RANDOM_EVENTS, TwistOwnership.PERSISTENT), Map.of());
        runtime.start();
        controller.apply(saved);

        schedule.tick(0, rules, java.util.List.of(TwistIds.HUNGER), new java.util.Random(1));
        schedule.tick(10, rules, java.util.List.of(TwistIds.HUNGER), new java.util.Random(1));
        controller.refresh();
        check(runtime.manager().isActive(TwistIds.HUNGER), "an event activates its wildcard");
        CustomLifeRotationController.requireCompatibleCheckpoint(saved, runtime.checkpoint());

        schedule.end(30, rules);
        controller.refresh();
        check(!runtime.manager().isActive(TwistIds.HUNGER), "the wildcard is off after the event");
    }

    private static void randomEventsStartAndEnd() {
        var rules = new RandomEventSchedule.Rules(100, 10, 20);
        var schedule = new RandomEventSchedule();
        var candidates = java.util.List.of("hunger");
        var random = new java.util.Random(1);

        check(!schedule.tick(0, rules, candidates, random), "no roll before the first interval");
        check(schedule.tick(10, rules, candidates, random), "a certain roll starts an event");
        check(schedule.event().equals("hunger"), "the event is a candidate");
        check(!schedule.tick(29, rules, candidates, random), "the event lasts its duration");
        check(RandomEventSchedule.eventOf(schedule.save()).equals("hunger"), "a saved event is restored");
        check(schedule.tick(30, rules, candidates, random), "the event ends");
        check(schedule.event().isEmpty(), "nothing runs after an event");
        check(!schedule.tick(39, rules, candidates, random), "the next roll waits an interval");

        schedule.tick(40, rules, candidates, random);
        check(schedule.tick(41, rules, java.util.List.of(), random), "a wildcard that is no longer free ends early");
    }

    private static void entriesKeepEveryValueType() {
        var profile = profile(
                Map.of("count", TwistOwnership.PERSISTENT, "visit", TwistOwnership.ROTATING),
                Map.of("visit", Map.of(
                        "flag", new CustomLifeProfile.Flag(true),
                        "whole", new CustomLifeProfile.WholeNumber(-4),
                        "decimal", new CustomLifeProfile.DecimalNumber(1.5),
                        "text", new CustomLifeProfile.Text("a:b=c"))));
        var entries = CustomLifeProfileCodec.toEntries(profile);
        check(CustomLifeProfileCodec.fromEntries(entries).equals(profile), "entry round trip");
        refuses(IllegalArgumentException.class, () -> CustomLifeProfileCodec.fromEntries(Map.of()), "missing fields");

        entries.put("setting.visit.flag", "flag:yes");
        refuses(IllegalArgumentException.class, () -> CustomLifeProfileCodec.fromEntries(entries), "malformed value");

        entries.put("setting.visit.flag", "flag:true");
        entries.put("setting.visit.whole", "whole:abc");
        try {
            CustomLifeProfileCodec.fromEntries(entries);
            throw new AssertionError("non-number");
        } catch (IllegalArgumentException invalid) {
            check(invalid.getMessage().equals("Invalid setting visit.whole: \"abc\" is not a valid value"), invalid.getMessage());
        }
    }

    private static void profilesFollowTheSavedRevision() throws Exception {
        Path directory = Files.createTempDirectory("profile-editor-test");
        Path path = directory.resolve("profile.properties");
        try {
            var profiles = profiles(path);
            var first = profile(Map.of("count", TwistOwnership.PERSISTENT), Map.of());
            var second = profile(
                    Map.of("count", TwistOwnership.PERSISTENT, "visit", TwistOwnership.PERSISTENT),
                    Map.of("visit", Map.of("cap", new CustomLifeProfile.WholeNumber(2))));
            int[] applied = {0};
            CustomLifeProfiles.LiveApply live = (previous, next) -> {
                applied[0]++;
                return () -> {};
            };

            refuses(SecurityException.class, () -> profiles.apply(() -> false, 0, first, live), "non executor");
            check(profiles.read().isEmpty(), "a refused executor saves nothing");
            check(profiles.apply(() -> true, 0, first, live).revision() == 1, "first apply creates revision 1");

            refuses(IllegalStateException.class, () -> profiles.apply(() -> true, 0, second, live), "stale revision");
            var conflict = profile(Map.of("count", TwistOwnership.PERSISTENT, "time", TwistOwnership.PERSISTENT), Map.of());
            var missing = profile(Map.of("visit", TwistOwnership.PERSISTENT), Map.of());
            var badValue = profile(
                    Map.of("count", TwistOwnership.PERSISTENT, "visit", TwistOwnership.PERSISTENT),
                    Map.of("visit", Map.of("cap", new CustomLifeProfile.WholeNumber(-1))));

            for (var invalid : List.of(conflict, missing, badValue)) {
                check(!profiles.validate(invalid).isEmpty(), "invalid draft reports errors");
                refuses(IllegalArgumentException.class, () -> profiles.apply(() -> true, 1, invalid, live), "invalid draft");
            }
            check(applied[0] == 1, "refused applies never reach the running game");
            check(profiles.read().orElseThrow().profile().equals(first), "refused applies keep the saved profile");

            check(profiles.saveDesired(() -> true, 1, second).revision() == 2, "save without applying");
            check(applied[0] == 1, "saving leaves the running game alone");
            check(profiles(path).read().orElseThrow().profile().equals(second), "the saved profile reopens unchanged");
        } finally {
            Files.deleteIfExists(path);
            Files.deleteIfExists(directory);
        }
    }

    private static void liveChangesCommitOnlyOnceSaved() throws Exception {
        Path directory = Files.createTempDirectory("profile-commit-test");
        Path path = directory.resolve("profile.properties");
        Path obstacle = path.resolve("obstacle");
        try {
            var profiles = profiles(path);
            var draft = profile(Map.of("count", TwistOwnership.PERSISTENT), Map.of());
            var steps = new ArrayList<String>();
            var transition = new CustomLifeProfiles.Transition() {
                @Override public void rollback() { steps.add("rollback"); }

                @Override public void commit() { steps.add("commit"); }
            };

            refuses(IOException.class, () -> profiles.apply(() -> true, 0, draft, (previous, next) -> {
                try {
                    Files.createDirectory(path);
                    Files.createFile(obstacle);
                } catch (IOException failure) {
                    throw new AssertionError(failure);
                }
                return transition;
            }), "unsaved profile");
            check(steps.equals(List.of("rollback")), "a failed save rolls back and commits nothing");

            Files.delete(obstacle);
            Files.delete(path);
            profiles.apply(() -> true, 0, draft, (previous, next) -> transition);
            check(steps.equals(List.of("rollback", "commit")), "a saved profile commits");
        } finally {
            if (Files.isDirectory(path)) Files.deleteIfExists(obstacle);
            Files.deleteIfExists(path);
            Files.deleteIfExists(directory);
        }
    }

    private static void changesAreDescribed() {
        var previous = Map.of(
                "ownership.count", "PERSISTENT",
                "setting.visit.cap", "whole:2");
        var next = Map.of("ownership.visit", "ROTATING");
        check(CustomLifeProfileChanges.describe(previous, next).equals(List.of(
                "count: persistent -> disabled",
                "visit: disabled -> rotating",
                "visit.cap: 2 -> default")), "changed entries");
        check(CustomLifeProfileChanges.describe(previous, previous).isEmpty(), "no changes");
    }

    private static void messagesSurviveTheWire() {
        var setting = new EditorSetting("cap", EditorSettingKind.NUMBER, "0 or more", List.of(), "");
        var choice = new EditorSetting("mode", EditorSettingKind.CHOICE, "a, b", List.of("a", "b"), "a");
        var state = new EditorState(
                3,
                "Custom Life",
                Map.of("ownership.count", "PERSISTENT"),
                List.of(new EditorTwist(
                        "visit",
                        true,
                        List.of(TwistOwnership.DISABLED, TwistOwnership.PERSISTENT),
                        List.of(setting, choice))),
                List.of("warning"),
                List.of(new EditorAction(EditorActionType.VOTE, "true", "Start Nice vote")));
        check(EditorState.decode(state.encode()).equals(state), "state round trip");

        var review = new EditorReview(true, false, List.of("No changes"));
        check(EditorReview.decode(review.encode()).equals(review), "review round trip");
    }

    private static CustomLifeProfiles profiles(Path path) throws IOException {
        return new CustomLifeProfiles(new CustomLifeProfileStore(path), DEFINITIONS, RULES);
    }

    private static CustomLifeProfile profile(
            Map<String, TwistOwnership> selection,
            Map<String, Map<String, CustomLifeProfile.SettingValue>> settings) {
        return new CustomLifeProfile(
                CustomLifeProfile.CURRENT_SCHEMA_VERSION,
                "test",
                new TwistSelection(selection),
                new CustomLifeProfile.Rotation(false, 1),
                settings);
    }

    private static void refuses(Class<? extends Exception> expected, Refused operation, String label) {
        try {
            operation.run();
        } catch (Exception failure) {
            if (expected.isInstance(failure)) return;
            throw new AssertionError(label, failure);
        }
        throw new AssertionError(label);
    }

    private static void check(boolean passed, String label) {
        if (!passed) throw new AssertionError(label);
    }

    private interface Refused {
        void run() throws Exception;
    }
}
