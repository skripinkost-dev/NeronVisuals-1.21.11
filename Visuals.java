package neron;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Частицы, эффект удара, хитбоксы, подсветка блока и траектория жемчуга. */
final class Visuals {
    private static final Module AMBIENT = new Module("ambient", "Частицы", "Visuals",
            Module.choice("Тип", "Шары", "Звёзды", "Кристаллы", "Снег"),
            Module.slider("Количество", 10, 200, 10, 60, ""), Module.color(),
            Module.slider("Размер", 30, 300, 10, 100, "%"));
    private static final Module HITFX = new Module("hitfx", "Эффект удара", "Visuals", Module.color(),
            Module.choice("Тип", "Звёзды", "Искры", "Кольцо"), Module.slider("Количество", 4, 40, 2, 14, ""));
    private static final Module BOXES = new Module("boxes", "Хитбоксы", "Visuals", Module.color(),
            Module.choice("Кто", "Все", "Игроки", "Мобы"), Module.slider("Дальность", 8, 64, 4, 32, " бл."));
    private static final Module BLOCK = new Module("block", "Подсветка блока", "Visuals", Module.color(),
            Module.slider("Заливка", 0, 60, 5, 20, "%"));
    private static final Module PEARL = new Module("pearl", "Траектория жемчуга", "Visuals", Module.color());

    private static final List<double[]> HITS = new ArrayList<>();

