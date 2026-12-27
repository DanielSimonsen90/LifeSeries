package net.mat0u5.lifeseries.seasons.twist;

/** Domain event envelope. The generation guards callbacks from an older activation. */
public record TwistEvent(String type, long sessionGeneration, Object payload) {
    public TwistEvent {
        if (type == null || type.isBlank()) throw new IllegalArgumentException("Event type is blank");
        if (sessionGeneration < 0) throw new IllegalArgumentException("Negative generation");
    }
}
