package net.mat0u5.lifeseries.client.gui.customlife;

import net.mat0u5.lifeseries.client.gui.ScrollRow;
import net.mat0u5.lifeseries.client.gui.ScrollRows;
import net.mat0u5.lifeseries.network.packets.simple.SimplePackets;
import net.mat0u5.lifeseries.seasons.season.customlife.CustomLife;
import net.mat0u5.lifeseries.seasons.season.customlife.CustomLifeFinalProgression;
import net.mat0u5.lifeseries.seasons.twist.CallbackRotation;
import net.mat0u5.lifeseries.seasons.twist.CustomLifeProfileCodec;
import net.mat0u5.lifeseries.seasons.twist.EditorAction;
import net.mat0u5.lifeseries.seasons.twist.EditorRequestType;
import net.mat0u5.lifeseries.seasons.twist.EditorReview;
import net.mat0u5.lifeseries.seasons.twist.EditorSetting;
import net.mat0u5.lifeseries.seasons.twist.EditorState;
import net.mat0u5.lifeseries.seasons.twist.EditorTwist;
import net.mat0u5.lifeseries.seasons.twist.TwistOwnership;
import net.mat0u5.lifeseries.utils.other.OtherUtils;
import net.mat0u5.matlib.client.gui.DefaultScreen;
import net.mat0u5.matlib.client.render.RenderUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
//? if > 1.21.6 {
import net.minecraft.client.input.MouseButtonEvent;
//?}
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * The Custom Life executor GUI. It edits a draft of the profile, which the server previews and applies.
 * Nothing shown here is trusted: the server validates every request.
 */
public class CustomLifeScreen extends DefaultScreen {
    private static final int WIDTH = 340;
    private static final int HEIGHT = 232;
    private static final int ROW_HEIGHT = 20;
    private static final int HEADING_HEIGHT = 24;
    private static final int GROUP_HEIGHT = 20;
    private static final int TITLE_INDENT = 8;
    private static final int TWIST_INDENT = 14;
    private static final int LINE_HEIGHT = 11;
    private static final int FIRST_ROW = 36;
    private static final int LIST_HEIGHT = 166;
    private static final int NAVIGATION_Y = 206;
    private static final int CONTROL_WIDTH = 110;
    private static final int SCROLL_GUTTER = 16;
    private static final int SETTING_INDENT = 28;
    private static final int SEPARATOR_COLOR = 0x60000000;
    private static final String FINAL_PROGRESSION = "final_life_progression";

    private final CustomLifeDraft draft = new CustomLifeDraft();
    private final ScrollRows list = new ScrollRows();
    private final List<ScreenText> texts = new ArrayList<>();
    private final List<Integer> separators = new ArrayList<>();
    private EditorState state;
    private EditorReview review;
    private EditorView view = EditorView.TWISTS;
    private Button discard;

    private CustomLifeScreen(EditorState state) {
        super(Component.literal("Custom Life"), WIDTH, HEIGHT);
        this.state = state;
        draft.load(state.revision(), state.profile());
    }

    public static void receiveState(List<String> lines) {
        EditorState state = EditorState.decode(lines);

        if (RenderUtils.getScreen() instanceof CustomLifeScreen screen) screen.update(state);
        else RenderUtils.setScreen(new CustomLifeScreen(state));
    }

    public static void receiveReview(List<String> lines) {
        if (RenderUtils.getScreen() instanceof CustomLifeScreen screen) screen.show(EditorReview.decode(lines));
    }

    /** Unsaved edits keep their base revision, so the server can tell that they have gone stale. */
    private void update(EditorState next) {
        state = next;
        if (!draft.changed()) draft.load(next.revision(), next.profile());
        rebuildWidgets();
    }

    private void show(EditorReview next) {
        review = next;
        if (next.applied()) draft.markSaved();
        switchTo(EditorView.REVIEW);
    }

    /** Entering the last step asks the server what the draft would change. */
    private void open(EditorView next) {
        if (next == EditorView.REVIEW) {
            review = null;
            SimplePackets.CUSTOM_LIFE_EDITOR_REQUEST.sendToServer(draft.request(EditorRequestType.PREVIEW.name()));
        }
        switchTo(next);
    }

    private void switchTo(EditorView next) {
        if (view != next) list.reset();
        view = next;
        rebuildWidgets();
    }

    @Override
    protected void init() {
        super.init();
        texts.clear();
        separators.clear();
        List<ScrollRow> rows = switch (view) {
            case TWISTS -> twistRows();
            case SESSION -> sessionRows();
            case REVIEW -> reviewRows();
        };
        list.layout(rows, endX - 10, startY + FIRST_ROW, LIST_HEIGHT);
        addNavigation();
    }

