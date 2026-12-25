package neron;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class NeronVisuals implements ClientModInitializer {
    static final Module BRIGHT = new Module("bright", "Fullbright", "Visuals");
    static final Module TIME = new Module("time", "Time Changer", "Visuals",
            Module.choice("Время", "День", "Закат", "Ночь", "Рассвет"));
    static final Module CROSS = new Module("cross", "Crosshair", "Visuals", Module.color(),
            Module.slider("Радиус", 3, 20, 1, 6, ""));
    static final Module SPRINT = new Module("sprint", "Sprint", "Player");
    static final Module RESPAWN = new Module("respawn", "Auto Respawn", "Player");

    static final Module MAINMENU = new Module("mainmenu", "Главное меню", "HUD");
    static {
        MAINMENU.on = true;
    }
    // «Обычное меню» действует только до перезапуска игры
    static boolean vanillaMenu;

    private KeyBinding menuKey;

    @Override
    public void onInitializeClient() {
        Hud.register();
        Effects.register();
        Wardrobe.register();
        Visuals.register();
        Tweaks.register();
        Screens.register();
        Config.load();
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.neronvisuals.menu", GLFW.GLFW_KEY_RIGHT_SHIFT, KeyBinding.Category.MISC));

        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        HudElementRegistry.addLast(Identifier.of("neronvisuals", "hud"), (ctx, counter) -> Hud.render(ctx));

        // перетаскивание HUD мышкой при открытом чате, колёсико меняет размер
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof ChatScreen)) return;
            ScreenMouseEvents.allowMouseClick(screen).register((s, click) -> !Hud.press(click.x(), click.y(), click.button()));
            ScreenMouseEvents.allowMouseDrag(screen).register((s, click, dx, dy) -> !Hud.drag(click.x(), click.y()));
            ScreenMouseEvents.allowMouseRelease(screen).register((s, click) -> !Hud.release());
            ScreenMouseEvents.allowMouseScroll(screen).register((s, mx, my, h, v) -> !Hud.scroll(mx, my, v));
            ScreenEvents.remove(screen).register(s -> Hud.release());
        });
    }

    private void tick(MinecraftClient mc) {
        while (menuKey.wasPressed()) {
            if (mc.currentScreen == null) mc.setScreen(new Menu(null));
        }
        if (MAINMENU.on && !vanillaMenu && mc.currentScreen instanceof TitleScreen) mc.setScreen(new MainMenu());
        var p = mc.player;
        if (p == null || mc.world == null) return;

        // клавиши, назначенные функциям в меню
        for (Module m : Module.ALL) {
            boolean down = m.key > 0 && InputUtil.isKeyPressed(mc.getWindow(), m.key);
            if (down && !m.down && mc.currentScreen == null) toggle(m);
            m.down = down;
        }

        if (BRIGHT.on) p.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 400, 0, false, false, false));
        if (SPRINT.on && mc.options.forwardKey.isPressed() && !p.isSneaking() && !p.horizontalCollision
                && !p.isUsingItem() && p.getHungerManager().getFoodLevel() > 6) p.setSprinting(true);
        if (RESPAWN.on && mc.currentScreen instanceof DeathScreen) {
            p.requestRespawn();
            mc.setScreen(null);
        }
        if (TIME.on) {
            mc.world.getLevelProperties().setTimeOfDay(switch (TIME.opts[0].get()) {
                case "Закат" -> 12500L;
                case "Ночь" -> 18000L;
                case "Рассвет" -> 23200L;
                default -> 6000L;
            });
        }
        Hud.tick(mc);
        Effects.tick(mc);
        Wardrobe.tick(mc);
    }

    static void toggle(Module m) {
        m.on = !m.on;
        var p = MinecraftClient.getInstance().player;
        if (!m.on && m == BRIGHT && p != null) p.removeStatusEffect(StatusEffects.NIGHT_VISION);
        Config.save();
    }
}
