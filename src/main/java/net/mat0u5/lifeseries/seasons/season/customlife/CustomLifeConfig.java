package net.mat0u5.lifeseries.seasons.season.customlife;

import net.mat0u5.lifeseries.config.SeasonConfig;
import net.mat0u5.lifeseries.seasons.season.Seasons;
import net.mat0u5.lifeseries.seasons.season.finallife.FinalLifeConfig;
import net.mat0u5.lifeseries.seasons.season.limitedlife.LimitedLifeConfig;
import net.mat0u5.lifeseries.seasons.season.nicelife.NiceLifeConfig;
import net.mat0u5.lifeseries.seasons.season.secretlife.SecretLifeConfig;
import net.mat0u5.lifeseries.seasons.season.wildlife.WildLifeConfig;
import net.mat0u5.lifeseries.utils.enums.TriviaGuiType;
import net.mat0u5.matlib.config.entry.ConfigEntry;
import net.mat0u5.matlib.config.entry.ConfigGuiEntry;
import net.mat0u5.matlib.config.entry.ConfigHeader;
import net.mat0u5.matlib.config.entry.ConfigurableValue;
import net.mat0u5.matlib.config.type.ConfigTypes;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The Season Specific Settings of Custom Life: every setting of another season that a Custom Life twist reads.
 * The entries belong to their source seasons, so editing one here also changes it for that season.
 *
 * <p>Sources share some keys, such as {@code gui_type}. Those are mirrored under a Custom Life key instead.</p>
 */
public final class CustomLifeConfig extends SeasonConfig {
    public static final String NIGHTTIME_TRIVIA = "nighttime";
    public static final String IN_BETWEEN_TRIVIA = "inbetween";
    public static final String NIGHTTIME_QUESTIONS_GROUP = "season.trivia.nighttime_questions";

    private final ConfigurableValue<TriviaGuiType> nighttimeGuiType = ConfigurableValue
            .register(this, "nighttime_gui_type", TriviaGuiType.NICE_LIFE)
            .name("Nighttime Gui Type")
            .description("Controls the gui style of nighttime trivia.")
            .group("season.trivia");
    private final ConfigurableValue<Integer> nighttimeQuestionTime = ConfigurableValue
            .register(this, "nighttime_trivia_question_time", 68, ConfigTypes.SECONDS)
            .bounded(1, null)
            .name("Nighttime Question Time")
            .description("Controls how much time people have to answer nighttime trivia, in seconds.")
            .group("season.trivia");
    private final ConfigurableValue<Integer> inBetweenQuestionTime = ConfigurableValue
            .register(this, "in_between_trivia_question_time", 68, ConfigTypes.SECONDS)
            .name("In-Between Question Time")
            .description("Controls how much time people have to answer In-Between trivia, in seconds.")
            .group("season.inbetween.trivia");
    private final ConfigHeader nighttimeQuestions = ConfigHeader
            .register(this, "group_nighttime_trivia_questions", "Nighttime Questions")
            .group(NIGHTTIME_QUESTIONS_GROUP)
            .groupHeader(true);

    private final List<ConfigEntry> arranged = new ArrayList<>();

    public CustomLifeConfig() {
        super(Seasons.CUSTOM_LIFE);
        removeEntry(NO_SEASON_SPECIFIC);
        DEFAULT_LIVES.defaultValue(6);
        nighttimeGuiType.onChange((oldValue, newValue) -> NiceLifeConfig.get().TRIVIA_GUI_TYPE.set(newValue));
        nighttimeQuestionTime.onChange((oldValue, newValue) -> NiceLifeConfig.get().TRIVIA_QUESTION_TIME.set(newValue));
        inBetweenQuestionTime.onChange((oldValue, newValue) -> FinalLifeConfig.get().TRIVIA_QUESTION_TIME.set(newValue));
    }

    @Override
    public List<ConfigEntry> getEntries() {
        arrangeEntries();
        return super.getEntries();
    }

    @Override
    public ConfigurableValue<?> getValue(String key) {
        arrangeEntries();
        return super.getValue(key);
    }

