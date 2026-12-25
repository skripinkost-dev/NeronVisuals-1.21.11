package neron;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/** Главный экран: рука из точек, над ней крутится буква N. */
final class MainMenu extends Screen {
    private static final String[] LETTER = {
            "##.....##",
            "###....##",
            "####...##",
            "##.##..##",
            "##..##.##",
            "##...####",
            "##....###",
            "##.....##"};
    private static final String[] BUTTONS = {"Одиночная игра", "Сетевая игра", "NeronVisuals", "Настройки", "Выйти из игры"};
    // рука: отрезки x1, y1, x2, y2, толщина; начало координат — центр ладони
    private static final double[][] HAND = {
            {-105, 100, -50, 50, 17},   // предплечье
            {-50, 50, -12, 22, 14},     // запястье
            {-22, 20, 24, 8, 12},       // ладонь
            {-14, 30, 26, 20, 9},
            {20, 6, 46, -6, 6},         // пальцы
            {46, -6, 58, -24, 5},
            {24, 16, 54, 10, 6},
            {54, 10, 70, -4, 5},
            {24, 27, 52, 26, 5},
            {52, 26, 66, 16, 4},
            {-30, 16, -38, -8, 7},      // большой палец
            {-38, -8, -34, -28, 5}};

    private final List<int[]> dots = new ArrayList<>();

    MainMenu() {
        super(Text.literal("NeronVisuals"));
    }

    @Override
    protected void init() {
        // точки руки считаются один раз под размер экрана
        dots.clear();
        double k = scale();
        for (double y = -40; y <= 125; y += 3) {
            for (double x = -125; x <= 80; x += 3) {
                double depth = -1;
                for (double[] s : HAND) {
                    double dx = s[2] - s[0], dy = s[3] - s[1];
                    double t = Math.max(0, Math.min(1, ((x - s[0]) * dx + (y - s[1]) * dy) / (dx * dx + dy * dy)));
                    depth = Math.max(depth, s[4] - Math.hypot(x - s[0] - dx * t, y - s[1] - dy * t));
                }
                if (depth < 0) continue;
                // тёплый свет по краю, ближе к букве ярче
                double light = Math.max(0.2, 1 - depth / 14) * Math.max(0.25, 1 - Math.hypot(x, y + 30) / 190);
                int r = (int) (60 + 195 * light), g = (int) (40 + 150 * light), b = (int) (35 + 130 * light);
                dots.add(new int[]{(int) (handX() + x * k), (int) (handY() + y * k), 0xFF000000 | r << 16 | g << 8 | b});
            }
        }
    }

    private double scale() { return Math.min(width / 440.0, height / 260.0); }
    private int handX() { return (int) (width * 0.34); }
    private int handY() { return (int) (height * 0.56); }
    private int buttonX() { return (int) (width * 0.64); }
    private int buttonY(int i) { return height / 2 - 40 + i * 24; }
    private int buttonW() { return Math.min(150, width - buttonX() - 10); }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
        ctx.fill(0, 0, width, height, 0xFF050507);
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        long now = System.currentTimeMillis();
        double k = scale();
        int size = Math.max(2, (int) Math.round(2 * k));
        for (int[] d : dots) ctx.fill(d[0], d[1], d[0] + size, d[1] + size, d[2]);

        // буква крутится вокруг вертикальной оси, несколько слоёв дают объём
        double a = now / 900.0, cos = Math.cos(a), sin = Math.sin(a);
        double step = 7 * k, cx = handX(), cy = handY() - 72 * k + Math.sin(now / 600.0) * 3 * k;
        int layers = 4;
        for (int n = 0; n < layers; n++) {
            // сначала дальние слои
            int layer = cos >= 0 ? n : layers - 1 - n;
            boolean front = n == layers - 1;
            double z = (layer - (layers - 1) / 2.0) * 3 * k;
            for (int row = 0; row < LETTER.length; row++) {
                for (int col = 0; col < LETTER[row].length(); col++) {
                    if (LETTER[row].charAt(col) != '#') continue;
                    int x = (int) Math.round(cx + (col - 4) * step * cos + z * sin);
                    int y = (int) Math.round(cy + (row - 3.5) * step);
                    int dot = Math.max(2, (int) (4 * k));
                    if (front) ctx.fill(x - 2, y - 2, x + dot + 2, y + dot + 2, 0x30B8C8FF);
                    ctx.fill(x, y, x + dot, y + dot, front ? 0xFFFFFFFF : 0xFF6A74A0);
                }
            }
        }

        int bx = buttonX(), bw = buttonW();
        var ms = ctx.getMatrices();
        ms.pushMatrix();
        ms.translate((float) bx, (float) (buttonY(0) - 30));
        ms.scale(1.8f, 1.8f);
        ctx.drawTextWithShadow(textRenderer, "✱ NERON", 0, 0, 0xFFE8ECFF);
        ms.popMatrix();
        for (int i = 0; i < BUTTONS.length; i++) {
            boolean hover = over(mx, my, i);
            Draw.round(ctx, bx, buttonY(i), bw, 20, 6, hover ? 0xFF3A3A48 : 0xFF17171D);
            ctx.drawCenteredTextWithShadow(textRenderer, BUTTONS[i], bx + bw / 2, buttonY(i) + 6, 0xFFFFFFFF);
        }
        ctx.drawCenteredTextWithShadow(textRenderer, "Текущий аккаунт: " + client.getSession().getUsername(),
                bx + bw / 2, buttonY(BUTTONS.length) + 4, 0xFF8A8A9A);
        ctx.drawTextWithShadow(textRenderer, "Обычное меню", 6, height - 14, 0xFF77778A);
    }

    private boolean over(double mx, double my, int i) {
        return mx >= buttonX() && mx < buttonX() + buttonW() && my >= buttonY(i) && my < buttonY(i) + 20;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) return false;
        double mx = click.x(), my = click.y();
        if (mx < 90 && my > height - 20) {
            NeronVisuals.vanillaMenu = true;
            client.setScreen(new TitleScreen());
            return true;
        }
        for (int i = 0; i < BUTTONS.length; i++) {
            if (!over(mx, my, i)) continue;
            switch (i) {
                case 0 -> client.setScreen(new SelectWorldScreen(this));
                case 1 -> client.setScreen(new MultiplayerScreen(this));
                case 2 -> client.setScreen(new Menu(null));
                case 3 -> client.setScreen(new OptionsScreen(this, client.options));
                default -> client.scheduleStop();
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
