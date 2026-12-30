package net.mat0u5.lifeseries.seasons.twist;

import java.util.UUID;

/** A pending reward together with the visit that produced it, as kept in {@link PendingRewards}. */
public record VisitReward(UUID visit, String reward) {
    private static final String SEPARATOR = ":";

    public String encode() {
        return visit == null ? reward : visit + SEPARATOR + reward;
    }

    public static VisitReward decode(String encoded) {
        int split = encoded.indexOf(SEPARATOR);
        if (split < 0) return new VisitReward(null, encoded);
        return new VisitReward(UUID.fromString(encoded.substring(0, split)), encoded.substring(split + 1));
    }
}
