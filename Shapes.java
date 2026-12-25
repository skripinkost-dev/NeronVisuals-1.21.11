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

    /** труба вдоль оси Z; верх и низ могут быть разных цветов */
    void tube(double cy, double z1, double z2, double r1, double r2, int top, int bottom) {
        for (int i = 0; i < 20; i++) {
            double a = i * Math.PI / 10, b = (i + 1) * Math.PI / 10, mid = (a + b) / 2;
            int color = shade(Math.sin(mid) > -0.25 ? top : bottom, 0.85 + 0.3 * Math.sin(mid) + 0.08 * Math.cos(mid));
            quad(v(Math.cos(a) * r1, cy + Math.sin(a) * r1, z1), v(Math.cos(b) * r1, cy + Math.sin(b) * r1, z1),
                    v(Math.cos(b) * r2, cy + Math.sin(b) * r2, z2), v(Math.cos(a) * r2, cy + Math.sin(a) * r2, z2), color);
        }
    }

    /** винт из нескольких лопастей в плоскости z */
    private void propeller(double cy, double z, double length, double width, int blades, double spin, int rgb) {
        for (int i = 0; i < blades; i++) {
            double a = spin + i * Math.PI * 2 / blades;
            double dx = Math.cos(a), dy = Math.sin(a), px = -dy * width, py = dx * width;
            quad(v(px, cy + py, z), v(-px, cy - py, z), v(dx * length - px, cy + dy * length - py, z),
                    v(dx * length + px, cy + dy * length + py, z), shade(rgb, 1));
        }
        ball(0, cy, z, width * 1.3, width * 1.3, width * 1.3, rgb);
    }

    /** шахед: песочное треугольное крыло, круглый фюзеляж, тёмный нос и толкающий винт; носом по +Z */
    void drone() {
        int sand = 0xD2BD92, under = 0xB39E74, dark = 0x3B3A36;
        tube(0, -0.85, 0.75, 0.13, 0.13, sand, under);
        tube(0, 0.75, 1.05, 0.13, 0.09, sand, under);
        tube(0, 1.05, 1.22, 0.09, 0.02, dark, dark);
        for (int s = -1; s <= 1; s += 2) {
            Vec3d nose = v(s * 0.1, 0.02, 0.8), tip = v(s * 1.55, 0.02, -0.6), back = v(s * 1.55, 0.02, -0.92),
                    root = v(s * 0.1, 0.02, -0.75);
            quad(nose, tip, back, root, shade(sand, s > 0 ? 1.08 : 0.98));
            quad(nose.add(0, -0.05, 0), tip.add(0, -0.04, 0), back.add(0, -0.04, 0), root.add(0, -0.05, 0), shade(under, 0.85));
            quad(nose, tip, tip.add(0, -0.04, 0), nose.add(0, -0.05, 0), shade(sand, 1.2));
            // элероны и кили на концах крыльев
            quad(v(s * 0.45, 0.024, -0.66), v(s * 1.35, 0.024, -0.79), v(s * 1.35, 0.024, -0.88), v(s * 0.45, 0.024, -0.76), shade(under, 0.9));
            box(s * 1.52, -0.24, -0.98, s * 1.58, 0.28, -0.62, sand);
        }
        box(-0.035, 0.1, -0.2, 0.035, 0.17, 0.35, under);
        box(-0.07, -0.19, -0.05, 0.07, -0.12, 0.25, dark);
        tube(0, -0.98, -0.85, 0.06, 0.1, dark, dark);
        propeller(0, -1.0, 0.42, 0.035, 2, System.currentTimeMillis() / 35.0, 0x2A2926);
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

    /** ПотужноЛіт: сине-жёлтая бочка на досках-крыльях с большим чёрным винтом; носом по +Z */
    void potuzhno(long now) {
        int blue = 0x1457C8, yellow = 0xFFD21E, wood = 0x55565C, iron = 0x26262B;
        tube(0, -0.75, 0.7, 0.48, 0.48, blue, yellow);
        for (double z : new double[]{-0.75, -0.3, 0.3, 0.66}) tube(0, z, z + 0.06, 0.5, 0.5, 0x0E3F93, 0xD9AE0A);
        tube(0, 0.72, 0.76, 0.48, 0.1, blue, yellow);
        tube(0, -0.75, -0.78, 0.48, 0.05, blue, yellow);
        // нижнее крыло, стойки и хвост
        box(-1.55, -0.62, -0.18, 1.55, -0.55, 0.28, wood);
        box(-0.75, 0.56, -1.12, 0.75, 0.62, -0.82, wood);
        for (int s = -1; s <= 1; s += 2) {
            box(s * 0.25, -0.56, 0.0, s * 0.31, -0.36, 0.08, iron);
            box(s * 0.2, 0.3, -1.0, s * 0.25, 0.58, -0.92, iron);
            box(s * 0.2, 0.3, -1.0, s * 0.25, 0.36, -0.7, iron);
        }
        box(-0.03, 0.0, -1.1, 0.03, 0.56, -0.88, iron);
        box(-0.05, -0.05, 0.74, 0.05, 0.05, 0.92, iron);
        propeller(0, 0.93, 0.95, 0.07, 4, now / 45.0, 0x1B1B1F);
        // открытая кабина с курицей-пилотом
        ball(0, 0.46, -0.18, 0.24, 0.05, 0.3, 0x15161B);
        ball(0, 0.6, -0.2, 0.16, 0.17, 0.16, 0xF4F4F4);
        ball(0, 0.83, -0.12, 0.12, 0.12, 0.12, 0xFFFFFF);
        cone(0, 0.93, -0.12, 0.04, 0.09, 0, 0xD82A2A);
        ball(0, 0.8, 0.01, 0.05, 0.035, 0.07, 0xF0A020);
        for (int s = -1; s <= 1; s += 2) ball(s * 0.075, 0.87, -0.02, 0.022, 0.022, 0.022, 0x101014);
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

    /** эллипсоид со светом сверху-спереди: из таких собраны питомцы и дракон */
    void ball(double cx, double cy, double cz, double rx, double ry, double rz, int rgb) {
        int rows = 8, cols = 12;
        for (int i = 0; i < rows; i++) {
            double a1 = Math.PI * i / rows - Math.PI / 2, a2 = Math.PI * (i + 1) / rows - Math.PI / 2;
            for (int j = 0; j < cols; j++) {
                double b1 = Math.PI * 2 * j / cols, b2 = Math.PI * 2 * (j + 1) / cols;
                double am = (a1 + a2) / 2, bm = (b1 + b2) / 2;
                double light = 0.82 + 0.3 * Math.sin(am) + 0.12 * Math.cos(am) * Math.sin(bm);
                quad(point(cx, cy, cz, rx, ry, rz, a1, b1), point(cx, cy, cz, rx, ry, rz, a1, b2),
                        point(cx, cy, cz, rx, ry, rz, a2, b2), point(cx, cy, cz, rx, ry, rz, a2, b1), shade(rgb, light));
            }
        }
    }

    private Vec3d point(double cx, double cy, double cz, double rx, double ry, double rz, double a, double b) {
        return v(cx + Math.cos(a) * Math.cos(b) * rx, cy + Math.sin(a) * ry, cz + Math.cos(a) * Math.sin(b) * rz);
    }

    /** конус вверх: уши, рога, зубцы */
    void cone(double cx, double cy, double cz, double r, double h, double lean, int rgb) {
        Vec3d tip = v(cx + lean, cy + h, cz);
        for (int i = 0; i < 10; i++) {
            double a = Math.PI * i / 5, b = Math.PI * (i + 1) / 5;
            quad(v(cx + Math.cos(a) * r, cy, cz + Math.sin(a) * r), v(cx + Math.cos(b) * r, cy, cz + Math.sin(b) * r),
                    tip, tip, shade(rgb, 0.85 + 0.3 * Math.sin((a + b) / 2)));
        }
    }

    private void eyes(double x, double y, double z, double gap, double r, int iris) {
        for (int s = -1; s <= 1; s += 2) {
            ball(x + s * gap, y, z, r, r, r * 0.6, 0xFFFFFF);
            ball(x + s * gap, y, z + r * 0.55, r * 0.55, r * 0.75, r * 0.3, iris);
            box(x + s * gap + r * 0.1, y + r * 0.2, z + r * 0.86, x + s * gap + r * 0.4, y + r * 0.5, z + r * 0.9, 0xFFFFFF);
        }
    }

    void shoulder(String type, double y, long now) {
        double bob = Math.sin(now / 300.0) * 0.012, x = -0.38;
        boolean blink = now % 3200 < 130;
        if (type.equals("Слайм")) {
            double squash = Math.max(0, Math.sin(now / 250.0)) * 0.045;
            ball(x, y + 0.11 - squash / 2, 0, 0.14 + squash / 2, 0.12 - squash / 2, 0.14 + squash / 2, 0x6FD65A);
            if (!blink) eyes(x, y + 0.13 - squash, 0.12, 0.05, 0.028, 0x14300F);
        } else if (type.equals("Котик")) {
            ball(x, y + 0.08, -0.03, 0.09, 0.085, 0.12, 0xF0A64E);
            ball(x, y + 0.21 + bob, 0.07, 0.105, 0.09, 0.09, 0xF7B560);
            ball(x, y + 0.185 + bob, 0.15, 0.04, 0.028, 0.025, 0xFFF0DC);
            ball(x, y + 0.197 + bob, 0.176, 0.012, 0.009, 0.008, 0xE4607A);
            for (int s = -1; s <= 1; s += 2) {
                cone(x + s * 0.06, y + 0.27 + bob, 0.06, 0.035, 0.085, s * 0.02, 0xD98A36);
                ball(x + s * 0.045, y + 0.015, 0.07, 0.028, 0.022, 0.04, 0xFFF0DC);
            }
            if (!blink) eyes(x, y + 0.23 + bob, 0.145, 0.042, 0.022, 0x2E5A1C);
            for (int i = 0; i < 9; i++) {
                double t = i / 8.0;
                ball(x + Math.sin(now / 350.0 + t * 2) * 0.05 * t, y + 0.05 + t * t * 0.2, -0.14 - Math.sin(t * 2.4) * 0.1,
                        0.026, 0.026, 0.026, i > 6 ? 0xFFF0DC : 0xD98A36);
            }
        } else {
            ball(x, y + 0.11, 0, 0.085, 0.11, 0.085, 0xE0342C);
            ball(x, y + 0.245 + bob, 0.025, 0.075, 0.072, 0.075, 0xF04A38);
            ball(x, y + 0.225 + bob, 0.105, 0.028, 0.03, 0.045, 0xF5C542);
            double flap = Math.max(0, Math.sin(now / 900.0)) * Math.abs(Math.sin(now / 90.0)) * 0.08;
            for (int s = -1; s <= 1; s += 2) {
                ball(x + s * (0.085 + flap), y + 0.11 + flap, -0.02, 0.025, 0.085, 0.065, 0x2F6FE0);
                if (!blink) ball(x + s * 0.062, y + 0.265 + bob, 0.065, 0.014, 0.014, 0.014, 0x101010);
                cone(x + s * 0.03, y - 0.005, 0.02, 0.016, 0.03, 0, 0x8A8F99);
            }
            for (int i = 0; i < 3; i++) ball(x + (i - 1) * 0.028, y + 0.0, -0.11 - i % 2 * 0.02, 0.018, 0.015, 0.075, 0x2FB85A);
        }
    }

    void dragon(long now, int body) {
        int belly = shade(body, 1.7) & 0xFFFFFF;
        double flap = Math.sin(now / 110.0);
        ball(0, 0, 0, 0.11, 0.11, 0.19, body);
        ball(0, -0.04, 0.02, 0.08, 0.08, 0.15, belly);
        for (int i = 0; i < 3; i++) ball(0, 0.05 + i * 0.035, 0.15 + i * 0.05, 0.065, 0.065, 0.065, body);
        ball(0, 0.16, 0.31, 0.095, 0.085, 0.095, body);
        ball(0, 0.135, 0.4, 0.06, 0.045, 0.07, belly);
        eyes(0, 0.185, 0.385, 0.05, 0.026, 0x3A1600);
        for (int s = -1; s <= 1; s += 2) {
            cone(s * 0.05, 0.22, 0.28, 0.022, 0.11, s * 0.04, 0xF5D060);
            ball(s * 0.07, -0.1, 0.07, 0.03, 0.045, 0.04, body);
            ball(s * 0.07, -0.1, -0.09, 0.035, 0.045, 0.045, body);
            // перепончатое крыло: три пальца и натянутая между ними кожа
            Vec3d root = v(s * 0.09, 0.05, 0.02), elbow = v(s * 0.32, 0.17 + flap * 0.12, 0.05);
            Vec3d[] tips = {v(s * 0.66, 0.14 + flap * 0.28, 0.02), v(s * 0.55, 0.02 + flap * 0.2, -0.2),
                    v(s * 0.33, -0.02 + flap * 0.1, -0.27)};
            for (int i = 0; i < 2; i++) quad(elbow, tips[i], tips[i].lerp(tips[i + 1], 0.5).lerp(elbow, 0.22), tips[i + 1], shade(belly, 0.95 - i * 0.1));
            quad(root, elbow, tips[2], v(s * 0.08, 0, -0.14), shade(belly, 0.75));
            for (Vec3d tip : tips) quad(elbow, tip, tip.add(0, 0.018, 0), elbow.add(0, 0.03, 0), shade(body, 0.8));
            quad(root, elbow, elbow.add(0, 0.035, 0), root.add(0, 0.05, 0), shade(body, 1.1));
        }
        for (int i = 0; i < 4; i++) cone(0, 0.09 - i * 0.004, 0.09 - i * 0.07, 0.022, 0.06, 0, 0xF5D060);
        for (int i = 0; i < 9; i++) {
            double r = 0.07 - i * 0.0065;
            ball(Math.sin(now / 200.0 - i * 0.6) * 0.008 * i, Math.sin(now / 320.0 - i * 0.5) * 0.006 * i, -0.19 - i * 0.055, r, r, r * 1.3, body);
        }
        cone(Math.sin(now / 200.0 - 5.4) * 0.072, 0, -0.68, 0.04, 0.09, 0, 0xF5D060);
    }

    /** style: перья, демон или неон; y — высота плеч */
    void wings(double y, double flap, int rgb, double size, String style) {
        for (int side = -1; side <= 1; side += 2) {
            Vec3d root = v(side * 0.08, y - 0.05, -0.17);
            if (style.equals("Демон")) {
                Vec3d elbow = v(side * 0.62 * size, y + 0.42 * size, -0.3 - flap * 0.12);
                Vec3d[] tips = new Vec3d[4];
                for (int i = 0; i < 4; i++) {
                    double a = 0.35 - i * 0.5 + flap * 0.22;
                    double len = (1.15 - i * 0.16) * size;
                    tips[i] = v(side * (0.62 * size + Math.cos(a) * len * 0.75), y + 0.42 * size + Math.sin(a) * len, -0.45 - flap * 0.3);
                }
                for (int i = 0; i < 3; i++) {
                    Vec3d dip = tips[i].lerp(tips[i + 1], 0.5).lerp(elbow, 0.25);
                    quad(elbow, tips[i], dip, tips[i + 1], (shade(rgb, 0.75 - i * 0.1) & 0xFFFFFF) | 0xE6000000);
                }
                quad(root, elbow, tips[3], v(side * 0.1, y - 0.6 * size, -0.2), (shade(rgb, 0.45) & 0xFFFFFF) | 0xE6000000);
                for (Vec3d tip : tips) quad(elbow, tip, tip.add(0, 0.035, 0), elbow.add(0, 0.06, 0), shade(0x2A2230, 1));
                quad(root, elbow, elbow.add(0, 0.08, 0), root.add(0, 0.09, 0), shade(0x2A2230, 1.3));
                continue;
            }
            boolean neon = style.equals("Неон");
            // три ряда перьев: длинные маховые и два коротких поверх них
            for (int layer = 0; layer < (neon ? 1 : 3); layer++) {
                int count = 11 - layer * 2;
                for (int i = 0; i < count; i++) {
                    double t = i / (count - 1.0);
                    double angle = 0.95 - t * 1.75 + flap * 0.25;
                    double len = (1.25 - Math.abs(t - 0.2) * 0.75) * size * (1 - layer * 0.28);
                    double back = 0.45 + flap * 0.3, z = -0.18 - layer * 0.012;
                    Vec3d base = v(side * 0.1, y - t * 0.35, z);
                    Vec3d tip = v(side * (0.1 + Math.cos(angle) * len), y - t * 0.35 + Math.sin(angle) * len, z - back * len * 0.6);
                    Vec3d mid = base.add(tip.subtract(base).multiply(0.65));
                    int color = shade(rgb, 1.3 - t * 0.45 + layer * 0.15);
                    if (neon) {
                        quad(base, mid.add(0, 0.05 * size, 0), tip, mid.add(0, -0.05 * size, 0), (color & 0xFFFFFF) | 0x66000000);
                        quad(base, mid.add(0, 0.012, 0), tip, mid.add(0, -0.012, 0), 0xFFFFFFFF);
                    } else {
                        quad(base, mid.add(0, 0.085 * size, 0), tip, mid.add(0, -0.1 * size, 0), color);
                        quad(base, mid.add(0, 0.008, -0.004), tip, mid.add(0, -0.008, -0.004), shade(rgb, 1.7));
                    }
                }
            }
        }
    }

    /** плащ с волной; flag — сине-жёлтый */
    void cape(double y, double speed, long now, int rgb, boolean flag) {
        double lift = Math.min(1.1, speed * 4);
        Vec3d[] last = null;
        for (int i = 0; i <= 14; i++) {
            double t = i / 14.0;
            double drop = Math.cos(lift) * t, back = 0.16 + Math.sin(lift) * t + t * 0.12;
            Vec3d[] row = new Vec3d[7];
            for (int j = 0; j <= 6; j++) {
                double u = j / 6.0;
                double wave = Math.sin(now / 220.0 - t * 4 + u * 3) * 0.045 * t;
                row[j] = v((u - 0.5) * (0.6 + t * 0.1), y - drop, -back - wave);
            }
            if (last != null) {
                int base = flag ? (i <= 7 ? 0x0057B7 : 0xFFD700) : rgb;
                for (int j = 0; j < 6; j++) {
                    double fold = 0.95 + 0.18 * Math.sin(now / 220.0 - t * 4 + j * 0.5 + 1.5);
                    quad(last[j], last[j + 1], row[j + 1], row[j], shade(base, fold * (flag ? 1 : 1.1 - t * 0.35)));
                }
            }
            last = row;
        }
    }

    void headwear(String type, double top) {
        int gold = 0xF5C542;
        if (type.equals("Корона")) {
            box(-0.27, top, -0.27, 0.27, top + 0.09, 0.27, gold);
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    if (x == 0 && z == 0) continue;
                    box(x * 0.22 - 0.045, top + 0.09, z * 0.22 - 0.045, x * 0.22 + 0.045, top + 0.22, z * 0.22 + 0.045, gold);
                }
            }
            box(-0.05, top + 0.01, 0.27, 0.05, top + 0.08, 0.29, 0xE0304A);
        } else if (type.equals("Рожки")) {
            for (int s = -1; s <= 1; s += 2) {
                box(s * 0.12, top - 0.03, 0.05, s * 0.23, top + 0.1, 0.16, 0x8A1F2D);
                box(s * 0.17, top + 0.1, 0.07, s * 0.26, top + 0.22, 0.14, 0xB8293B);
                box(s * 0.23, top + 0.22, 0.09, s * 0.29, top + 0.32, 0.13, 0xE8E0D8);
            }
        } else if (type.equals("Уши кота")) {
            for (int s = -1; s <= 1; s += 2) {
                box(s * 0.09, top - 0.02, -0.04, s * 0.26, top + 0.08, 0.05, 0x2B2430);
                box(s * 0.13, top + 0.08, -0.03, s * 0.25, top + 0.15, 0.04, 0x2B2430);
                box(s * 0.17, top + 0.15, -0.02, s * 0.23, top + 0.21, 0.03, 0x2B2430);
                box(s * 0.14, top + 0.02, 0.05, s * 0.22, top + 0.12, 0.056, 0xFF8FB8);
            }
        } else if (type.equals("Колпак ведьмы")) {
            box(-0.42, top, -0.42, 0.42, top + 0.04, 0.42, 0x2A1844);
            for (int i = 0; i < 6; i++) {
                double w = 0.25 - i * 0.04, y = top + 0.04 + i * 0.1, z = -i * i * 0.006;
                box(-w, y, z - w, w, y + 0.1, z + w, 0x3A2060);
            }
            box(-0.26, top + 0.04, -0.26, 0.26, top + 0.11, 0.26, 0xF5A524);
        } else if (type.equals("Наушники")) {
            box(-0.3, top - 0.02, -0.04, 0.3, top + 0.04, 0.04, 0x222028);
            for (int s = -1; s <= 1; s += 2) {
                box(s * 0.26, top - 0.26, -0.04, s * 0.31, top, 0.04, 0x222028);
                box(s * 0.26, top - 0.37, -0.1, s * 0.35, top - 0.15, 0.1, 0x9B5CFF);
                box(s * 0.35, top - 0.32, -0.05, s * 0.37, top - 0.2, 0.05, 0x35F0FF);
            }
        } else {
            box(-0.36, top, -0.36, 0.36, top + 0.05, 0.36, 0x17151C);
            box(-0.22, top + 0.05, -0.22, 0.22, top + 0.45, 0.22, 0x17151C);
            box(-0.23, top + 0.08, -0.23, 0.23, top + 0.15, 0.23, 0x9B5CFF);
        }
    }

    /** меч наискосок за спиной */
    void backSword(double y, int rgb) {
        for (int i = 0; i < 14; i++) {
            double x = -0.42 + i * 0.062, h = y - 0.8 + i * 0.062;
            int color = i < 3 ? 0x5A3B22 : rgb;
            box(x, h, -0.24, x + 0.09, h + 0.09, -0.18, color);
            if (i == 3) {
                box(x - 0.09, h + 0.06, -0.25, x + 0.01, h + 0.16, -0.17, 0xF5C542);
                box(x + 0.07, h - 0.08, -0.25, x + 0.17, h + 0.02, -0.17, 0xF5C542);
            }
        }
    }

    /** пятна гепарда поверх питомца */
    void spots() {
        double[][] at = {{0.16, -0.3}, {0.3, -0.18}, {0.19, -0.05}, {0.31, 0.06}, {0.2, 0.18}};
        for (double[] p : at) {
            box(-0.136, p[0], p[1], -0.13, p[0] + 0.05, p[1] + 0.06, 0x3A2410);
            box(0.13, p[0], p[1], 0.136, p[0] + 0.05, p[1] + 0.06, 0x3A2410);
            box(-0.05, 0.381, p[1], 0.01, 0.386, p[1] + 0.05, 0x3A2410);
        }
    }

    /** такса: длинное тело, уши, виляющий хвост; step — фаза шага */
    void dog(double step, double walk, long now, int body) {
        int tan = 0xC8813A, dark = 0x17120F;
        double bob = Math.abs(Math.sin(step)) * 0.03 * walk;
        box(-0.13, 0.14 + bob, -0.38, 0.13, 0.38 + bob, 0.3, body);
        box(-0.135, 0.13 + bob, 0.12, 0.135, 0.22 + bob, 0.305, tan);
        for (int i = 0; i < 4; i++) {
            double x = i % 2 == 0 ? -0.13 : 0.05, z = i < 2 ? 0.17 : -0.35;
            double swing = Math.sin(step + (i == 0 || i == 3 ? 0 : Math.PI)) * 0.07 * walk;
            box(x, 0.02, z + swing, x + 0.08, 0.16, z + 0.09 + swing, body);
            box(x, 0, z + swing, x + 0.08, 0.04, z + 0.11 + swing, tan);
        }
        box(-0.12, 0.3 + bob, 0.24, 0.12, 0.54 + bob, 0.46, body);
        box(-0.07, 0.31 + bob, 0.46, 0.07, 0.41 + bob, 0.6, tan);
        box(-0.03, 0.39 + bob, 0.58, 0.03, 0.43 + bob, 0.62, dark);
        for (int s = -1; s <= 1; s += 2) {
            box(s * 0.12, 0.28 + bob, 0.27, s * 0.17, 0.52 + bob, 0.39, 0x3A241A);
            box(s * 0.04, 0.45 + bob, 0.461, s * 0.08, 0.49 + bob, 0.47, 0xFFFFFF);
            box(s * 0.045, 0.45 + bob, 0.47, s * 0.07, 0.48 + bob, 0.475, dark);
        }
        double wag = Math.sin(now / 110.0) * 0.08;
        for (int i = 0; i < 4; i++) {
            double x = wag * i / 3.0, y = 0.33 + bob + i * 0.045, z = -0.38 - i * 0.06;
            box(x - 0.025, y, z - 0.07, x + 0.025, y + 0.05, z, body);
        }
    }
}