    private List<ScrollRow> twistRows() {
        List<ScrollRow> rows = new ArrayList<>(textRows(state.warnings()));
        rows.addAll(paragraphRows(
                "On means always active. Rotating means it takes turns with the other rotating options (set up in step 2).",
                TITLE_INDENT));
        for (TwistGroup group : TwistGroup.values()) addGroup(rows, group);
        return rows;
    }

    private void addGroup(List<ScrollRow> rows, TwistGroup group) {
        rows.add(new ScrollRow(GROUP_HEIGHT, y -> addGroupTitle(group, y)));
        rows.addAll(paragraphRows(group.description(), TITLE_INDENT));

        if (group == TwistGroup.LIVES) {
            addLives(rows);
            return;
        }
        for (TwistLabel label : group.twists()) {
            findTwist(label.id()).ifPresent(twist -> addTwist(rows, twist, label));
        }
    }

    private Optional<EditorTwist> findTwist(String id) {
        return state
                .twists()
                .stream()
                .filter(twist -> twist.id().equals(id))
                .findFirst();
    }

    /** Lives are a single choice between two systems, followed by what the chosen one offers. */
    private void addLives(List<ScrollRow> rows) {
        boolean timed = draft.ownership(CustomLife.TIME_LIVES) == TwistOwnership.PERSISTENT;
        String chosen = timed ? CustomLife.TIME_LIVES : CustomLife.COUNT_LIVES;
        boolean selected = draft.ownership(chosen) == TwistOwnership.PERSISTENT;
        rows.add(new ScrollRow(HEADING_HEIGHT, y -> addLifeSystem(chosen, selected, y)));
        if (!selected) return;

        TwistGroup.LIVES
                .find(chosen)
                .ifPresent(label -> rows.addAll(paragraphRows(label.description(), TWIST_INDENT)));
        findTwist(chosen).ifPresent(twist -> addSettings(rows, twist));
        if (timed) return;
        TwistGroup.LIVES
                .find(FINAL_PROGRESSION)
                .ifPresent(label -> {
                    rows.add(new ScrollRow(ROW_HEIGHT, this::addFinalProgression));
                    rows.addAll(paragraphRows(label.description(), SETTING_INDENT));
                });
    }

    private void addLifeSystem(String chosen, boolean selected, int y) {
        boolean running = findTwist(chosen)
                .map(EditorTwist::active)
                .orElse(false);
        separators.add(y + 1);
        label("Life System" + (running ? " (live)" : ""), startX + TWIST_INDENT, y + 4);

        boolean timed = chosen.equals(CustomLife.TIME_LIVES);
        String system = timed ? "Time-Based" : "Count-Based";
        Button choice = button(selected ? system : "Choose", controlX(), y + 4, CONTROL_WIDTH, () ->
                chooseLives(selected && !timed ? CustomLife.TIME_LIVES : CustomLife.COUNT_LIVES));
        describe(choice, "Life System", "Count-Based counts deaths, Time-Based is a countdown. Click to switch.");
    }

    private void chooseLives(String chosen) {
        boolean timed = chosen.equals(CustomLife.TIME_LIVES);
        draft.setOwnership(CustomLife.TIME_LIVES, timed ? TwistOwnership.PERSISTENT : TwistOwnership.DISABLED);
        draft.setOwnership(CustomLife.COUNT_LIVES, timed ? TwistOwnership.DISABLED : TwistOwnership.PERSISTENT);

        if (timed) draft.setOwnership(FINAL_PROGRESSION, TwistOwnership.DISABLED);
        rebuildWidgets();
    }

    private void addFinalProgression(int y) {
        boolean enabled = draft.ownership(FINAL_PROGRESSION) != TwistOwnership.DISABLED;
        label("Final Life Progression", startX + SETTING_INDENT, y);
        Button toggle = button(enabled ? "On" : "Off", controlX(), y, CONTROL_WIDTH, () -> {
            draft.setOwnership(FINAL_PROGRESSION, enabled ? TwistOwnership.DISABLED : TwistOwnership.PERSISTENT);
            rebuildWidgets();
        });
        describe(toggle, "Final Life Progression", "Default: Off");
    }

