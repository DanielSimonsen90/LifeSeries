package net.mat0u5.lifeseries.seasons.twist;

import java.util.List;

/** @param fallback the encoded value used when the setting is left at its default, empty when there is none */
public record EditorSetting(
        String key,
        EditorSettingKind kind,
        String expected,
        List<String> choices,
        String fallback) {}
