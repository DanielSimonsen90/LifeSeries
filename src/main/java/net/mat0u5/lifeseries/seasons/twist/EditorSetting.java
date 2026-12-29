package net.mat0u5.lifeseries.seasons.twist;

import java.util.List;

public record EditorSetting(
        String key,
        EditorSettingKind kind,
        String expected,
        List<String> choices) {}