    private void addTwist(List<ScrollRow> rows, EditorTwist twist, TwistLabel label) {
        rows.add(new ScrollRow(HEADING_HEIGHT, y -> addHeading(twist, label, y)));
        rows.addAll(paragraphRows(label.description(), TWIST_INDENT));

        if (draft.ownership(twist.id()) != TwistOwnership.DISABLED) addSettings(rows, twist);
    }

    private void addSettings(List<ScrollRow> rows, EditorTwist twist) {
        for (EditorSetting setting : twist.settings()) {
            rows.add(new ScrollRow(ROW_HEIGHT, y -> addSetting(twist.id(), setting, y)));
            rows.addAll(paragraphRows(SettingDescriptions.of(twist.id(), setting.key()), SETTING_INDENT));
        }
    }

    private void addGroupTitle(TwistGroup group, int y) {
        texts.add(new ScreenText(
                Component.literal(group.title()).withStyle(ChatFormatting.BOLD, ChatFormatting.UNDERLINE).getVisualOrderText(),
                startX + TITLE_INDENT,
                y + 6));
    }

    private void addHeading(EditorTwist twist, TwistLabel label, int y) {
        TwistOwnership ownership = draft.ownership(twist.id());
        String running = twist.active() ? " (live)" : "";
        separators.add(y + 1);
        label(label.name() + running, startX + TWIST_INDENT, y + 4);

        Button mode = button(ownershipLabel(ownership), controlX(), y + 4, CONTROL_WIDTH, () -> {
            draft.setOwnership(twist.id(), next(twist.modes(), ownership));
            rebuildWidgets();
        });
        mode.active = twist.modes().size() > 1 || ownership != TwistOwnership.DISABLED;
        describe(mode, label.name(), mode.active ? ownershipHelp(ownership) : "Not available on this server");
    }

    private void addSetting(String twist, EditorSetting setting, int y) {
        String key = CustomLifeProfileCodec.settingKey(twist, setting.key());
        String name = OtherUtils.titleCase(setting.key());
        String fallback = "Default: " + defaultLabel(twist, setting);
        label(name, startX + SETTING_INDENT, y);
        switch (setting.kind()) {
            case FLAG -> describe(addCycle(key, Stream
                    .of(true, false)
                    .map(CustomLifeProfileCodec::flag)
                    .toList(), y), name, fallback);
            case CHOICE -> describe(addCycle(key, setting
                    .choices()
                    .stream()
                    .map(CustomLifeProfileCodec::text)
                    .toList(), y), name, fallback);
            case NUMBER -> addNumber(key, setting, fallback, y);
        }
    }

    /** Final Life Progression raises the starting lives, so that default depends on the draft. */
    private String defaultLabel(String twist, EditorSetting setting) {
        boolean progression = twist.equals(CustomLife.COUNT_LIVES)
                && setting.key().equals("default_lives")
                && draft.ownership(FINAL_PROGRESSION) != TwistOwnership.DISABLED;
        if (progression) return Integer.toString(CustomLifeFinalProgression.STARTING_LIVES);
        else if (setting.fallback().isEmpty()) return "none";
        return settingLabel(setting.fallback());
    }

    /** Cycles from the default through each value. */
    private Button addCycle(String key, List<String> values, int y) {
        String current = draft.value(key);
        int index = values.indexOf(current);
        String next = index + 1 < values.size() ? values.get(index + 1) : null;
        return button(settingLabel(current), controlX(), y, CONTROL_WIDTH, () -> {
            draft.set(key, next);
            rebuildWidgets();
        });
    }

    private void addNumber(String key, EditorSetting setting, String fallback, int y) {
        Component narration = Component.literal(OtherUtils.titleCase(setting.key()) + ", " + setting.expected());
        EditBox box = new EditBox(font, controlX(), y, CONTROL_WIDTH, 18, narration);
        box.setValue(draft.plainValue(key));
        box.setHint(Component.literal("default"));
        box.setTooltip(Tooltip.create(Component.literal(fallback + "\nAccepts an " + setting.expected())));
        box.setResponder(value -> draft.set(key, value.isBlank() ? null : CustomLifeProfileCodec.whole(value.trim())));
        addRenderableWidget(box);
    }

