package net.mat0u5.lifeseries.seasons.twist;

import java.util.List;

public record EditorTwist(
        String id,
        boolean active,
        List<TwistOwnership> modes,
        List<EditorSetting> settings) {}
