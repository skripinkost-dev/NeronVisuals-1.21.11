package neron;

import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;

/** Объёмные модели из цветных граней. */
final class Shapes {
    private final VertexConsumerProvider out;
    private final MatrixStack m;
    private Vec3d origin, right, forward;

    Shapes(VertexConsumerProvider out, MatrixStack m) {
        this.out = out;
        this.m = m;
    }

    void at(Vec3d origin, float yaw) {
        double a = Math.toRadians(yaw);
        this.origin = origin;
        forward = new Vec3d(-Math.sin(a), 0, Math.cos(a));
        right = new Vec3d(-Math.cos(a), 0, -Math.sin(a));
    }

    private Vec3d v(double x, double y, double z) {
        return origin.add(right.multiply(x)).add(0, y, 0).add(forward.multiply(z));
    }

    private void quad(Vec3d a, Vec3d b, Vec3d c, Vec3d d, int color) {
        VertexConsumer buf = out.getBuffer(RenderLayers.debugQuads());
        var matrix = m.peek().getPositionMatrix();
        for (Vec3d p : new Vec3d[]{a, b, c, d}) buf.vertex(matrix, (float) p.x, (float) p.y, (float) p.z).color(color);
    }

    private static int shade(int rgb, double k) {
        int r = (int) Math.min(255, ((rgb >> 16) & 255) * k);
        int g = (int) Math.min(255, ((rgb >> 8) & 255) * k);
        int b = (int) Math.min(255, (rgb & 255) * k);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    private void box(double x1, double y1, double z1, double x2, double y2, double z2, int rgb) {
        quad(v(x1, y2, z1), v(x2, y2, z1), v(x2, y2, z2), v(x1, y2, z2), shade(rgb, 1.25));
        quad(v(x1, y1, z1), v(x2, y1, z1), v(x2, y1, z2), v(x1, y1, z2), shade(rgb, 0.55));
        // боковые грани с градиентом: снизу темнее, сверху светлее — модель выглядит объёмнее
        side(v(x1, y1, z2), v(x2, y1, z2), v(x2, y2, z2), v(x1, y2, z2), rgb, 1.0);
        side(v(x1, y1, z1), v(x2, y1, z1), v(x2, y2, z1), v(x1, y2, z1), rgb, 0.9);
        side(v(x1, y1, z1), v(x1, y1, z2), v(x1, y2, z2), v(x1, y2, z1), rgb, 0.74);
        side(v(x2, y1, z1), v(x2, y1, z2), v(x2, y2, z2), v(x2, y2, z1), rgb, 0.8);
    }

    private void side(Vec3d low1, Vec3d low2, Vec3d high2, Vec3d high1, int rgb, double light) {
        VertexConsumer buf = out.getBuffer(RenderLayers.debugQuads());
        var matrix = m.peek().getPositionMatrix();
        int dark = shade(rgb, light * 0.78), bright = shade(rgb, light * 1.14);
        for (Vec3d p : new Vec3d[]{low1, low2}) buf.vertex(matrix, (float) p.x, (float) p.y, (float) p.z).color(dark);
        for (Vec3d p : new Vec3d[]{high2, high1}) buf.vertex(matrix, (float) p.x, (float) p.y, (float) p.z).color(bright);
    }

    /** дрон-камикадзе: треугольное крыло, носом по +Z */
    void drone() {
        int body = 0x8A8F86, dark = 0x3E423C;
        box(-0.09, -0.09, -0.7, 0.09, 0.09, 0.8, body);
        box(-0.05, -0.05, 0.8, 0.05, 0.05, 0.98, dark);
        for (int s = -1; s <= 1; s += 2) {
            quad(v(0, 0, 0.55), v(s * 1.1, 0, -0.55), v(s * 1.1, 0, -0.75), v(0, 0, -0.6), shade(body, s > 0 ? 1.1 : 0.9));
            box(s * 1.08, -0.16, -0.78, s * 1.12, 0.16, -0.52, dark);
        }
        box(-0.22, -0.02, -0.76, 0.22, 0.02, -0.72, dark);
    }

    void chunk(double s, int rgb) { box(-s, -s, -s, s, s, s, rgb); }

    void smoke(Vec3d p, Vec3d side, Vec3d up, double r, int alpha) {
        Vec3d[] ring = new Vec3d[9];
        for (int i = 0; i < 9; i++) {
            double a = i * Math.PI / 4;
            ring[i] = p.add(side.multiply(Math.cos(a) * r)).add(up.multiply(Math.sin(a) * r));
        }
        int color = Math.max(0, Math.min(255, alpha)) << 24 | 0x1E1B1A;
        for (int i = 0; i < 8; i++) quad(p, p, ring[i + 1], ring[i], color);
    }

    void smoke(Vec3d p, Vec3d side, Vec3d up, double r, int alpha) {
        Vec3d[] ring = new Vec3d[9];
        for (int i = 0; i < 9; i++) {
            double a = i * Math.PI / 4;
            ring[i] = p.add(side.multiply(Math.cos(a) * r)).add(up.multiply(Math.sin(a) * r));
        }
        int color = Math.max(0, Math.min(255, alpha)) << 24 | 0x1E1B1A;
        for (int i = 0; i < 8; i++) quad(p, p, ring[i + 1], ring[i], color);
    }

    /** ПотужноЛіт: сине-жёлтая бочка с крыльями и курицей-пилотом, носом по +Z */
    void potuzhno(long now) {
        int blue = 0x0057B7, yellow = 0xFFD700;
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6, b = (i + 1) * Math.PI / 6;
            double x1 = Math.cos(a) * 0.38, y1 = Math.sin(a) * 0.38, x2 = Math.cos(b) * 0.38, y2 = Math.sin(b) * 0.38;
            double light = 0.8 + 0.35 * Math.max(0, Math.sin(a));
            int color = shade(Math.sin(a + Math.PI / 12) >= 0 ? blue : yellow, light);
            quad(v(x1, y1, -0.65), v(x2, y2, -0.65), v(x2, y2, 0.65), v(x1, y1, 0.65), color);
            quad(v(0, 0, 0.65), v(x1, y1, 0.65), v(x2, y2, 0.65), v(0, 0, 0.65), shade(yellow, 1));
            quad(v(0, 0, -0.65), v(x1, y1, -0.65), v(x2, y2, -0.65), v(0, 0, -0.65), shade(blue, 0.7));
        }
        box(-1.3, 0.3, -0.15, 1.3, 0.36, 0.2, yellow);
        box(-1.32, 0.29, -0.16, -1.0, 0.37, 0.21, blue);
        box(1.0, 0.29, -0.16, 1.32, 0.37, 0.21, blue);
        double spin = now / 40.0;
        for (int i = 0; i < 3; i++) {
            double a = spin + i * Math.PI * 2 / 3;
            quad(v(0, 0, 0.72), v(Math.cos(a - 0.12) * 0.6, Math.sin(a - 0.12) * 0.6, 0.72),
                    v(Math.cos(a + 0.12) * 0.6, Math.sin(a + 0.12) * 0.6, 0.72), v(0, 0, 0.72), 0xFF303038);
        }
        box(-0.16, 0.34, -0.3, 0.16, 0.68, 0.02, 0xF2F2F2);
        box(-0.12, 0.66, -0.1, 0.12, 0.94, 0.14, 0xFFFFFF);
        box(-0.09, 0.72, 0.14, 0.09, 0.8, 0.26, 0xF0A020);
        box(-0.03, 0.94, -0.04, 0.03, 1.02, 0.1, 0xD02828);
    }