    private List<ScrollRow> sessionRows() {
        List<ScrollRow> rows = new ArrayList<>();

        if (usesRotation()) {
            rows.add(new ScrollRow(ROW_HEIGHT, this::addRotationToggle));
            rows.addAll(paragraphRows(
                    "Takes turns between the options set to Rotating, instead of running them all.",
                    TITLE_INDENT));
            rows.add(new ScrollRow(ROW_HEIGHT, this::addRotationMaximum));
            rows.addAll(paragraphRows("The most rotating options that can be active together.", TITLE_INDENT));
        }
        if (!state.actions().isEmpty()) {
            rows.addAll(paragraphRows("These happen as soon as you click them.", TITLE_INDENT));
        }
        for (EditorAction action : state.actions()) {
            rows.add(new ScrollRow(ROW_HEIGHT, y -> button(action.label(), startX + 8, y, contentWidth(), () -> send(
                    EditorRequestType.ACTION,
                    action.type().name(),
                    action.argument()))));
        }
        if (rows.isEmpty()) return textRows(List.of("The selected twists have nothing to set up for the session."));
        return rows;
    }

    /** An enabled rotation stays listed, so it can be turned off after the last rotating twist is removed. */
    private boolean usesRotation() {
        return Boolean.parseBoolean(draft.value(CustomLifeProfileCodec.ROTATION_ENABLED))
                || draft.ownership(CallbackRotation.ID) != TwistOwnership.DISABLED
                || state.twists().stream().anyMatch(twist -> draft.ownership(twist.id()) == TwistOwnership.ROTATING);
    }

    private void addRotationToggle(int y) {
        boolean rotating = Boolean.parseBoolean(draft.value(CustomLifeProfileCodec.ROTATION_ENABLED));
        label("Rotation", startX + 8, y);
        Button rotation = button(rotating ? "On" : "Off", controlX(), y, CONTROL_WIDTH, () -> {
            draft.set(CustomLifeProfileCodec.ROTATION_ENABLED, Boolean.toString(!rotating));
            rebuildWidgets();
        });
        describe(rotation, "Rotation", rotating ? "Rotating options take turns" : "All rotating options run together");
    }

    private void addRotationMaximum(int y) {
        int maximum = Integer.parseInt(draft.value(CustomLifeProfileCodec.ROTATION_MAX));
        label("Rotating twists at once: " + maximum, startX + 8, y);
        Button fewer = button("-", controlX(), y, 52, () -> setMaximum(maximum - 1));
        fewer.active = maximum > 1;
        describe(fewer, "Fewer rotating twists", "Allow one less at once");
        Button more = button("+", controlX() + 58, y, 52, () -> setMaximum(maximum + 1));
        describe(more, "More rotating twists", "Allow one more at once");
    }

    private void setMaximum(int maximum) {
        draft.set(CustomLifeProfileCodec.ROTATION_MAX, Integer.toString(maximum));
        rebuildWidgets();
    }

    private List<ScrollRow> reviewRows() {
        if (review == null) return textRows(List.of("Checking your changes..."));
        List<String> lines = new ArrayList<>();
        lines.add(reviewHeadline());
        lines.addAll(review.lines());
        return textRows(lines);
    }

    private String reviewHeadline() {
        if (review.applied()) return "Applied.";
        return review.valid() ? "Valid. Apply to make these changes:" : "Nothing was changed:";
    }

    private List<ScrollRow> textRows(List<String> lines) {
        return lines
                .stream()
                .flatMap(line -> wrappedRows(Component.literal(line), TITLE_INDENT).stream())
                .toList();
    }

    private List<ScrollRow> paragraphRows(String text, int indent) {
        if (text.isEmpty()) return List.of();
        return wrappedRows(Component.literal(text).withStyle(ChatFormatting.DARK_GRAY), indent);
    }

    private List<ScrollRow> wrappedRows(Component text, int indent) {
        return font
                .split(text, contentWidth() + TITLE_INDENT - indent)
                .stream()
                .map(line -> new ScrollRow(LINE_HEIGHT, y -> texts.add(new ScreenText(line, startX + indent, y))))
                .toList();
    }

    private void addNavigation() {
        int y = startY + NAVIGATION_Y;
        EditorView[] steps = EditorView.values();
        Button back = button("< Back", startX + 8, y, 70, () -> open(steps[view.ordinal() - 1]));
        back.active = view.ordinal() > 0;

        discard = button("Discard changes", centerX - 55, y, CONTROL_WIDTH, () -> {
            draft.markSaved();
            send(EditorRequestType.OPEN);
            open(EditorView.TWISTS);
        });
        discard.setTooltip(Tooltip.create(Component.literal("Go back to the saved profile")));

        if (view != EditorView.REVIEW) {
            button("Next >", endX - 78, y, 70, () -> open(steps[view.ordinal() + 1]));
            return;
        }
        Button apply = button("Apply", endX - 78, y, 70, () ->
                SimplePackets.CUSTOM_LIFE_EDITOR_REQUEST.sendToServer(draft.request(EditorRequestType.APPLY.name())));
        apply.active = review != null && review.valid() && !review.applied();
    }

