package neron;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** ЛКМ включает функцию, ПКМ открывает настройки поверх меню. */
final class Menu extends Screen {
    private static final String[] CATS = {"Visuals", "HUD", "Player"};
    private static final int W = 440, H = 230, PANEL = 200, ACCENT = 0xFF5B7CFF;
    private static final int CARD = 128, COL = 132, ROW = 29, GRID = 40, TOP = 36;
    private static String cat = "Visuals";

    private final long opened = System.currentTimeMillis();
    private Module settings;
    private Module.Opt sliding;
    private Module binding;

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
        Draw.round(ctx, x, y, W, H, 10, 0xE6121218);
        // боковая полоса с разделами
        Draw.round(ctx, x + 4, y + 4, 30, H - 8, 8, 0xFF1A1A22);
        for (int i = 0; i < CATS.length; i++) {
            int cy = y + 10 + i * 30;
            boolean active = CATS[i].equals(cat);
            Draw.round(ctx, x + 8, cy, 22, 22, 7, active ? ACCENT : 0xFF262630);
            ctx.drawCenteredTextWithShadow(textRenderer, CATS[i].substring(0, 1), x + 19, cy + 7, 0xFFFFFFFF);
        }
        // заголовок раздела
        int title = textRenderer.getWidth(cat) + 16;
        Draw.round(ctx, x + GRID, y + 8, title, 20, 7, 0xFF1E1E28);
        ctx.drawTextWithShadow(textRenderer, cat, x + GRID + 8, y + 14, 0xFFFFFFFF);
        String about = switch (cat) {
            case "Visuals" -> "•••  Эффекты и красота";
            case "HUD" -> "•••  Всё, что на экране";
            default -> "•••  Помощь игроку";
        };
        Draw.round(ctx, x + GRID + title + 5, y + 8, textRenderer.getWidth(about) + 16, 20, 7, 0xFF1E1E28);
        ctx.drawTextWithShadow(textRenderer, about, x + GRID + title + 13, y + 14, 0xFFB8B8C8);

        List<Module> list = shown();
        for (int i = 0; i < list.size(); i++) {
            Module m = list.get(i);
            int cx = x + GRID + i % 3 * COL, cy = y + TOP + i / 3 * ROW;
            boolean hover = over(mx, my, cx, cy, CARD, 25);
            int back = m.on ? (hover ? 0xFF6F8CFF : ACCENT) : (hover ? 0xFF2A2A36 : 0xFF1C1C25);
            Draw.round(ctx, cx, cy, CARD, 25, 7, back);
            ctx.drawTextWithShadow(textRenderer, m.title, cx + 6, cy + 9, m.on ? 0xFFFFFFFF : 0xFF9A9AAA);
            // клавиша
            String key = m == binding ? "..." : keyName(m.key);
            int chip = textRenderer.getWidth(key) + 6, kx = cx + CARD - 25 - chip;
            Draw.round(ctx, kx, cy + 6, chip, 13, 4, 0x60000000);
            ctx.drawTextWithShadow(textRenderer, key, kx + 3, cy + 9, 0xFFDDDDEE);
            int sx = cx + CARD - 21;
            Draw.round(ctx, sx, cy + 8, 17, 9, 4, m.on ? 0xFFC8D4FF : 0xFF3A3A48);
            Draw.round(ctx, sx + (m.on ? 9 : 1), cy + 9, 7, 7, 3, m.on ? 0xFFFFFFFF : 0xFF80808E);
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
            if (over(mx, my, left() + 8, top() + 10 + i * 30, 22, 22)) {
                cat = CATS[i];
                settings = null;
                binding = null;
                return true;
            }
        }
        List<Module> list = shown();
        for (int i = 0; i < list.size(); i++) {
            Module m = list.get(i);
            int cx = left() + GRID + i % 3 * COL, cy = top() + TOP + i / 3 * ROW;
            if (over(mx, my, cx, cy, CARD, 25)) {
                int chip = textRenderer.getWidth(keyName(m.key)) + 6, kx = cx + CARD - 25 - chip;
                if (button == 1) settings = m;
                else if (button == 0 && over(mx, my, kx, cy + 6, chip, 13)) binding = m;
                else if (button == 0) NeronVisuals.toggle(m);
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    private static String keyName(int key) {
        if (key == 0) return "N/A";
        String name = GLFW.glfwGetKeyName(key, 0);
        return name == null ? "K" + key : name.toUpperCase();
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (binding != null) {
            // Escape и Delete убирают клавишу
            int key = input.key();
            binding.key = key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_DELETE ? 0 : key;
            binding.down = true;
            binding = null;
            Config.save();
            return true;
        }
        return super.keyPressed(input);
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
