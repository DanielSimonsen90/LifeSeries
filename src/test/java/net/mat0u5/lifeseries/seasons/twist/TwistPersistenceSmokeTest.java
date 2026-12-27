package net.mat0u5.lifeseries.seasons.twist;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class TwistPersistenceSmokeTest {
    public static void main(String[] args) throws Exception {
        TwistCheckpoint checkpoint = new TwistCheckpoint(7, 123,
                Map.of("superpowers", TwistOwnership.PERSISTENT, "snails", TwistOwnership.ROTATING),
                Map.of("player.uuid", "trial:remaining=40", "escaped%key", "a.b"));
        Path directory = Files.createTempDirectory("twist-checkpoint-test");
        Path path = directory.resolve("state.properties");
        try {
            TwistCheckpointStore.save(path, checkpoint);
            check(checkpoint.equals(TwistCheckpointStore.load(path)), "checkpoint roundtrip");
            check(TwistCheckpoint.fromFields(checkpoint.fields()).equals(checkpoint), "field roundtrip");
            try {
                TwistCheckpoint.fromFields(Map.of("version", "99", "generation", "0", "ticks", "0"));
                throw new AssertionError("invalid version accepted");
            } catch (IllegalArgumentException expected) { /* expected */ }
        } finally {
            Files.deleteIfExists(path);
            Files.deleteIfExists(directory);
        }
        List<String> cleanup = new ArrayList<>();
        TwistResourceScope scope = new TwistResourceScope();
        scope.ownEntity(() -> cleanup.add("entity"));
        scope.ownEffect(() -> cleanup.add("effect"));
        scope.ownTask(() -> cleanup.add("task"));
        scope.close();
        scope.close();
        check(cleanup.equals(List.of("task", "effect", "entity")), "scoped LIFO cleanup");
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