    private void send(EditorRequestType type, String... arguments) {
        List<String> request = new ArrayList<>();
        request.add(type.name());
        request.addAll(List.of(arguments));
        SimplePackets.CUSTOM_LIFE_EDITOR_REQUEST.sendToServer(request);
    }

    private Button button(String text, int x, int y, int width, Runnable action) {
        Button button = Button
                .builder(Component.literal(text), pressed -> action.run())
                .pos(x, y)
                .size(width, 18)
                .build();
        return addRenderableWidget(button);
    }

    /** Shows the help on hover, and names the control it belongs to for the narrator. */
    private static void describe(Button button, String name, String help) {
        button.setTooltip(Tooltip.create(Component.literal(help), Component.literal(name + ". " + help)));
    }

    private void label(String text, int x, int rowY) {
        texts.add(new ScreenText(Component.literal(text).getVisualOrderText(), x, rowY + 5));
    }

    private int controlX() { return endX - CONTROL_WIDTH - SCROLL_GUTTER; }

    private int contentWidth() { return BG_WIDTH - SCROLL_GUTTER - 8; }

    @Override
    //? if >= 1.20.2 {
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
    //?} else {
    /*public boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {
    *///?}
        if (!list.scroll(scrollY)) return false;
        rebuildWidgets();
        return true;
    }

    @Override
    //? if <= 1.21.6 {
    /*public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || !list.grab(mouseX, mouseY)) return super.mouseClicked(mouseX, mouseY, button);
    *///?} else {
    public boolean mouseClicked(MouseButtonEvent click, boolean doubled) {
        if (click.button() != 0 || !list.grab(click.x(), click.y())) return super.mouseClicked(click, doubled);
    //?}
        rebuildWidgets();
        return true;
    }

    @Override
    //? if <= 1.21.6 {
    /*public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (!list.dragging()) return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        if (list.drag(mouseY)) rebuildWidgets();
    *///?} else {
    public boolean mouseDragged(MouseButtonEvent click, double dragX, double dragY) {
        if (!list.dragging()) return super.mouseDragged(click, dragX, dragY);
        if (list.drag(click.y())) rebuildWidgets();
    //?}
        return true;
    }

    @Override
    //? if <= 1.21.6 {
    /*public boolean mouseReleased(double mouseX, double mouseY, int button) {
        list.release();
        return super.mouseReleased(mouseX, mouseY, button);
    *///?} else {
    public boolean mouseReleased(MouseButtonEvent click) {
        list.release();
        return super.mouseReleased(click);
    //?}
    }

    @Override
    public void render(GuiGraphicsExtractor context, int mouseX, int mouseY) {
        discard.active = draft.changed();
        String edited = draft.changed() ? " - unsaved changes" : "";
        String subtitle = state.season() + " - revision " + draft.revision() + edited;
        RenderUtils.text(heading(), centerX, startY + 8).anchorCenter().render(context, this.font);
        RenderUtils.text(subtitle, centerX, startY + 20).anchorCenter().render(context, this.font);
        separators.forEach(y -> context.fill(startX + 8, y, endX - SCROLL_GUTTER, y + 1, SEPARATOR_COLOR));
        texts.forEach(text -> RenderUtils.text(text.text(), text.x(), text.y()).render(context, this.font));
        list.renderBar(context);
    }

    private String heading() {
        return switch (view) {
            case TWISTS -> "Step 1 of 3: twists";
            case SESSION -> "Step 2 of 3: session";
            case REVIEW -> "Step 3 of 3: preview and apply";
        };
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static String ownershipLabel(TwistOwnership ownership) {
        return switch (ownership) {
            case DISABLED -> "Off";
            case PERSISTENT -> "On";
            case ROTATING -> "Rotating";
        };
    }

    private static String ownershipHelp(TwistOwnership ownership) {
        return switch (ownership) {
            case DISABLED -> "Not part of the game";
            case PERSISTENT -> "Always active";
            case ROTATING -> "Takes turns with the other rotating options";
        };
    }

    private static TwistOwnership next(List<TwistOwnership> modes, TwistOwnership current) {
        return modes.get((modes.indexOf(current) + 1) % modes.size());
    }

    private static String settingLabel(String encoded) {
        if (encoded == null) return "Default";
        return OtherUtils.titleCase(CustomLifeProfileCodec.plain(encoded).toLowerCase(Locale.ROOT));
    }
}
