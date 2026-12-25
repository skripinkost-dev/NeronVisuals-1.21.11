package neron;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.List;

/** ЛКМ включает функцию, ПКМ открывает настройки поверх меню. */
final class Menu extends Screen {
    private static final String[] CATS = {"Visuals", "HUD", "Player"};
    private static final int W = 390, H = 230, PANEL = 200, ACCENT = 0xFF9B5CFF;
    private static String cat = "Visuals";

    private final long opened = System.currentTimeMillis();
    private Module settings;
    private Module.Opt sliding;

    Menu(Module settings) {
        super(Text.literal("NeronVisuals"));
        this.settings = settings;
        if (settings != null) cat = settings.cat;
    }

    private int left() { return (width - W) / 2; }
    private int top() { return (height - H) / 2; }
    private int panelX() { return left() + W - PANEL - 8; }
    private int panelY() { return top() + 34; }

    private List<Module> shown() {
        return Module.ALL.stream().filter(m -> m.cat.equals(cat)).toList();
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        float t = Math.min(1f, (System.currentTimeMillis() - opened) / 220f);
        float ease = 1 - (1 - t) * (1 - t) * (1 - t);
        var ms = ctx.getMatrices();
        ms.pushMatrix();
        ms.translate(0f, (1 - ease) * 30f);

        int x = left(), y = top();
        Draw.round(ctx, x, y, W, H, 12, 0xE80E0E16);
        ctx.drawTextWithShadow(textRenderer, "NeronVisuals", x + 12, y + 12, ACCENT);
        for (int i = 0; i < CATS.length; i++) {
            int cy = y + 34 + i * 26;
            Draw.round(ctx, x + 8, cy, 86, 22, 7, CATS[i].equals(cat) ? ACCENT : 0xFF1A1A26);
            ctx.drawTextWithShadow(textRenderer, CATS[i], x + 18, cy + 7, 0xFFFFFFFF);
        }
        List<Module> list = shown();
        for (int i = 0; i < list.size(); i++) {
            Module m = list.get(i);
            int cx = x + 104 + i % 2 * 140, cy = y + 34 + i / 2 * 30;
            Draw.round(ctx, cx, cy, 136, 26, 8, over(mx, my, cx, cy, 136, 26) ? 0xFF262636 : 0xFF1A1A26);
            ctx.drawTextWithShadow(textRenderer, m.title, cx + 10, cy + 9, 0xFFFFFFFF);
            int sx = cx + 136 - 30;
            Draw.round(ctx, sx, cy + 7, 24, 12, 6, m.on ? ACCENT : 0xFF444456);
            Draw.round(ctx, sx + (m.on ? 13 : 1), cy + 8, 10, 10, 5, 0xFFFFFFFF);
        }
        if (settings != null) panel(ctx);
        ms.popMatrix();
    }

    private void panel(DrawContext ctx) {
        int x = panelX(), y = panelY();
        int h = 30 + Math.max(1, settings.opts.length) * 20;
        // настроек Watermark много, поэтому панель растёт вверх от нижнего края
        y = Math.min(y, top() + H - h - 4);
        Draw.round(ctx, x, y, PANEL, h, 10, 0xFF232334);
        ctx.drawTextWithShadow(textRenderer, settings.title, x + 10, y + 9, ACCENT);
        ctx.drawTextWithShadow(textRenderer, "x", x + PANEL - 14, y + 9, 0xFFFFFFFF);
        if (settings.opts.length == 0) {
            ctx.drawTextWithShadow(textRenderer, "Настроек нет", x + 10, y + 32, 0xFFAAAAAA);
        }
        for (int i = 0; i < settings.opts.length; i++) {
            Module.Opt o = settings.opts[i];
            int oy = y + 26 + i * 20;
            ctx.drawTextWithShadow(textRenderer, o.name, x + 10, oy + 5, 0xFFCCCCDD);
            if (o.slider) {
                int sx = x + 90, sw = 56;
                Draw.round(ctx, sx, oy + 7, sw, 4, 2, 0xFF444456);
                int fill = sw * o.i / (o.values.length - 1);
                Draw.round(ctx, sx, oy + 7, Math.max(4, fill), 4, 2, ACCENT);
                Draw.round(ctx, sx + fill - 3, oy + 5, 7, 8, 3, 0xFFFFFFFF);
                ctx.drawTextWithShadow(textRenderer, o.get(), x + 152, oy + 5, 0xFFFFFFFF);
            } else {
                int color = o.name.equals("Цвет") ? Module.rgb(o) : 0xFFFFFFFF;
                ctx.drawTextWithShadow(textRenderer, o.get(), x + PANEL - 10 - textRenderer.getWidth(o.get()), oy + 5, color);
            }
        }
    }

    private static boolean over(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        int button = click.button();
        if (settings != null) {
            int h = 30 + Math.max(1, settings.opts.length) * 20;
            int x = panelX(), y = Math.min(panelY(), top() + H - h - 4);
            if (over(mx, my, x, y, PANEL, h)) {
                if (my < y + 24) {
                    if (mx > x + PANEL - 22) settings = null;
                    return true;
                }
                int i = (int) (my - y - 26) / 20;
                if (i >= 0 && i < settings.opts.length) {
                    Module.Opt o = settings.opts[i];
                    if (o.slider) {
                        sliding = o;
                        slide(mx);
                    } else {
                        o.cycle(button == 1 ? -1 : 1);
                        Config.save();
                    }
                }
                return true;
            }
        }
        for (int i = 0; i < CATS.length; i++) {
            if (over(mx, my, left() + 8, top() + 34 + i * 26, 86, 22)) {
                cat = CATS[i];
                settings = null;
                return true;
            }
        }
        List<Module> list = shown();
        for (int i = 0; i < list.size(); i++) {
            if (over(mx, my, left() + 104 + i % 2 * 140, top() + 34 + i / 2 * 30, 136, 26)) {
                if (button == 1) settings = list.get(i);
                else if (button == 0) NeronVisuals.toggle(list.get(i));
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    private void slide(double mx) {
        double part = Math.max(0, Math.min(1, (mx - panelX() - 90) / 56));
        sliding.i = (int) Math.round(part * (sliding.values.length - 1));
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (sliding == null) return super.mouseDragged(click, dx, dy);
        slide(click.x());
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (sliding != null) {
            sliding = null;
            Config.save();
        }
        return super.mouseReleased(click);
    }

    @Override
    public void close() {
        Config.save();
        super.close();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
