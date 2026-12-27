package net.mat0u5.lifeseries.client.gui.other;

import net.mat0u5.lifeseries.network.packets.simple.SimplePackets;
import net.mat0u5.matlib.client.gui.DefaultScreen;
import net.mat0u5.matlib.client.render.RenderUtils;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.List;

public class DungeonMasterScreen extends DefaultScreen {
    private record Entry(String id, String label, String description, long seconds) {}
    private final List<Entry> entries = new ArrayList<>();
    private final long receivedAt = System.currentTimeMillis();

    public DungeonMasterScreen(List<String> rows) {
        super(Component.literal("Dungeon Master"), 310, 202);
        for (String row : rows) {
            String[] parts = row.split("\\|", -1);
            if (parts.length != 4) continue;
            try {
                entries.add(new Entry(parts[0], parts[1], parts[2], Long.parseLong(parts[3])));
            } catch (NumberFormatException ignored) {}
        }
    }

    @Override protected void init() {
        super.init();
        int i = 0;
        for (Entry entry : entries) {
            if (i >= 10) break;
            int x = startX + 8 + (i % 2) * 148;
            int y = startY + 36 + (i / 2) * 29;
            long seconds = entry.seconds() < 0 ? -1 : Math.max(0, entry.seconds() - (System.currentTimeMillis() - receivedAt)/1000);
            String suffix = seconds < 0 ? " [Locked]" : seconds > 0 ? " [" + seconds + "s]" : "";
            Button button = Button.builder(Component.literal(entry.label() + suffix), btn -> {
                SimplePackets.DUNGEON_SELECT.sendToServer(entry.id());
                this.onClose();
            }).pos(x, y).size(145, 18).build();
            button.active = seconds == 0;
            this.addRenderableWidget(button);
            i++;
        }
        this.addRenderableWidget(Button.builder(Component.literal("Close"), btn -> this.onClose())
                .pos(centerX-40, startY+181).size(80, 18).build());
    }

    @Override public void render(GuiGraphicsExtractor context, int mouseX, int mouseY) {
        RenderUtils.text("Defeat a mob yourself to unlock its companion.", centerX, startY+18).anchorCenter().render(context, this.font);
        for (int i = 0; i < Math.min(10, entries.size()); i++) {
            Entry entry = entries.get(i);
            int x = startX + 8 + (i % 2) * 148;
            int y = startY + 36 + (i / 2) * 29;
            RenderUtils.text(entry.description(), x+72, y+19).anchorCenter().scaled(0.7f,0.7f).render(context, this.font);
        }
    }
}
