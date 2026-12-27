package net.mat0u5.lifeseries.client.render;

import net.mat0u5.lifeseries.client.LifeSeriesClient;
import net.mat0u5.matlib.client.render.RenderUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

public final class EvacuationHud {
    private EvacuationHud() {}

    public static void render(Minecraft client, GuiGraphicsExtractor context) {
        if(client.player==null || client.level==null || client.player.isSpectator()
            || client.level.dimension()==Level.OVERWORLD) return;
        String state=LifeSeriesClient.EVACUATION_HUD_STATE;
        if(state.isEmpty() || System.currentTimeMillis()-LifeSeriesClient.EVACUATION_HUD_UPDATED_AT>3000) return;
        int x=client.getWindow().getGuiScaledWidth()/2;
        int y=client.getWindow().getGuiScaledHeight()/2-32;
        String[] parts=state.split("\\|",-1);
        if(parts.length!=3) return;
        String label=parts[0], detail=parts[1];
        // Recompute the heading from the live client yaw, so turning is smooth
        // even between the server's half-second navigation updates.
        if(!parts[2].isEmpty()) {
            try {
                double relative=Double.parseDouble(parts[2])-client.player.getYRot();
                String[] arrows={"↑","↖","←","↙","↓","↘","→","↗"};
                label=arrows[Math.floorMod((int)Math.round(relative/45),8)]+" "+label;
            } catch(NumberFormatException ignored) {}
        }
        Component heading=Component.literal(label);
        Component status=Component.literal(detail);
        RenderUtils.text(heading,x-client.font.width(heading)/2,y).colored(0xFFFFAA00).withShadow().render(context,client.font);
        RenderUtils.text(status,x-client.font.width(status)/2,y+client.font.lineHeight+2).colored(0xFFFFFFFF).withShadow().render(context,client.font);
    }
}
