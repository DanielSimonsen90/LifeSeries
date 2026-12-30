package net.mat0u5.lifeseries.client.gui.customlife;

import net.mat0u5.lifeseries.client.gui.ScrollRow;
import net.mat0u5.lifeseries.client.gui.ScrollRows;
import net.mat0u5.lifeseries.network.packets.simple.SimplePackets;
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
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The Custom Life executor GUI. It edits a draft of the profile, which the server previews and applies.
 * Nothing shown here is trusted: the server validates every request.
 */
public class CustomLifeScreen extends DefaultScreen {
    private static final int WIDTH = 340;
    private static final int HEIGHT = 232;
    private static final int ROW_HEIGHT = 20;
    private static final int HEADING_HEIGHT = 24;
    private static final int LINE_HEIGHT = 11;
    private static final int FIRST_ROW = 36;
    private static final int LIST_HEIGHT = 166;
    private static final int NAVIGATION_Y = 206;
    private static final int CONTROL_WIDTH = 110;
    private static final int SCROLL_GUTTER = 16;
    private static final int SETTING_INDENT = 20;
    private static final int SEPARATOR_COLOR = 0x60000000;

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
        list.layout(rows, startY + FIRST_ROW, LIST_HEIGHT);
        addNavigation();
    }

    private List<ScrollRow> twistRows() {
        List<ScrollRow> rows = new ArrayList<>(textRows(state.warnings()));
        for (EditorTwist twist : state.twists()) {
            rows.add(new ScrollRow(HEADING_HEIGHT, y -> addHeading(twist, y)));
            twist
                    .settings()
                    .forEach(setting -> rows.add(new ScrollRow(ROW_HEIGHT, y -> addSetting(twist.id(), setting, y))));
        }
        return rows;
    }

    private void addHeading(EditorTwist twist, int y) {
        TwistOwnership ownership = draft.ownership(twist.id());
        String name = OtherUtils.titleCase(twist.id());
        String running = twist.active() ? " (running)" : "";
        separators.add(y + 1);
        texts.add(new ScreenText(
                Component.literal(name + running).withStyle(ChatFormatting.BOLD).getVisualOrderText(),
                startX + 8,
                y + 9));

        Button mode = button(ownershipLabel(ownership), controlX(), y + 4, CONTROL_WIDTH, () -> {
            draft.setOwnership(twist.id(), next(twist.modes(), ownership));
            rebuildWidgets();
        });
        mode.active = twist.modes().size() > 1 || ownership != TwistOwnership.DISABLED;
        describe(mode, name);
    }

    private void addSetting(String twist, EditorSetting setting, int y) {
        String key = CustomLifeProfileCodec.settingKey(twist, setting.key());
        String name = OtherUtils.titleCase(setting.key());
        label(name, startX + SETTING_INDENT, y);
        switch (setting.kind()) {
            case FLAG -> describe(
                    addCycle(key, List.of(CustomLifeProfileCodec.flag(true), CustomLifeProfileCodec.flag(false)), y),
                    name);
            case CHOICE -> describe(addCycle(key, setting
                    .choices()
                    .stream()
                    .map(CustomLifeProfileCodec::text)
                    .toList(), y), name);
            case NUMBER -> addNumber(key, setting, y);
        }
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

    private void addNumber(String key, EditorSetting setting, int y) {
        Component narration = Component.literal(OtherUtils.titleCase(setting.key()) + ", " + setting.expected());
        EditBox box = new EditBox(font, controlX(), y, CONTROL_WIDTH, 18, narration);
        box.setValue(draft.plainValue(key));
        box.setHint(Component.literal("default"));
        box.setTooltip(Tooltip.create(Component.literal(setting.expected())));
        box.setResponder(value -> draft.set(key, value.isBlank() ? null : CustomLifeProfileCodec.whole(value.trim())));
        addRenderableWidget(box);
    }

    private List<ScrollRow> sessionRows() {
        List<ScrollRow> rows = new ArrayList<>();

        if (usesRotation()) {
            rows.add(new ScrollRow(ROW_HEIGHT, this::addRotationToggle));
            rows.add(new ScrollRow(ROW_HEIGHT, this::addRotationMaximum));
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
        describe(rotation, "Rotation");
    }

    private void addRotationMaximum(int y) {
        int maximum = Integer.parseInt(draft.value(CustomLifeProfileCodec.ROTATION_MAX));
        label("Rotating twists at once: " + maximum, startX + 8, y);
        Button fewer = button("-", controlX(), y, 52, () -> setMaximum(maximum - 1));
        fewer.active = maximum > 1;
        describe(fewer, "Fewer rotating twists");
        describe(button("+", controlX() + 58, y, 52, () -> setMaximum(maximum + 1)), "More rotating twists");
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
                .flatMap(line -> font.split(Component.literal(line), contentWidth()).stream())
                .map(line -> new ScrollRow(LINE_HEIGHT, y -> texts.add(new ScreenText(line, startX + 8, y))))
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

    /** Names what a control belongs to, for the narrator and on hover. */
    private static void describe(Button button, String name) {
        button.setTooltip(Tooltip.create(Component.literal(name)));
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
    public void render(GuiGraphicsExtractor context, int mouseX, int mouseY) {
        discard.active = draft.changed();
        String edited = draft.changed() ? " - unsaved changes" : "";
        String subtitle = state.season() + " - revision " + draft.revision() + edited;
        RenderUtils.text(heading(), centerX, startY + 8).anchorCenter().render(context, this.font);
        RenderUtils.text(subtitle, centerX, startY + 20).anchorCenter().render(context, this.font);
        separators.forEach(y -> context.fill(startX + 8, y, endX - SCROLL_GUTTER, y + 1, SEPARATOR_COLOR));
        texts.forEach(text -> RenderUtils.text(text.text(), text.x(), text.y()).render(context, this.font));
        list.renderBar(context, endX - 10);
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

    private static TwistOwnership next(List<TwistOwnership> modes, TwistOwnership current) {
        return modes.get((modes.indexOf(current) + 1) % modes.size());
    }

    private static String settingLabel(String encoded) {
        if (encoded == null) return "Default";
        return OtherUtils.titleCase(CustomLifeProfileCodec.plain(encoded).toLowerCase(Locale.ROOT));
    }
}
