package net.mat0u5.lifeseries.seasons.twist;

/** A choice the executor can make right now. The server checks it again when it is sent back. */
public record EditorAction(
        EditorActionType type,
        String argument,
        String label) {}
