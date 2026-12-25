package neron;

import net.minecraft.client.gui.DrawContext;

final class Draw {
    /** Прямоугольник с закруглёнными углами. */
    static void round(DrawContext ctx, int x, int y, int w, int h, int r, int color) {
        r = Math.min(r, Math.min(w, h) / 2);
        ctx.fill(x, y + r, x + w, y + h - r, color);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int cut = r - (int) Math.round(Math.sqrt(r * r - dy * dy));
            ctx.fill(x + cut, y + i, x + w - cut, y + i + 1, color);
            ctx.fill(x + cut, y + h - i - 1, x + w - cut, y + h - i, color);
        }
    }
}
