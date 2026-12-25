package neron;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

final class Hud {
    static final Module MARK = new Module("mark", "Watermark", "HUD", true, 6, 6, Module.size(), Module.color(),
            Module.yes("Название"), Module.yes("Ник"), Module.yes("IP сервера"),
            Module.yes("Ping"), Module.yes("TPS"), Module.yes("FPS"));
    static final Module COORDS = new Module("coords", "Координаты", "HUD", true, 6, 30, Module.size(), Module.color());
    static final Module ARMOR = new Module("armor", "Броня", "HUD", true, 6, 54, Module.size(), Module.color(),
            Module.choice("Расположение", "В столбик", "В строку"));
    static final Module KEYS = new Module("keys", "Keystrokes", "HUD", true, 6, 140, Module.size(), Module.color());

    static final Module TARGET = new Module("targethud", "Target HUD", "HUD", true, 250, 150, Module.size(), Module.color());
    static final Module POTIONS = new Module("effects", "Зелья", "HUD", true, 6, 220, Module.size(), Module.color());

    private static float shownHealth;
    private static Module dragged;
    private static double grabX, grabY;
    private static long tpsStart, tpsWorldTime;
    private static Object tpsWorld;
    private static String tps = "...";

    /** Нужен, чтобы функции создались до загрузки настроек. */
    static void register() {
        TARGET.on = true;
    }

    static void tick(MinecraftClient mc) {
        long now = System.nanoTime(), time = mc.world.getTime();
        if (tpsWorld != mc.world) {
            tps = "...";
        } else if (now - tpsStart < 10_000_000_000L) {
            return;
        } else {
            tps = String.format("%.1f", Math.max(0, Math.min(20, (time - tpsWorldTime) / ((now - tpsStart) / 1e9))));
        }
        tpsWorld = mc.world;
        tpsStart = now;
        tpsWorldTime = time;
    }

