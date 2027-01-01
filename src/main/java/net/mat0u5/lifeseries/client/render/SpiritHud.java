package net.mat0u5.lifeseries.client.render;

import net.mat0u5.lifeseries.LifeSeries;
import net.mat0u5.lifeseries.client.LifeSeriesClient;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.SuperpowerEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

public final class SpiritHud {
    private SpiritHud() {}

    // Small native pixel-art silhouettes; no resource pack or font glyph dependency.
    private record Art(String[] rows, int primary, int accent) {}

    private static Art art(String name) {
        return switch (name) {
            case "Beegs" -> new Art(new String[]{
                ".p.....p.", "ppp...ppp", "papppppap", "ppppppppp", "ppkpppkpp",
                "pppaaa p.".replace(" ", "a"), ".ppaka pp".replace(" ", "p"), "..aaaaa..", "...aaa..."
            }, 0xFFD8D8D8, 0xFFF19BC2);
            case "Dragon" -> new Art(new String[]{
                "p.......p", "pp.....pp", "papp.ppap", ".papppap.", "..ppppp..",
                "..pkpkp..", "...ppp...", "..paaa...", "...pp...."
            }, 0xFFE6683A, 0xFFFFCF64);
            case "Cat" -> new Art(new String[]{
                "p.......p", "pp.....pp", "pap...pap", "ppppppppp", "ppkpppkpp",
                "ppppapppp", ".papp pap".replace(" ", "p"), "..ppppp..", "........."
            }, 0xFFECC4AC, 0xFFF19BC2);
            case "Phantom" -> new Art(new String[]{
                "p.......p", "pp.....pp", "pppp.pppp", ".ppppppp.", "..papap..",
                "...ppp...", "....p....", "...p.....", "........."
            }, 0xFF708DC4, 0xFFB8F28D);
            case "Axolotl" -> new Art(new String[]{
                "a.......a", ".a.....a.", "a.ppppp.a", ".ppppppp.", "appkpkppa",
                ".ppppppp.", "a.ppapp.a", "...ppp...", "........."
            }, 0xFFF4ADC9, 0xFFD65F91);
            case "Fox" -> new Art(new String[]{
                "p.......p", "pp.....pp", "pap...pap", "ppppppppp", "ppkpppkpp",
                ".ppapapp.", "..aakaa..", "...aaa...", "....a...."
            }, 0xFFEF9145, 0xFFFFE6C7);
            default -> null;
        };
    }

    public static int render(Minecraft client, GuiGraphicsExtractor context, int y) {
        if (client.player == null || !SuperpowerEvents.runsInCurrentSeason()) return 0;
        // The server explicitly clears this state when the power is removed; do not expire it while paused.
        String[] parts = LifeSeriesClient.SPIRIT_HUD_STATE.split("\\|", -1);
        if (parts.length != 3) return 0;
        Art art = art(parts[0]);
        if (art == null) return 0;
        String status = switch (parts[1]) {
            case "ready" -> "§aReady";
            case "active" -> "§d" + parts[2] + "s";
            case "cooldown" -> "§7Cooldown " + parts[2] + "s";
            default -> null;
        };
        if (status == null) return 0;
        Component text = Component.literal("§f" + parts[0] + " §8| " + status);
        double scale = LifeSeriesClient.TEXT_HUD_SCALE;
        int pixel = Math.max(1, (int) Math.round(scale));
        int size = 9 * pixel;
        int textHeight = (int) Math.ceil(client.font.lineHeight * scale);
        int right = client.getWindow().getGuiScaledWidth() - 5;
        int x = right - (int) Math.ceil(client.font.width(text) * scale) - size - 5;
        int iconY = y + (textHeight - size) / 2;
        boolean dimmed = parts[1].equals("cooldown");
        for (int row = 0; row < art.rows().length; row++) {
            String line = art.rows()[row];
            for (int col = 0; col < line.length(); col++) {
                int color = switch (line.charAt(col)) {
                    case 'p' -> art.primary();
                    case 'a' -> art.accent();
                    case 'k' -> 0xFF322D39;
                    default -> 0;
                };
                if (color == 0) continue;
                if (dimmed) color = 0xFF000000 | ((color & 0x00FEFEFE) >>> 1);
                int px = x + col * pixel;
                int py = iconY + row * pixel;
                context.fill(px, py, px + pixel, py + pixel, color);
            }
        }
        TextHud.drawHudText(client, context, text, right, y);
        return -Math.max(textHeight, size) - 5;
    }
}
