package net.mat0u5.lifeseries.seasons.twist;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Everything the executor GUI shows, as tab separated lines.
 *
 * @param revision the saved profile's revision, zero when none is saved
 * @param season the name of the running season
 * @param profile the saved profile in its {@link CustomLifeProfileCodec} form, or a starting draft
 */
public record EditorState(
        long revision,
        String season,
        Map<String, String> profile,
        List<EditorTwist> twists,
        List<String> warnings,
        List<EditorAction> actions) {
    private static final String REVISION = "revision";
    private static final String SEASON = "season";
    private static final String ENTRY = "entry";
    private static final String TWIST = "twist";
    private static final String SETTING = "setting";
    private static final String WARNING = "warning";
    private static final String ACTION = "action";
    private static final String SEPARATOR = "\t";
    private static final String LIST_SEPARATOR = ",";

    public List<String> encode() {
        List<String> lines = new ArrayList<>();
        lines.add(line(REVISION, Long.toString(revision)));
        lines.add(line(SEASON, season));
        profile.forEach((key, value) -> lines.add(line(ENTRY, key, value)));
        for (EditorTwist twist : twists) {
            List<String> modes = twist
                    .modes()
                    .stream()
                    .map(Enum::name)
                    .toList();
            lines.add(line(TWIST, twist.id(), Boolean.toString(twist.active()), String.join(LIST_SEPARATOR, modes)));
            for (EditorSetting setting : twist.settings()) {
                lines.add(line(SETTING, setting.key(), setting.kind().name(), setting.expected(),
                        String.join(LIST_SEPARATOR, setting.choices()), setting.fallback()));
            }
        }
        warnings.forEach(warning -> lines.add(line(WARNING, warning)));
        actions.forEach(action -> lines.add(line(ACTION, action.type().name(), action.argument(), action.label())));
        return lines;
    }

    /** A setting line belongs to the twist line before it. */
    public static EditorState decode(List<String> lines) {
        long revision = 0;
        String season = "";
        Map<String, String> profile = new LinkedHashMap<>();
        List<EditorTwist> twists = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        List<EditorAction> actions = new ArrayList<>();
        for (String line : lines) {
            String[] fields = line.split(SEPARATOR, -1);
            switch (fields[0]) {
                case REVISION -> revision = Long.parseLong(fields[1]);
                case SEASON -> season = fields[1];
                case ENTRY -> profile.put(fields[1], fields[2]);
                case TWIST -> {
                    List<TwistOwnership> modes = list(fields[3])
                            .stream()
                            .map(TwistOwnership::valueOf)
                            .toList();
                    twists.add(new EditorTwist(fields[1], Boolean.parseBoolean(fields[2]), modes, new ArrayList<>()));
                }
                case SETTING -> twists
                        .get(twists.size() - 1)
                        .settings()
                        .add(new EditorSetting(
                                fields[1], EditorSettingKind.valueOf(fields[2]), fields[3], list(fields[4]), fields[5]));
                case WARNING -> warnings.add(fields[1]);
                case ACTION -> actions.add(new EditorAction(EditorActionType.valueOf(fields[1]), fields[2], fields[3]));
                default -> throw new IllegalArgumentException("Unknown editor line: " + fields[0]);
            }
        }
        return new EditorState(revision, season, profile, twists, warnings, actions);
    }

    private static String line(String... fields) {
        return String.join(SEPARATOR, fields);
    }

    private static List<String> list(String joined) {
        return joined.isEmpty() ? List.of() : List.of(joined.split(LIST_SEPARATOR));
    }
}
