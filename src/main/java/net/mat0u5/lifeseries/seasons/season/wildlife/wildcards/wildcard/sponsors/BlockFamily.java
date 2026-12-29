package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.sponsors;

import java.util.List;

/** Blocks that make up a building style ({@code members}) and blocks that merely go well with it. */
record BlockFamily(
        List<String> members,
        List<String> complements
) {}
