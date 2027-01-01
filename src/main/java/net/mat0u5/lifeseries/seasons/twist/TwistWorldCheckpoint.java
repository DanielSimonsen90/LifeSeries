package net.mat0u5.lifeseries.seasons.twist;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Optional;

/** Binds one session checkpoint to one world without taking ownership of unreadable files. */
public final class TwistWorldCheckpoint {
    private final Path path;
    private boolean owned;

    public TwistWorldCheckpoint(Path path) {
        this.path = path;
    }

    public Optional<TwistCheckpoint.SessionTime> restore(TwistRuntime runtime) throws IOException {
        return restore(runtime, ignored -> {});
    }

    public Optional<TwistCheckpoint.SessionTime> restore(
            TwistRuntime runtime, java.util.function.Consumer<TwistCheckpoint> validate) throws IOException {
        TwistCheckpoint checkpoint;
        try {
            checkpoint = TwistCheckpointStore.load(path);
        } catch (NoSuchFileException absent) {
            return Optional.empty();
        }
        TwistCheckpoint.SessionTime time = checkpoint.sessionTime();
        if (time == null) {
            long elapsedMicros = Math.multiplyExact(checkpoint.elapsedTicks(), 50_000L);
            time = new TwistCheckpoint.SessionTime(elapsedMicros, elapsedMicros);
        }
        validate.accept(checkpoint);
        runtime.restore(checkpoint);
        owned = true;
        return Optional.of(time);
    }

    public void save(TwistRuntime runtime, TwistCheckpoint.SessionTime time) throws IOException {
        TwistCheckpoint checkpoint = runtime.checkpoint();
        if (checkpoint == null) return;
        TwistCheckpointStore.save(path, new TwistCheckpoint(checkpoint.sessionGeneration(),
                checkpoint.elapsedTicks(), checkpoint.ownership(), checkpoint.state(), time));
        owned = true;
    }

    public void finish() throws IOException {
        if (owned) {
            Files.deleteIfExists(path);
            owned = false;
        }
    }

    public Path path() {
        return path;
    }
}
