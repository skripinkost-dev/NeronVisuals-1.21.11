package neron;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.Team;
import net.minecraft.text.Text;

import java.util.Comparator;
import java.util.List;

/** Свой хотбар и своя таблица справа; вызываются из миксина вместо обычных. */
public final class Screens {
    private static final Module HOTBAR = new Module("hotbar", "Свой хотбар", "HUD", Module.color());
    private static final Module BOARD = new Module("scoreboard", "Своя таблица", "HUD", Module.color(),
            Module.yes("Красные числа"), Module.yes("Показывать"));

    private static float shownSlot;

    static void register() { }

    public static boolean hotbar(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!HOTBAR.on || mc.player == null) return false;
        int accent = Module.rgb(HOTBAR.opts[0]);
        var inventory = mc.player.getInventory();
        int x = ctx.getScaledWindowWidth() / 2 - 91, y = ctx.getScaledWindowHeight() - 22;
        Draw.round(ctx, x - 1, y - 1, 184, 23, 8, accent & 0x70FFFFFF);
        Draw.round(ctx, x, y, 182, 21, 7, 0xE8101018);
        // рамка плавно переезжает на выбранный слот
        shownSlot += (inventory.getSelectedSlot() - shownSlot) * 0.3f;
        Draw.round(ctx, x + 1 + Math.round(shownSlot * 20), y + 1, 20, 19, 6, accent & 0x90FFFFFF);
        for (int i = 0; i < 9; i++) slot(ctx, mc, inventory.getStack(i), x + 3 + i * 20, y + 3);
        ItemStack off = mc.player.getOffHandStack();
        if (!off.isEmpty()) {
            Draw.round(ctx, x - 26, y, 22, 21, 7, 0xE8101018);
            slot(ctx, mc, off, x - 23, y + 3);
        }
        return true;
    }

    private static void slot(DrawContext ctx, MinecraftClient mc, ItemStack stack, int x, int y) {
        if (stack.isEmpty()) return;
        ctx.drawItem(stack, x, y);
        ctx.drawStackOverlay(mc.textRenderer, stack, x, y);
    }

    public static boolean scoreboard(DrawContext ctx, ScoreboardObjective objective) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!BOARD.on) return false;
        if (!BOARD.opts[2].yes()) return true;
        var board = objective.getScoreboard();
        List<ScoreboardEntry> entries = board.getScoreboardEntries(objective).stream()
                .filter(e -> !e.hidden())
                .sorted(Comparator.comparingInt((ScoreboardEntry e) -> e.value()).reversed())
                .limit(15)
                .toList();
        boolean numbers = BOARD.opts[1].yes();
        var font = mc.textRenderer;
        List<Text> names = entries.stream()
                .map(e -> (Text) Team.decorateName(board.getScoreHolderTeam(e.owner()), e.name()))
                .toList();
        int width = font.getWidth(objective.getDisplayName());
        for (int i = 0; i < names.size(); i++) {
            int extra = numbers ? font.getWidth(String.valueOf(entries.get(i).value())) + 8 : 0;
            width = Math.max(width, font.getWidth(names.get(i)) + extra);
        }
        int w = width + 14, h = names.size() * 10 + 20;
        int x = ctx.getScaledWindowWidth() - w - 4, y = (ctx.getScaledWindowHeight() - h) / 2;
        int accent = Module.rgb(BOARD.opts[0]);
        Draw.round(ctx, x - 1, y - 1, w + 2, h + 2, 8, accent & 0x70FFFFFF);
        Draw.round(ctx, x, y, w, h, 7, 0xD8101018);
        ctx.drawCenteredTextWithShadow(font, objective.getDisplayName(), x + w / 2, y + 5, 0xFFFFFFFF);
        ctx.fill(x + 8, y + 16, x + w - 8, y + 17, accent);
        for (int i = 0; i < names.size(); i++) {
            int row = y + 20 + i * 10;
            ctx.drawTextWithShadow(font, names.get(i), x + 7, row, 0xFFFFFFFF);
            if (numbers) {
                String value = String.valueOf(entries.get(i).value());
                ctx.drawTextWithShadow(font, value, x + w - 7 - font.getWidth(value), row, 0xFFFF5A5A);
            }
        }
        return true;
    }
}
