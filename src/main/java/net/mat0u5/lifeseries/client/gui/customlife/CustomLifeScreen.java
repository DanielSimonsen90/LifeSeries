package net.mat0u5.lifeseries.client.gui.customlife;

import net.mat0u5.lifeseries.network.packets.simple.SimplePackets;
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
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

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
    private static final int ROWS_PER_PAGE = 7;
    private static final int LINES_PER_PAGE = 13;
    private static final int LINE_HEIGHT = 11;
    private static final int FIRST_ROW = 36;
    private static final int PAGER_Y = 182;
    private static final int NAVIGATION_Y = 206;
    private static final int CONTROL_WIDTH = 110;

    private final CustomLifeDraft draft = new CustomLifeDraft();
    private final List<Label> labels = new ArrayList<>();
    private final List<Line> textLines = new ArrayList<>();
    private EditorState state;
    private EditorReview review;
    private EditorView view = EditorView.TWISTS;
    private String settingsTwist;
    private int page;
    private int pages = 1;

    private record Label(String text, int x, int y) {}

    private record Line(FormattedCharSequence text, int y) {}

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
        open(EditorView.REVIEW);
    }

    private void open(EditorView next) {
        view = next;
        page = 0;
        rebuildWidgets();
    }

    @Override
    protected void init() {
        super.init();
        labels.clear();
        textLines.clear();
        switch (view) {
            case TWISTS -> addTwists();
            case SETTINGS -> addSettings();
            case SESSION -> addSession();
            case WARNINGS -> addText(state.warnings());
            case REVIEW -> addReview();
        }
        addPager();
        addNavigation();
    }

    private void addTwists() {
        List<EditorTwist> twists = state.twists();
        int first = paginate(twists.size(), ROWS_PER_PAGE);
        labels.add(new Label("* = running now", endX - 92, startY + PAGER_Y + 6));
        for (int row = 0; row < ROWS_PER_PAGE && first + row < twists.size(); row++) {
            EditorTwist twist = twists.get(first + row);
            int y = startY + FIRST_ROW + row * ROW_HEIGHT;
            TwistOwnership ownership = draft.ownership(twist.id());
            String name = OtherUtils.titleCase(twist.id());
            String running = twist.active() ? " *" : "";
            label(name + running, y);

            Button mode = button(ownershipLabel(ownership), endX - 178, y, CONTROL_WIDTH, () -> {
                draft.setOwnership(twist.id(), next(twist.modes(), ownership));
                rebuildWidgets();
            });
            mode.active = twist.modes().size() > 1 || ownership != TwistOwnership.DISABLED;
            describe(mode, name);

            if (twist.settings().isEmpty()) continue;
            Button settings = button("Settings", endX - 64, y, 56, () -> {
                settingsTwist = twist.id();
                open(EditorView.SETTINGS);
            });
            describe(settings, name);
        }
    }

    private void addSettings() {
        EditorTwist twist = state
                .twists()
                .stream()
                .filter(entry -> entry.id().equals(settingsTwist))
                .findFirst()
                .orElse(null);
        if (twist == null) return;
        List<EditorSetting> settings = twist.settings();
        int first = paginate(settings.size(), ROWS_PER_PAGE);
        for (int row = 0; row < ROWS_PER_PAGE && first + row < settings.size(); row++) {
            addSetting(twist.id(), settings.get(first + row), startY + FIRST_ROW + row * ROW_HEIGHT);
        }
    }

    private void addSetting(String twist, EditorSetting setting, int y) {
        String key = CustomLifeProfileCodec.settingKey(twist, setting.key());
        int x = endX - CONTROL_WIDTH - 8;
        String name = OtherUtils.titleCase(setting.key());
        label(name, y);
        switch (setting.kind()) {
            case FLAG -> describe(
                    addCycle(key, List.of(CustomLifeProfileCodec.flag(true), CustomLifeProfileCodec.flag(false)), x, y),
                    name);
            case CHOICE -> describe(addCycle(key, setting
                    .choices()
                    .stream()
                    .map(CustomLifeProfileCodec::text)
                    .toList(), x, y), name);
            case NUMBER -> addNumber(key, setting, x, y);
        }
    }

    /** Cycles from the default through each value. */
    private Button addCycle(String key, List<String> values, int x, int y) {
        String current = draft.value(key);
        int index = values.indexOf(current);
        String next = index + 1 < values.size() ? values.get(index + 1) : null;
        return button(settingLabel(current), x, y, CONTROL_WIDTH, () -> {
            draft.set(key, next);
            rebuildWidgets();
        });
    }

    private void addNumber(String key, EditorSetting setting, int x, int y) {
        Component narration = Component.literal(OtherUtils.titleCase(setting.key()) + ", " + setting.expected());
        EditBox box = new EditBox(font, x, y, CONTROL_WIDTH, 18, narration);
        box.setValue(draft.plainValue(key));
        box.setHint(Component.literal("default"));
        box.setTooltip(Tooltip.create(Component.literal(setting.expected())));
        box.setResponder(value -> draft.set(key, value.isBlank() ? null : CustomLifeProfileCodec.whole(value.trim())));
        addRenderableWidget(box);
    }

    private void addSession() {
        boolean rotating = Boolean.parseBoolean(draft.value(CustomLifeProfileCodec.ROTATION_ENABLED));
        int maximum = Integer.parseInt(draft.value(CustomLifeProfileCodec.ROTATION_MAX));
        int y = startY + FIRST_ROW;
        label("Rotation", y);
        Button rotation = button(rotating ? "On" : "Off", endX - CONTROL_WIDTH - 8, y, CONTROL_WIDTH, () -> {
            draft.set(CustomLifeProfileCodec.ROTATION_ENABLED, Boolean.toString(!rotating));
            rebuildWidgets();
        });
        describe(rotation, "Rotation");

        y += ROW_HEIGHT;
        label("Rotating twists at once: " + maximum, y);
        Button fewer = button("-", endX - CONTROL_WIDTH - 8, y, 52, () -> setMaximum(maximum - 1));
        fewer.active = maximum > 1;
        describe(fewer, "Fewer rotating twists");
        describe(button("+", endX - 60, y, 52, () -> setMaximum(maximum + 1)), "More rotating twists");

        List<EditorAction> actions = state.actions();
        int rows = ROWS_PER_PAGE - 2;
        int first = paginate(actions.size(), rows);
        for (int row = 0; row < rows && first + row < actions.size(); row++) {
            EditorAction action = actions.get(first + row);
            int actionY = startY + FIRST_ROW + (row + 2) * ROW_HEIGHT;
            button(action.label(), startX + 8, actionY, BG_WIDTH - 16, () -> send(
                    EditorRequestType.ACTION,
                    action.type().name(),
                    action.argument()));
        }
    }

    private void setMaximum(int maximum) {
        draft.set(CustomLifeProfileCodec.ROTATION_MAX, Integer.toString(maximum));
        rebuildWidgets();
    }

    private void addReview() {
        if (review == null) return;
        List<String> lines = new ArrayList<>();
        lines.add(reviewHeadline());
        lines.addAll(review.lines());
        addText(lines);

        if (!review.valid() || review.applied()) return;
        button("Apply", endX - 78, startY + PAGER_Y, 70, () ->
                SimplePackets.CUSTOM_LIFE_EDITOR_REQUEST.sendToServer(draft.request(EditorRequestType.APPLY.name())));
    }

    private String reviewHeadline() {
        if (review.applied()) return "Applied.";
        return review.valid() ? "Valid. Apply to make these changes:" : "Nothing was changed:";
    }

    private void addText(List<String> lines) {
        List<FormattedCharSequence> wrapped = lines
                .stream()
                .flatMap(line -> font.split(Component.literal(line), BG_WIDTH - 16).stream())
                .toList();
        int first = paginate(wrapped.size(), LINES_PER_PAGE);
        for (int row = 0; row < LINES_PER_PAGE && first + row < wrapped.size(); row++) {
            textLines.add(new Line(wrapped.get(first + row), startY + FIRST_ROW + row * LINE_HEIGHT));
        }
    }

    /** Sets the page count and returns the index of the current page's first entry. */
    private int paginate(int size, int perPage) {
        pages = Math.max(1, (size + perPage - 1) / perPage);
        page = Math.min(page, pages - 1);
        return page * perPage;
    }

    private void addPager() {
        if (pages > 1) {
            int y = startY + PAGER_Y;
            Button previous = button("<", startX + 8, y, 20, () -> turn(-1));
            previous.active = page > 0;
            describe(previous, "Previous page");
            Button following = button(">", startX + 72, y, 20, () -> turn(1));
            following.active = page < pages - 1;
            describe(following, "Next page");
            labels.add(new Label((page + 1) + " / " + pages, startX + 38, y + 6));
        }
        pages = 1;
    }

    private void turn(int by) {
        page += by;
        rebuildWidgets();
    }

    private void addNavigation() {
        int y = startY + NAVIGATION_Y;
        int x = startX + 8;
        button("Twists", x, y, 62, () -> open(EditorView.TWISTS));
        button("Session", x + 65, y, 62, () -> open(EditorView.SESSION));
        button("Warnings " + state.warnings().size(), x + 130, y, 76, () -> open(EditorView.WARNINGS));
        button("Reload", x + 209, y, 54, () -> {
            draft.markSaved();
            send(EditorRequestType.OPEN);
        });
        button("Preview", x + 266, y, 58, () ->
                SimplePackets.CUSTOM_LIFE_EDITOR_REQUEST.sendToServer(draft.request(EditorRequestType.PREVIEW.name())));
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

    private void label(String text, int rowY) {
        labels.add(new Label(text, startX + 8, rowY + 5));
    }

    @Override
    public void render(GuiGraphicsExtractor context, int mouseX, int mouseY) {
        String edited = draft.changed() ? " - unsaved changes" : "";
        String subtitle = state.season() + " - revision " + draft.revision() + edited;
        RenderUtils.text(heading(), centerX, startY + 8).anchorCenter().render(context, this.font);
        RenderUtils.text(subtitle, centerX, startY + 20).anchorCenter().render(context, this.font);
        labels.forEach(label -> RenderUtils.text(label.text(), label.x(), label.y()).render(context, this.font));
        textLines.forEach(line -> RenderUtils.text(line.text(), startX + 8, line.y()).render(context, this.font));
    }

    private String heading() {
        return switch (view) {
            case TWISTS -> "Custom Life: twists";
            case SETTINGS -> "Settings: " + OtherUtils.titleCase(settingsTwist);
            case SESSION -> "Rotation and executor choices";
            case WARNINGS -> "Warnings";
            case REVIEW -> "Preview";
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