    /** бусик носом по +Z; door от 0 (закрыта) до 1 (открыта), roll — поворот колёс */
    void bus(int rgb, double door, double roll) {
        int glass = 0x1B2733, dark = 0x17181C;
        // корпус: пол, крыша, левый борт, перед и зад; справа проём для сдвижной двери
        box(-0.75, 0.35, -1.6, 0.75, 0.5, 1.5, rgb);
        box(-0.75, 1.85, -1.6, 0.75, 1.95, 0.9, rgb);
        box(-0.75, 0.5, -1.6, -0.68, 1.85, 0.9, rgb);
        box(-0.68, 0.5, -1.6, 0.68, 1.85, -1.52, rgb);
        box(0.68, 0.5, -1.6, 0.75, 1.85, -0.75, rgb);
        box(0.68, 0.5, 0.35, 0.75, 1.85, 0.9, rgb);
        box(-0.7, 0.5, -1.5, -0.6, 1.8, 0.85, dark);
        double slide = door * 0.95;
        box(0.76, 0.52, -0.75 - slide, 0.81, 1.82, 0.35 - slide, rgb);
        box(0.815, 1.25, -0.6 - slide, 0.82, 1.7, 0.2 - slide, glass);
        // кабина и капот
        box(-0.75, 0.5, 0.9, 0.75, 1.15, 1.5, rgb);
        box(-0.72, 1.15, 0.9, 0.72, 1.85, 1.25, glass);
        box(-0.75, 1.85, 0.9, 0.75, 1.95, 1.3, rgb);
        box(0.755, 1.2, 0.95, 0.76, 1.75, 1.2, glass);
        box(-0.76, 0.35, 1.5, 0.76, 0.55, 1.58, dark);
        box(-0.62, 0.68, 1.5, -0.36, 0.86, 1.53, 0xFFF3B0);
        box(0.36, 0.68, 1.5, 0.62, 0.86, 1.53, 0xFFF3B0);
        box(-0.62, 0.68, -1.63, -0.42, 0.9, -1.6, 0xD02828);
        box(0.42, 0.68, -1.63, 0.62, 0.9, -1.6, 0xD02828);
        for (double side : new double[]{-0.78, 0.78}) {
            for (double z : new double[]{-1.05, 1.0}) {
                for (int i = 0; i < 10; i++) {
                    double a = roll + i * Math.PI / 5, b = a + Math.PI / 5;
                    Vec3d c = v(side, 0.33, z);
                    quad(c, v(side, 0.33 + Math.sin(a) * 0.33, z + Math.cos(a) * 0.33),
                            v(side, 0.33 + Math.sin(b) * 0.33, z + Math.cos(b) * 0.33), c, shade(i % 2 == 0 ? 0x2A2B30 : dark, 1));
                }
                box(side - 0.04, 0.27, z - 0.06, side + 0.04, 0.39, z + 0.06, 0xB8BCC4);
            }
        }
    }
}
