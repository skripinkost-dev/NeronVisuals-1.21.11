package neron;

import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;

/** Функции, которые меняют отрисовку самой игры; вызываются из миксинов. */
public final class Tweaks {
    private static final Module HAND = new Module("hand", "Своя рука", "Visuals",
            Module.slider("Вбок", -100, 100, 10, 0, ""), Module.slider("Высота", -100, 100, 10, 0, ""),
            Module.slider("Дальность", -100, 100, 10, 0, ""), Module.slider("Размер", 50, 150, 5, 100, "%"));
    private static final Module ASPECT = new Module("aspect", "Aspect Ratio", "Visuals",
            Module.slider("Ширина", 60, 140, 5, 80, "%"));
    private static final Module NORENDER = new Module("norender", "No Render", "Visuals",
            Module.yes("Огонь на экране"), Module.yes("Тряска от урона"));

    private static final Module SKY = new Module("sky", "Цвет неба", "Visuals", Module.color(),
            Module.yes("Туман тоже"), Module.slider("Яркость", 10, 100, 10, 80, "%"));
    private static final Module ITEMS = new Module("itemphysic", "Item Physics", "Visuals");
    private static final Module HANDS = new Module("hands3d", "3D Hands", "Visuals",
            Module.choice("Вид", "Кожа", "Переливающиеся", "Цвет"), Module.color(),
            Module.slider("Размер", 60, 150, 10, 100, "%"));

    static void register() { }

    /** цвет неба в формате 0xAARRGGBB или 0, если функция выключена */
    public static int sky() {
        if (!SKY.on) return 0;
        int rgb = Module.rgb(SKY.opts[0]);
        float light = value(SKY, 2);
        int r = (int) (((rgb >> 16) & 255) * light), g = (int) (((rgb >> 8) & 255) * light), b = (int) ((rgb & 255) * light);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    public static int fog() {
        return SKY.on && SKY.opts[1].yes() ? sky() : 0;
    }

    /** предметы на земле лежат плашмя и не крутятся */
    public static boolean flatItems() {
        return ITEMS.on;
    }

    /** вызывается вместо обычной пустой руки от первого лица */
    public static boolean arm(MatrixStack m, OrderedRenderCommandQueue queue, float equip, float swing, boolean left) {
        if (!HANDS.on) return false;
        float side = left ? -1 : 1;
        float wave = MathHelper.sin(MathHelper.sqrt(swing) * MathHelper.PI);
        String kind = HANDS.opts[0].get();
        int rgb = switch (kind) {
            case "Переливающиеся" -> java.awt.Color.HSBtoRGB(System.currentTimeMillis() % 3000 / 3000f, 0.65f, 1f) & 0xFFFFFF;
            case "Цвет" -> Module.rgb(HANDS.opts[1]) & 0xFFFFFF;
            default -> 0xD9A07C;
        };
        m.push();
        m.translate(side * (0.52f - 0.3f * wave), -0.48f - equip * 0.6f + 0.12f * wave, -0.75f - 0.2f * wave);
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * (24 + 30 * wave)));
        m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(18 - 45 * wave));
        float size = value(HANDS, 2);
        m.scale(size, size, size);
        queue.submitCustom(m, RenderLayers.debugQuads(), (entry, buffer) -> {
            var matrix = entry.getPositionMatrix();
            // предплечье, ладонь, четыре пальца и большой палец
            box(buffer, matrix, -0.075f, -0.075f, 0.02f, 0.075f, 0.065f, 0.75f, rgb);
            box(buffer, matrix, -0.09f, -0.06f, -0.16f, 0.09f, 0.05f, 0.02f, rgb);
            for (int i = 0; i < 4; i++) {
                float x = -0.09f + i * 0.047f;
                box(buffer, matrix, x, -0.045f, -0.29f - (i == 1 || i == 2 ? 0.02f : 0), x + 0.04f, 0.02f, -0.16f, rgb);
                box(buffer, matrix, x, -0.085f, -0.29f - (i == 1 || i == 2 ? 0.02f : 0), x + 0.04f, -0.045f, -0.24f, rgb);
            }
            float t = -side * 0.11f;
            box(buffer, matrix, t - 0.028f, -0.05f, -0.17f, t + 0.028f, 0.02f, -0.03f, rgb);
        });
        m.pop();
        return true;
    }

    private static void box(VertexConsumer buffer, Matrix4f matrix, float x, float y, float z,
                            float x2, float y2, float z2, int rgb) {
        face(buffer, matrix, rgb, 1.08f, x, y2, z, x2, y2, z, x2, y2, z2, x, y2, z2);
        face(buffer, matrix, rgb, 0.6f, x, y, z, x2, y, z, x2, y, z2, x, y, z2);
        face(buffer, matrix, rgb, 0.9f, x, y, z, x, y, z2, x, y2, z2, x, y2, z);
        face(buffer, matrix, rgb, 0.78f, x2, y, z, x2, y, z2, x2, y2, z2, x2, y2, z);
        face(buffer, matrix, rgb, 0.98f, x, y, z, x2, y, z, x2, y2, z, x, y2, z);
        face(buffer, matrix, rgb, 0.85f, x, y, z2, x2, y, z2, x2, y2, z2, x, y2, z2);
    }

    private static void face(VertexConsumer buffer, Matrix4f matrix, int rgb, float light, float... p) {
        int r = (int) Math.min(255, ((rgb >> 16) & 255) * light), g = (int) Math.min(255, ((rgb >> 8) & 255) * light);
        int b = (int) Math.min(255, (rgb & 255) * light);
        for (int i = 0; i < 12; i += 3) buffer.vertex(matrix, p[i], p[i + 1], p[i + 2]).color(0xFF000000 | r << 16 | g << 8 | b);
    }

    private static float value(Module m, int i) {
        return Integer.parseInt(m.opts[i].get().replace("%", "")) / 100f;
    }

    public static void hand(MatrixStack matrices, boolean left) {
        if (!HAND.on) return;
        matrices.translate((left ? -0.5f : 0.5f) * value(HAND, 0), 0.5f * value(HAND, 1), -0.5f * value(HAND, 2));
        float size = value(HAND, 3);
        matrices.scale(size, size, size);
    }

    /** во сколько раз растянуть картинку по горизонтали */
    public static float stretch() {
        return ASPECT.on ? 1f / value(ASPECT, 0) : 1f;
    }

    public static boolean hideFire() {
        return NORENDER.on && NORENDER.opts[0].yes();
    }

    public static boolean hideHurt() {
        return NORENDER.on && NORENDER.opts[1].yes();
    }
}