    static void register() {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (HITFX.on && world == MinecraftClient.getInstance().world && entity instanceof LivingEntity) {
                HITS.add(new double[]{entity.getX(), entity.getY() + entity.getHeight() * 0.6, entity.getZ(),
                        System.currentTimeMillis()});
            }
            return ActionResult.PASS;
        });
        WorldRenderEvents.AFTER_ENTITIES.register(Visuals::render);
    }

    private static int color(Module.Opt o) {
        return Module.rgb(o) & 0xFFFFFF;
    }

    private static double number(Module.Opt o) {
        return Double.parseDouble(o.get().replaceAll("[^0-9]", ""));
    }

    private static void render(WorldRenderContext context) {
        MinecraftClient mc = MinecraftClient.getInstance();
        var p = mc.player;
        VertexConsumerProvider out = context.consumers();
        if (p == null || mc.world == null || out == null) return;
        MatrixStack matrices = context.matrices();
        Vec3d camera = context.worldState().cameraRenderState.pos;
        float delta = mc.getRenderTickCounter().getTickProgress(false);
        long now = System.currentTimeMillis();

        matrices.push();
        matrices.translate(-camera.x, -camera.y, -camera.z);
        Glow glow = new Glow(out, matrices, context.gameRenderer().getCamera(), 1f);
        if (AMBIENT.on) ambient(glow, p.getLerpedPos(delta), now);
        hits(glow, now);
        if (BOXES.on) boxes(mc, out, matrices, delta);
        if (BLOCK.on) block(mc, out, matrices);
        if (PEARL.on && p.getMainHandStack().isOf(Items.ENDER_PEARL)) pearl(mc, glow, out, matrices, delta);
        matrices.pop();
    }

    /** частицы висят вокруг игрока и повторяются по кубу, поэтому не «прилипают» к камере */
    private static void ambient(Glow glow, Vec3d me, long now) {
        int count = (int) number(AMBIENT.opts[1]);
        double size = number(AMBIENT.opts[3]) / 100, t = now / 1000.0;
        String type = AMBIENT.opts[0].get();
        Random r = new Random(7);
        int c = type.equals("Снег") ? 0xFFFFFF : color(AMBIENT.opts[2]);
        for (int i = 0; i < count; i++) {
            double fall = type.equals("Снег") ? 0.9 : 0.15;
            double x = me.x + wrap(r.nextDouble() * 24 + Math.sin(t * 0.3 + i) - me.x, 24);
            double z = me.z + wrap(r.nextDouble() * 24 + Math.cos(t * 0.3 + i) - me.z, 24);
            double y = me.y + 1 + wrap(r.nextDouble() * 10 - t * fall - me.y, 10);
            Vec3d pos = new Vec3d(x, y, z);
            switch (type) {
                case "Звёзды" -> glow.star(pos, 0.12 * size, t + i, c, 220);
                case "Кристаллы" -> glow.crystal(pos, 0.08 * size, t * 2 + i, c, 220);
                case "Снег" -> glow.orb(pos, 0.05 * size, c, 210);
                default -> glow.orb(pos, 0.11 * size, c, 180);
            }
        }
    }

    private static double wrap(double v, double span) {
        return ((v % span) + span) % span - span / 2;
    }

    private static void hits(Glow glow, long now) {
        HITS.removeIf(h -> !HITFX.on || now - h[3] > 600);
        int c = color(HITFX.opts[0]);
        int count = (int) number(HITFX.opts[2]);
        for (double[] h : HITS) {
            double t = Math.min(1, (now - h[3]) / 600.0), grow = 1 - Math.pow(1 - t, 3);
            Vec3d at = new Vec3d(h[0], h[1], h[2]);
            if (HITFX.opts[1].get().equals("Кольцо")) {
                glow.ring(at, 0.3 + grow * 1.4, 0.12, c, 255 * (1 - t));
                continue;
            }
            Random r = new Random((long) h[3]);
            for (int i = 0; i < count; i++) {
                Vec3d dir = new Vec3d(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize();
                Vec3d pos = at.add(dir.multiply(grow * 1.3)).add(0, -t * t * 0.8, 0);
                if (HITFX.opts[1].get().equals("Искры")) glow.orb(pos, 0.09 * (1 - t), c, 255 * (1 - t));
                else glow.star(pos, 0.17 * (1 - t * 0.6), t * 8 + i, c, 255 * (1 - t));
            }
        }
    }

    private static void boxes(MinecraftClient mc, VertexConsumerProvider out, MatrixStack matrices, float delta) {
        double range = number(BOXES.opts[2]);
        int c = 0xE0000000 | color(BOXES.opts[0]);
        String who = BOXES.opts[1].get();
        for (Entity e : mc.world.getEntities()) {
            if (e == mc.player || !(e instanceof LivingEntity) || e.isInvisible() || e.distanceTo(mc.player) > range) continue;
            if (who.equals("Игроки") && !(e instanceof PlayerEntity)) continue;
            if (who.equals("Мобы") && e instanceof PlayerEntity) continue;
            // сдвиг на разницу между плавной и тиковой позицией, чтобы рамка не дёргалась
            Vec3d shift = e.getLerpedPos(delta).subtract(e.getX(), e.getY(), e.getZ());
            edges(out, matrices, e.getBoundingBox().offset(shift), 0.012, c);
        }
    }

    private static void block(MinecraftClient mc, VertexConsumerProvider out, MatrixStack matrices) {
        if (!(mc.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        BlockPos pos = hit.getBlockPos();
        var shape = mc.world.getBlockState(pos).getOutlineShape(mc.world, pos);
        if (shape.isEmpty()) return;
        Box box = shape.getBoundingBox().offset(pos.getX(), pos.getY(), pos.getZ()).expand(0.004);
        int c = color(BLOCK.opts[0]);
        int alpha = (int) (number(BLOCK.opts[1]) * 2.55);
        if (alpha > 0) faces(out, matrices, box, alpha << 24 | c);
        edges(out, matrices, box, 0.01, 0xFF000000 | c);
    }

    private static void pearl(MinecraftClient mc, Glow glow, VertexConsumerProvider out, MatrixStack matrices, float delta) {
        Vec3d speed = mc.player.getRotationVec(delta).multiply(1.5);
        Vec3d pos = mc.player.getCameraPosVec(delta).add(0, -0.1, 0);
        int c = color(PEARL.opts[0]);
        for (int i = 0; i < 100; i++) {
            Vec3d next = pos.add(speed);
            speed = speed.multiply(0.99).add(0, -0.03, 0);
            if (!mc.world.getBlockState(BlockPos.ofFloored(next)).isAir()) {
                glow.ring(next, 0.45, 0.09, c, 255);
                glow.orb(next, 0.3, c, 160);
                return;
            }
            // начало не рисуем, чтобы линия не закрывала прицел
            if (i > 0) {
                Box dot = new Box(next, next).expand(0.035);
                faces(out, matrices, dot, 0xFF000000 | c);
            }
            pos = next;
        }
    }

    /** двенадцать рёбер коробки тонкими брусками */
    private static void edges(VertexConsumerProvider out, MatrixStack m, Box b, double w, int color) {
        for (double y : new double[]{b.minY, b.maxY}) {
            for (double z : new double[]{b.minZ, b.maxZ}) faces(out, m, new Box(b.minX, y - w, z - w, b.maxX, y + w, z + w), color);
            for (double x : new double[]{b.minX, b.maxX}) faces(out, m, new Box(x - w, y - w, b.minZ, x + w, y + w, b.maxZ), color);
        }
        for (double x : new double[]{b.minX, b.maxX}) {
            for (double z : new double[]{b.minZ, b.maxZ}) faces(out, m, new Box(x - w, b.minY, z - w, x + w, b.maxY, z + w), color);
        }
    }

    private static void faces(VertexConsumerProvider out, MatrixStack m, Box b, int color) {
        VertexConsumer buf = out.getBuffer(RenderLayers.debugQuads());
        var matrix = m.peek().getPositionMatrix();
        float x = (float) b.minX, y = (float) b.minY, z = (float) b.minZ;
        float X = (float) b.maxX, Y = (float) b.maxY, Z = (float) b.maxZ;
        float[][] v = {
                {x, y, z}, {X, y, z}, {X, y, Z}, {x, y, Z}, {x, Y, z}, {X, Y, z}, {X, Y, Z}, {x, Y, Z},
                {x, y, z}, {X, y, z}, {X, Y, z}, {x, Y, z}, {x, y, Z}, {X, y, Z}, {X, Y, Z}, {x, Y, Z},
                {x, y, z}, {x, y, Z}, {x, Y, Z}, {x, Y, z}, {X, y, z}, {X, y, Z}, {X, Y, Z}, {X, Y, z}};
        for (float[] p : v) buf.vertex(matrix, p[0], p[1], p[2]).color(color);
    }
}
