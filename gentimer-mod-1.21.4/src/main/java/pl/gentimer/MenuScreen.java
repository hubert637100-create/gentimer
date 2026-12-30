package pl.gentimer;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import java.util.List;

public class MenuScreen extends Screen {
    private boolean dragging;
    private double dx, dy;
    private int scroll;

    MenuScreen() { super(Text.literal("Generatory")); }

    @Override
    protected void init() {
        int y = height - 26, cx = width / 2;
        addDrawableChild(ButtonWidget.builder(loopText(), b -> {
            GenTimer.store.loop = !GenTimer.store.loop;
            b.setMessage(loopText());
            GenTimer.dirty = true;
        }).dimensions(cx - 155, y, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Kanał +1"), b -> {
            int n = 1;
            try { n = Integer.parseInt(GenTimer.channel()) + 1; } catch (NumberFormatException ignored) {}
            GenTimer.store.manualChannel = String.valueOf(n > 20 ? 1 : n);
            GenTimer.dirty = true;
        }).dimensions(cx - 50, y, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Kanał: auto"), b -> {
            GenTimer.store.manualChannel = "";
            GenTimer.dirty = true;
        }).dimensions(cx + 55, y, 100, 20).build());
    }

    private Text loopText() {
        return Text.literal("Pętla: " + (GenTimer.store.loop ? "TAK" : "NIE"));
    }

    private int left() { return width / 2 - 155; }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
        ctx.fill(0, 0, width, height, 0x90000000);
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, "Przeciągnij panel myszką. Lista: kółko przewija.", width / 2, 28, 0xFFAAAAAA);
        List<Store.Gen> gens = Panel.list(client);
        scroll = Math.max(0, Math.min(scroll, gens.size() - 1));
        for (int i = scroll, y = 45; i < gens.size() && y < height - 45; i++, y += 16) {
            Store.Gen g = gens.get(i);
            ctx.fill(left(), y - 3, left() + 310, y + 11, 0x80202028);
            ctx.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(Panel.name(g) + " (" + g.x + " " + g.y + " " + g.z + ")", 165), left() + 3, y, 0xFFFFFFFF);
            ctx.drawTextWithShadow(textRenderer, Panel.time(g), left() + 172, y, 0xFFFFD060);
            ctx.drawTextWithShadow(textRenderer, "[-5s] [+5s] [▶] [X]", left() + 215, y, 0xFF3FD0A0);
        }
        Panel.draw(ctx, client);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        var s = GenTimer.store;
        if (mx >= s.hudX && mx < s.hudX + Panel.W && my >= s.hudY && my < s.hudY + Panel.height(client)) {
            dragging = true;
            dx = mx - s.hudX;
            dy = my - s.hudY;
            return true;
        }
        List<Store.Gen> gens = Panel.list(client);
        int row = (int) Math.floor((my - 42) / 16);
        int i = scroll + row;
        int x = (int) mx - left() - 215;
        if (row >= 0 && 45 + row * 16 < height - 45 && i < gens.size() && x >= 0) {
            Store.Gen g = gens.get(i);
            int a = textRenderer.getWidth("[-5s] "), b = textRenderer.getWidth("[-5s] [+5s] "),
                c = textRenderer.getWidth("[-5s] [+5s] [▶] "), d = textRenderer.getWidth("[-5s] [+5s] [▶] [X]");
            long step = hasShiftDown() ? 60000 : 5000;
            if (x < a) g.duration = Math.max(0, g.duration - step);
            else if (x < b) g.duration += step;
            else if (x < c) { if (g.duration > 0) g.end = System.currentTimeMillis() + g.duration; }
            else if (x < d) s.gens.remove(g);
            GenTimer.dirty = true;
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double ox, double oy) {
        if (!dragging) return super.mouseDragged(mx, my, button, ox, oy);
        GenTimer.store.hudX = (int) Math.max(0, Math.min(mx - dx, width - Panel.W));
        GenTimer.store.hudY = (int) Math.max(0, Math.min(my - dy, height - Panel.height(client)));
        GenTimer.dirty = true;
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        scroll -= (int) Math.signum(v);
        return true;
    }

    @Override
    public void close() {
        GenTimer.store.save();
        super.close();
    }

    @Override
    public boolean shouldPause() { return false; }
}
