package neron;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Гладкий шрифт Inter вместо пиксельного в меню и HUD. */
final class Fonts {
    private static final Style STYLE =
            Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of("neronvisuals", "ui")));

    private static Text text(String s) {
        return Text.literal(s).setStyle(STYLE);
    }

    static int width(String s) {
        return MinecraftClient.getInstance().textRenderer.getWidth(text(s));
    }

    static void draw(DrawContext ctx, String s, int x, int y, int color) {
        ctx.drawTextWithShadow(MinecraftClient.getInstance().textRenderer, text(s), x, y, color);
    }

    static void center(DrawContext ctx, String s, int x, int y, int color) {
        draw(ctx, s, x - width(s) / 2, y, color);
    }
}
