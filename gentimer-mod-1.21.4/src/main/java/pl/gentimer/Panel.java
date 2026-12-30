package pl.gentimer;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import java.util.*;

/** Mały panel na ekranie. */
public final class Panel {
    static final int W = 130;

    static String time(Store.Gen g) {
        if (g.end == 0) return g.duration == 0 ? "?" : "GOTOWY";
        long s = Math.max(0, (g.end - System.currentTimeMillis() + 999) / 1000);
        return s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
                         : String.format("%02d:%02d", s / 60, s % 60);
    }

    static String name(Store.Gen g) {
        return "CH" + g.channel + " " + g.block.substring(g.block.indexOf(':') + 1).replace('_', ' ');
    }

    static List<Store.Gen> list(MinecraftClient mc) {
        String server = GenTimer.server(mc);
        return GenTimer.store.gens.stream()
            .filter(g -> g.server.equals(server))
            .sorted(Comparator.comparingLong((Store.Gen g) -> g.end == 0 ? Long.MAX_VALUE : g.end))
            .toList();
    }

    static int height(MinecraftClient mc) {
        return 18 + Math.max(1, Math.min(8, list(mc).size())) * 11;
    }

    static void draw(DrawContext ctx, MinecraftClient mc) {
        List<Store.Gen> gens = list(mc);
        int x = Math.max(0, Math.min(GenTimer.store.hudX, ctx.getScaledWindowWidth() - W));
        int y = Math.max(0, Math.min(GenTimer.store.hudY, ctx.getScaledWindowHeight() - height(mc)));
        ctx.fill(x, y, x + W, y + height(mc), 0xA0101018);
        ctx.fill(x, y, x + W, y + 2, 0xFF3FD0A0);
        ctx.drawTextWithShadow(mc.textRenderer, "Generatory • CH " + GenTimer.channel(), x + 5, y + 6, 0xFF3FD0A0);
        if (gens.isEmpty())
            ctx.drawTextWithShadow(mc.textRenderer, "G = zaznacz", x + 5, y + 17, 0xFFAAAAAA);
        for (int i = 0; i < Math.min(8, gens.size()); i++) {
            Store.Gen g = gens.get(i);
            String t = time(g);
            int ty = y + 17 + i * 11;
            ctx.drawTextWithShadow(mc.textRenderer, mc.textRenderer.trimToWidth(name(g), W - 55), x + 5, ty, 0xFFFFFFFF);
            ctx.drawTextWithShadow(mc.textRenderer, t, x + W - 5 - mc.textRenderer.getWidth(t), ty,
                t.equals("GOTOWY") ? 0xFF55FF55 : 0xFFFFD060);
        }
    }
}