    static void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;
        for (Module m : Module.ALL) {
            if (!m.hud || !m.on) continue;
            var ms = ctx.getMatrices();
            ms.pushMatrix();
            ms.translate((float) m.x, (float) m.y);
            ms.scale(m.scale(), m.scale());
            if (m == MARK) watermark(ctx, mc);
            else if (m == COORDS) line(ctx, mc, m, String.format("XYZ %.0f %.0f %.0f",
                    mc.player.getX(), mc.player.getY(), mc.player.getZ()));
            else if (m == ARMOR) armor(ctx, mc);
            else if (m == KEYS) keys(ctx, mc);
            else if (m == TARGET) target(ctx, mc);
            else if (m == POTIONS) potions(ctx, mc);
            ms.popMatrix();
        }
        Module cross = NeronVisuals.CROSS;
        if (cross.on && mc.currentScreen == null) {
            int cx = ctx.getScaledWindowWidth() / 2, cy = ctx.getScaledWindowHeight() / 2;
            int r = Integer.parseInt(cross.opts[1].get()), color = Module.rgb(cross.opts[0]);
            for (int a = 0; a < 360; a += 6) {
                int x = cx + (int) Math.round(Math.cos(Math.toRadians(a)) * r);
                int y = cy + (int) Math.round(Math.sin(Math.toRadians(a)) * r);
                ctx.fill(x, y, x + 1, y + 1, color);
            }
        }
    }

    /** тёмная панель с цветной рамкой */
    private static void panel(DrawContext ctx, int w, int h, int accent) {
        Draw.round(ctx, -1, -1, w + 2, h + 2, 8, accent & 0x70FFFFFF);
        Draw.round(ctx, 0, 0, w, h, 7, 0xE8101018);
    }

    private static void line(DrawContext ctx, MinecraftClient mc, Module m, String text) {
        int accent = Module.rgb(m.opts[1]);
        m.w = Fonts.width(text) + 20;
        m.h = 18;
        panel(ctx, m.w, m.h, accent);
        Draw.round(ctx, 5, 4, 3, 10, 1, accent);
        Fonts.draw(ctx, text, 13, 5, 0xFFFFFFFF);
    }

    private static void target(DrawContext ctx, MinecraftClient mc) {
        LivingEntity t = Effects.target();
        // без удара показываем того, на кого смотрим; в чате — себя, чтобы панель можно было перетащить
        if (t == null && mc.targetedEntity instanceof LivingEntity looked) t = looked;
        if (t == null && mc.currentScreen instanceof ChatScreen) t = mc.player;
        TARGET.w = 160;
        TARGET.h = 50;
        if (t == null) {
            shownHealth = 0;
            return;
        }
        int accent = Module.rgb(TARGET.opts[1]);
        float health = t.getHealth() + t.getAbsorptionAmount(), max = Math.max(1, t.getMaxHealth());
        shownHealth += (health - shownHealth) * 0.08f;
        panel(ctx, 160, 50, accent);
        var list = mc.getNetworkHandler();
        PlayerListEntry entry = list == null || !(t instanceof PlayerEntity) ? null : list.getPlayerListEntry(t.getUuid());
        if (entry != null) {
            PlayerSkinDrawer.draw(ctx, entry.getSkinTextures(), 7, 9, 32);
        } else {
            Draw.round(ctx, 7, 9, 32, 32, 8, mix(accent, 0xFF101018, 0.65));
            Fonts.center(ctx, "☠", 23, 21, 0xFFFFFFFF);
        }
        String name = t.getName().getString();
        while (name.length() > 1 && Fonts.width(name) > 110) name = name.substring(0, name.length() - 1);
        Fonts.draw(ctx, name, 45, 6, 0xFFFFFFFF);
        Fonts.draw(ctx, String.format("%.1f HP  •  %.1f м", health, mc.player.distanceTo(t)), 45, 17, 0xFFB8B8C8);
        ItemStack held = t.getMainHandStack();
        if (!held.isEmpty()) ctx.drawItem(held, 140, 14);
        // белая часть полоски догоняет после удара
        int bar = 108;
        Draw.round(ctx, 45, 33, bar, 9, 4, 0xFF272733);
        int ghost = (int) (bar * Math.max(0, Math.min(1, shownHealth / max)));
        int full = (int) (bar * Math.max(0, Math.min(1, health / max)));
        if (ghost > 0) Draw.round(ctx, 45, 33, ghost, 9, 4, 0x90FFFFFF);
        for (int i = 0; i < full; i++) {
            int cut = i == 0 || i == full - 1 ? 2 : 0;
            ctx.fill(45 + i, 33 + cut, 46 + i, 42 - cut, mix(accent, 0xFFFFFFFF, 0.45 * i / bar));
        }
    }

    private static void potions(DrawContext ctx, MinecraftClient mc) {
        List<String> rows = new ArrayList<>();
        for (var effect : mc.player.getStatusEffects()) {
            int seconds = effect.getDuration() / 20;
            String level = effect.getAmplifier() > 0 ? " " + (effect.getAmplifier() + 1) : "";
            String time = effect.getDuration() < 0 ? "∞" : String.format("%d:%02d", seconds / 60, seconds % 60);
            rows.add(effect.getEffectType().value().getName().getString() + level + "  " + time);
        }
        if (rows.isEmpty()) {
            if (!(mc.currentScreen instanceof ChatScreen)) return;
            rows.add("Зелья");
        }
        int width = 60;
        for (String row : rows) width = Math.max(width, Fonts.width(row) + 16);
        POTIONS.w = width;
        POTIONS.h = rows.size() * 12 + 8;
        panel(ctx, POTIONS.w, POTIONS.h, Module.rgb(POTIONS.opts[1]));
        for (int i = 0; i < rows.size(); i++) Fonts.draw(ctx, rows.get(i), 8, 5 + i * 12, 0xFFFFFFFF);
    }

    private static int mix(int a, int b, double k) {
        int r = (int) (((a >> 16) & 255) * (1 - k) + ((b >> 16) & 255) * k);
        int g = (int) (((a >> 8) & 255) * (1 - k) + ((b >> 8) & 255) * k);
        int c = (int) ((a & 255) * (1 - k) + (b & 255) * k);
        return 0xFF000000 | r << 16 | g << 8 | c;
    }

    /** значок N, переливающееся название и отдельные плашки с данными */
    private static void watermark(DrawContext ctx, MinecraftClient mc) {
        int accent = Module.rgb(MARK.opts[1]);
        double time = System.currentTimeMillis() / 500.0;
        var server = mc.getCurrentServerEntry();
        List<String> parts = new ArrayList<>();
        if (MARK.opts[3].yes()) parts.add(mc.getSession().getUsername());
        if (MARK.opts[4].yes()) parts.add(server == null ? "Одиночная игра" : server.address);
        if (MARK.opts[5].yes() && mc.getNetworkHandler() != null) {
            var entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
            if (entry != null) parts.add(entry.getLatency() + " ms");
        }
        if (MARK.opts[6].yes()) parts.add(tps + " TPS");
        if (MARK.opts[7].yes()) parts.add(mc.getCurrentFps() + " FPS");

        panel(ctx, 20, 20, accent);
        for (int i = 0; i < 16; i++) {
            ctx.fill(2 + i, 2, 3 + i, 18, mix(accent, 0xFFFFFFFF, 0.25 + 0.25 * Math.sin(time + i * 0.25)) & 0xA0FFFFFF);
        }
        Fonts.center(ctx, "N", 10, 6, 0xFFFFFFFF);
        int x = 24;
        if (MARK.opts[2].yes()) {
            String name = "NeronVisuals";
            int w = Fonts.width(name) + 14;
            chip(ctx, x, w, accent);
            int cx = x + 7;
            for (int i = 0; i < name.length(); i++) {
                String letter = name.substring(i, i + 1);
                Fonts.draw(ctx, letter, cx, 6, mix(accent, 0xFFFFFFFF, 0.5 + 0.5 * Math.sin(time - i * 0.5)));
                cx += Fonts.width(letter);
            }
            x += Math.max(w, cx - x + 7) + 4;
        }
        for (String part : parts) {
            int w = Fonts.width(part) + 14;
            chip(ctx, x, w, accent);
            Fonts.draw(ctx, part, x + 7, 6, 0xFFE8E8F0);
            x += w + 4;
        }
        MARK.w = x - 4;
        MARK.h = 20;
    }

    private static void chip(DrawContext ctx, int x, int w, int accent) {
        Draw.round(ctx, x, 0, w, 20, 7, 0xE8101018);
        ctx.fill(x + 7, 18, x + w - 7, 19, accent);
    }

    private static void armor(DrawContext ctx, MinecraftClient mc) {
        boolean row = ARMOR.opts[2].get().equals("В строку");
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        ARMOR.w = row ? 4 * 22 + 4 : 26;
        ARMOR.h = row ? 26 : 4 * 22 + 4;
        Draw.round(ctx, 0, 0, ARMOR.w, ARMOR.h, 7, 0xD0101018);
        for (int i = 0; i < 4; i++) {
            ItemStack stack = mc.player.getEquippedStack(slots[i]);
            if (stack.isEmpty()) continue;
            int x = row ? 5 + i * 22 : 5, y = row ? 5 : 5 + i * 22;
            ctx.drawItem(stack, x, y);
            ctx.drawStackOverlay(mc.textRenderer, stack, x, y);
        }
    }

    private static void keys(DrawContext ctx, MinecraftClient mc) {
        var o = mc.options;
        KEYS.w = 62;
        KEYS.h = 62;
        key(ctx, mc, "W", 21, 0, 20, o.forwardKey.isPressed());
        key(ctx, mc, "A", 0, 21, 20, o.leftKey.isPressed());
        key(ctx, mc, "S", 21, 21, 20, o.backKey.isPressed());
        key(ctx, mc, "D", 42, 21, 20, o.rightKey.isPressed());
        key(ctx, mc, "SPACE", 0, 42, 62, o.jumpKey.isPressed());
    }

    private static void key(DrawContext ctx, MinecraftClient mc, String name, int x, int y, int w, boolean down) {
        Draw.round(ctx, x, y, w, 20, 5, down ? Module.rgb(KEYS.opts[1]) : 0xD0101018);
        Fonts.center(ctx, name, x + w / 2, y + 6, 0xFFFFFFFF);
    }

    private static Module at(double mx, double my) {
        for (Module m : Module.ALL) {
            if (m.hud && m.on && mx >= m.x && my >= m.y && mx <= m.x + m.w * m.scale() && my <= m.y + m.h * m.scale()) return m;
        }
        return null;
    }

    static boolean press(double mx, double my, int button) {
        Module m = at(mx, my);
        if (m == null) return false;
        if (button == 1) {
            MinecraftClient mc = MinecraftClient.getInstance();
            mc.setScreen(new Menu(m));
        } else if (button == 0) {
            dragged = m;
            grabX = mx - m.x;
            grabY = my - m.y;
        }
        return true;
    }

    static boolean drag(double mx, double my) {
        if (dragged == null) return false;
        dragged.x = (int) Math.max(0, mx - grabX);
        dragged.y = (int) Math.max(0, my - grabY);
        return true;
    }

    static boolean release() {
        if (dragged == null) return false;
        dragged = null;
        Config.save();
        return true;
    }

    static boolean scroll(double mx, double my, double amount) {
        Module m = at(mx, my);
        if (m == null) return false;
        var size = m.opts[0];
        size.i = Math.max(0, Math.min(size.values.length - 1, size.i + (int) Math.signum(amount)));
        Config.save();
        return true;
    }
}
