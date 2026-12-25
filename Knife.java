package neron;

import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;

import java.util.ArrayList;
import java.util.List;

/** 3D-ножи вместо меча: профиль из полосок с толщиной. */
final class Knife {
    private final List<float[]> points = new ArrayList<>();
    private final List<Integer> colors = new ArrayList<>();
    private double turn;

    static void draw(OrderedRenderCommandQueue queue, MatrixStack m, String type, int rgb, int side,
                     float size, float swing) {
        Knife k = new Knife();
        switch (type) {
            case "Керамбит" -> k.karambit(rgb);
            case "Кинжал" -> k.dagger(rgb);
            case "Тесак" -> k.cleaver(rgb);
            case "Штык М9" -> k.bayonet(rgb);
            case "Катана" -> k.katana(rgb);
            case "Стилет" -> k.stiletto(rgb);
            default -> k.butterfly(rgb, System.currentTimeMillis(), swing);
        }
        m.push();
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * -28));
        m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-28));
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * 8));
        m.scale(size, size, size);
        queue.submitCustom(m, RenderLayers.debugQuads(), (entry, buffer) -> {
            var matrix = entry.getPositionMatrix();
            for (int i = 0; i < k.points.size(); i++) {
                float[] p = k.points.get(i);
                buffer.vertex(matrix, p[0], p[1], p[2]).color(k.colors.get(i));
            }
        });
        m.pop();
    }

    private static int shade(int rgb, double f) {
        int r = (int) Math.min(255, ((rgb >> 16) & 255) * f), g = (int) Math.min(255, ((rgb >> 8) & 255) * f);
        int b = (int) Math.min(255, (rgb & 255) * f);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    // грани копятся и отдаются игре одним куском; turn — поворот половинки бабочки
    private void quad(float[] a, float[] b, float[] c, float[] d, int color) {
        float cos = (float) Math.cos(turn), sin = (float) Math.sin(turn);
        for (float[] p : new float[][]{a, b, c, d}) {
            points.add(new float[]{p[0], p[1] * cos - p[2] * sin, p[1] * sin + p[2] * cos});
            colors.add(color);
        }
    }

    private static float[] p(double x, double y, double z) {
        return new float[]{(float) x, (float) y, (float) z};
    }

    /** кусок от высоты y1 до y2: края по z (a..b), толщина t */
    private void seg(double y1, double a1, double b1, double y2, double a2, double b2, double t, int rgb) {
        for (int s = -1; s <= 1; s += 2) {
            double x = s * t;
            double m1 = (a1 + b1) / 2, m2 = (a2 + b2) / 2;
            // середина с ребром жёсткости, поэтому грани разного оттенка
            quad(p(x * 0.3, y1, a1), p(x, y1, m1), p(x, y2, m2), p(x * 0.3, y2, a2), shade(rgb, s > 0 ? 1.45 : 1.25));
            quad(p(x, y1, m1), p(x * 0.3, y1, b1), p(x * 0.3, y2, b2), p(x, y2, m2), shade(rgb, s > 0 ? 0.95 : 0.8));
        }
        quad(p(-t * 0.3, y1, a1), p(t * 0.3, y1, a1), p(t * 0.3, y2, a2), p(-t * 0.3, y2, a2), 0xFFF4F8FF);
        quad(p(-t * 0.3, y1, b1), p(t * 0.3, y1, b1), p(t * 0.3, y2, b2), p(-t * 0.3, y2, b2), shade(rgb, 0.55));
    }

    private void grip(double y1, double y2, double a, double b, double t) {
        seg(y1, a, b, y2, a, b, t, 0x2A2730);
        for (double y = y1 + 0.03; y < y2 - 0.02; y += 0.06) seg(y, a - 0.006, b + 0.006, y + 0.022, a - 0.006, b + 0.006, t * 1.1, 0x4A4656);
    }

    private void karambit(int rgb) {
        grip(-0.14, 0.14, -0.045, 0.045, 0.025);
        double prevY = 0.14, prevA = 0.07, prevB = -0.06;
        for (int i = 1; i <= 14; i++) {
            double k = i / 14.0, y = 0.14 + Math.sin(k * 1.9) * 0.36, curve = k * k * 0.34;
            double half = 0.065 * (1 - k * k);
            seg(prevY, prevA, prevB, y, half - curve, -half - curve, 0.014, rgb);
            prevY = y;
            prevA = half - curve;
            prevB = -half - curve;
        }
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8, b = (i + 1) * Math.PI / 8;
            quad(p(0.02, -0.2 + Math.sin(a) * 0.065, Math.cos(a) * 0.065), p(0.02, -0.2 + Math.sin(b) * 0.065, Math.cos(b) * 0.065),
                    p(0.02, -0.2 + Math.sin(b) * 0.04, Math.cos(b) * 0.04), p(0.02, -0.2 + Math.sin(a) * 0.04, Math.cos(a) * 0.04), shade(rgb, 1.1));
        }
    }

    private void dagger(int rgb) {
        grip(-0.2, 0.08, -0.035, 0.035, 0.024);
        seg(-0.25, -0.05, 0.05, -0.2, -0.05, 0.05, 0.035, rgb);
        seg(0.08, -0.14, 0.14, 0.13, -0.11, 0.11, 0.035, 0xD8A83C);
        seg(0.13, -0.06, 0.06, 0.45, -0.05, 0.05, 0.016, rgb);
        seg(0.45, -0.05, 0.05, 0.66, 0, 0, 0.016, rgb);
    }

    private void cleaver(int rgb) {
        grip(-0.2, 0.1, -0.04, 0.04, 0.028);
        seg(0.1, -0.06, 0.06, 0.18, -0.19, 0.07, 0.02, rgb);
        seg(0.18, -0.19, 0.07, 0.48, -0.2, 0.07, 0.02, rgb);
        seg(0.48, -0.2, 0.07, 0.54, -0.12, 0.07, 0.02, rgb);
    }

    /** нож-бабочка: покачивается в руке, при ударе делает оборот */
    private void butterfly(int rgb, long now, float swing) {
        double open = Math.pow(Math.max(0, Math.sin(now / 700.0)), 6) * 40 + Math.sin(swing * Math.PI) * 150;
        for (int s = -1; s <= 1; s += 2) {
            turn = Math.toRadians(s * open);
            seg(-0.3, s * 0.012, s * 0.05, 0.05, s * 0.012, s * 0.05, 0.022, 0x3A3644);
            for (double y = -0.26; y < 0; y += 0.07) seg(y, s * 0.022, s * 0.04, y + 0.035, s * 0.022, s * 0.04, 0.025, rgb);
        }
        turn = 0;
        seg(0.04, -0.04, 0.04, 0.4, -0.04, 0.035, 0.013, rgb);
        seg(0.4, -0.04, 0.035, 0.56, 0.035, 0.035, 0.013, rgb);
    }

    private void bayonet(int rgb) {
        grip(-0.22, 0.08, -0.045, 0.045, 0.028);
        seg(-0.27, -0.055, 0.055, -0.22, -0.055, 0.055, 0.034, 0x8B8F99);
        seg(0.08, -0.11, 0.09, 0.12, -0.11, 0.09, 0.034, 0x8B8F99);
        seg(0.12, -0.055, 0.055, 0.46, -0.055, 0.055, 0.014, rgb);
        seg(0.46, -0.055, 0.055, 0.56, -0.02, 0.05, 0.014, rgb);
        seg(0.56, -0.02, 0.05, 0.66, 0.045, 0.045, 0.014, rgb);
        // пила на обухе
        for (double y = 0.16; y < 0.34; y += 0.045) seg(y, 0.055, 0.08, y + 0.03, 0.055, 0.056, 0.012, 0x9AA0AC);
    }

    private void stiletto(int rgb) {
        grip(-0.22, 0.06, -0.028, 0.028, 0.02);
        seg(-0.26, -0.035, 0.035, -0.22, -0.035, 0.035, 0.028, 0xC89A34);
        seg(0.06, -0.12, 0.12, 0.085, -0.12, 0.12, 0.022, 0xC89A34);
        seg(0.085, -0.035, 0.035, 0.4, -0.024, 0.024, 0.014, rgb);
        seg(0.4, -0.024, 0.024, 0.66, 0, 0, 0.012, rgb);
    }

    private void katana(int rgb) {
        grip(-0.32, 0.02, -0.032, 0.032, 0.022);
        seg(0.02, -0.085, 0.085, 0.05, -0.085, 0.085, 0.07, 0xC89A34);
        double y = 0.05, a = -0.035, b = 0.035;
        for (int i = 1; i <= 12; i++) {
            double t = i / 12.0, ny = 0.05 + t * 0.9, bend = t * t * 0.13;
            double na = -0.035 + bend, nb = i == 12 ? na : 0.035 + bend;
            seg(y, a, b, ny, na, nb, 0.01, i % 2 == 0 ? rgb : shade(rgb, 1.12) & 0xFFFFFF);
            y = ny;
            a = na;
            b = nb;
        }
    }
}