    @Override
    public List<ConfigGuiEntry> buildGuiEntries() {
        arrangeEntries();
        return super.buildGuiEntries();
    }

    @Override
    public boolean borrows(ConfigurableValue<?> value) {
        return arranged.contains(value);
    }

    /**
     * Rebuilds the season entries from the sources' current instances.
     * This cannot happen on construction, which runs while the previous season's config is still active.
     */
    private void arrangeEntries() {
        arranged.forEach(this::removeEntry);
        arranged.clear();
        removeEntry(nighttimeGuiType);
        removeEntry(nighttimeQuestionTime);
        removeEntry(inBetweenQuestionTime);
        removeEntry(nighttimeQuestions);

        var wildLife = WildLifeConfig.get();
        var niceLife = NiceLifeConfig.get();
        var finalLife = FinalLifeConfig.get();
        var secretLife = SecretLifeConfig.get();
        var limitedLife = LimitedLifeConfig.get();

        mirror(nighttimeGuiType, niceLife.TRIVIA_GUI_TYPE);
        mirror(nighttimeQuestionTime, niceLife.TRIVIA_QUESTION_TIME);
        mirror(inBetweenQuestionTime, finalLife.TRIVIA_QUESTION_TIME);

        arrange(
                secretLife.ASSIGN_TASKS_MINUTE,
                secretLife.BROADCAST_SECRET_KEEPER,
                secretLife.BROADCAST_TASKS_WHEN_SUBMITTED,
                secretLife.CONSTANT_TASKS,
                secretLife.TASKS_NEED_CONFIRMATION,
                secretLife.UNBREAKABLE_BUTTONS,
                niceLife.SNOW_LAYER_INCREMENT_DELAY,
                niceLife.LIGHT_MELTS_SNOW,
                limitedLife.BROADCAST_COLOR_CHANGES);

        arrangeGroup(limitedLife, "season.time", Set.of());

        arrangeGroup(wildLife, "season.hunger", Set.of());
        arrangeGroup(wildLife, "season.snails", Set.of(wildLife.WILDCARD_SNAILS_PER_PLAYER));
        arrangeGroup(wildLife, "season.mobswap", Set.of());
        arrangeGroup(wildLife, "season.superpowers", Set.of());
        arrangeGroup(wildLife, "season.sponsors", Set.of());

        arrangeGroup(wildLife, "season.trivia", Set.of());
        arrange(
                niceLife.BOT_CAN_BREAK_BEDS,
                niceLife.BOT_BREAKING_BLOCKS_DROP_RESOURCES);
        addArranged(nighttimeGuiType);
        addArranged(nighttimeQuestionTime);
        addArranged(nighttimeQuestions);

        arrangeGroup(finalLife, "season.inbetween", Set.of(
                finalLife.TRIVIA_GUI_TYPE,
                finalLife.TRIVIA_QUESTION_TIME));
        addArranged(inBetweenQuestionTime);
        arrangeGroup(finalLife, "season.abilities", Set.of());

        arrangeGroup(secretLife, "season.tasks", Set.of());
        arrangeGroup(secretLife, "season.health", Set.of(secretLife.ONLY_LOSE_HEARTS_IN_SESSION));
        arrangeGroup(niceLife, "season.voting", Set.of(niceLife.NICE_LIST_CHANCE));
    }

    private <T> void mirror(ConfigurableValue<T> mirrored, ConfigurableValue<T> source) {
        mirrored.defaultValue(source.getDefaultValue());
        setSilently(mirrored, source.get());
    }

    private void arrangeGroup(SeasonConfig source, String group, Set<ConfigEntry> excluded) {
        source
                .getEntries()
                .stream()
                .filter(entry -> isWithin(entry, group) && !excluded.contains(entry))
                .forEach(this::addArranged);
    }

    private void arrange(ConfigEntry... entries) {
        for (ConfigEntry entry : entries) addArranged(entry);
    }

    private void addArranged(ConfigEntry entry) {
        addEntry(entry);
        arranged.add(entry);
    }

    private static boolean isWithin(ConfigEntry entry, String group) {
        String path = entry.getGroup();
        return path != null && (path.equals(group) || path.startsWith(group + "."));
    }
}
