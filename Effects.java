package neron;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Всё, что рисуется в мире. */
final class Effects {
    // порядок первых настроек совпадает с версией 1.21.4, чтобы читался старый конфиг
    static final Module KILL = new Module("kill", "Kill Effect", "Visuals",
            Module.choice("Анимация", "Рассыпание", "Души", "Молния", "Осколки", "Воронка", "Фейерверк", "Заморозка",
                    "Бабочки", "Бездна", "Луч", "Шахед", "ПотужноЛіт", "Сакура", "Спектр", "ТЦК Бусик"),
            Module.color(), Module.choice("Скорость", "1.0x", "1.5x", "2.0x", "0.5x"),
            Module.yes("Игроки"), Module.yes("Мобы"), Module.yes("Звук"),
            Module.slider("Длительность", 800, 4000, 200, 1800, " мс"),
            Module.choice("Звук убийства", "Стандартный", "Клип"),
            Module.slider("Громкость", 0, 100, 5, 80, "%"),
            Module.slider("Размер", 50, 200, 10, 100, "%"));
    static final Module JUMP = new Module("jump", "Jump Circles", "Visuals", Module.color(),
            Module.choice("Радиус", "Средний", "Большой", "Маленький"),
            Module.slider("Длительность", 300, 2000, 100, 900, " мс"),
            Module.slider("Толщина", 30, 300, 10, 100, "%"));
    static final Module TRAILS = new Module("trails", "Trails", "Visuals", Module.color(),
            Module.choice("Высота", "Ноги", "Пояс"),
            Module.slider("Длина", 200, 2000, 100, 600, " мс"),
            Module.slider("Ширина", 10, 150, 5, 50, "%"),
            Module.slider("Прозрачность", 10, 100, 5, 65, "%"));
    static final Module HAT = new Module("hat", "China Hat", "Visuals", Module.color(),
            Module.yes("Только от 3 лица"),
            Module.slider("Ширина", 50, 180, 5, 100, "%"),
            Module.slider("Высота", 30, 200, 10, 100, "%"));
    static final Module RING = new Module("ring", "Target ESP", "Visuals", Module.color(),
            Module.choice("Стиль", "Кристаллы", "Кольцо", "Звёзды"),
            Module.slider("Размер", 40, 220, 10, 100, "%"),
            Module.slider("Скорость", 20, 300, 10, 100, "%"),
            Module.slider("Количество", 3, 16, 1, 6, ""),
            Module.slider("Радиус", 40, 180, 5, 85, "%"));

    private static final class Kill {
        final Vec3d pos;
        final double height;
        final String type;
        final long start = System.currentTimeMillis();
        boolean boomed;
        // куда смотрел игрок в момент убийства: по этому строится полёт
        Vec3d ahead = new Vec3d(0, 0, 1);

        Kill(LivingEntity e, String type) {
            pos = new Vec3d(e.getX(), e.getY(), e.getZ());
            height = e.getHeight();
            this.type = type;
        }
    }

    private static final Map<LivingEntity, Long> ATTACKED = new HashMap<>();
    private static final List<Kill> KILLS = new ArrayList<>();
    private static final List<double[]> RINGS = new ArrayList<>();
    private static final List<double[]> TRAIL = new ArrayList<>();
    private static Object lastWorld;
    private static LivingEntity target;
    private static long targetTime;
    private static boolean wasOnGround;

    static void register() {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            // только клиентский мир: в одиночной игре событие приходит и с сервера
            if (world == MinecraftClient.getInstance().world && entity instanceof LivingEntity living) {
                ATTACKED.put(living, System.currentTimeMillis());
                target = living;
                targetTime = System.currentTimeMillis();
            }
            return ActionResult.PASS;
        });
        WorldRenderEvents.AFTER_ENTITIES.register(Effects::render);
    }

    /** последний, кого ударили, пока он жив и бой не закончился */
    static LivingEntity target() {
        boolean fresh = target != null && !target.isRemoved() && !target.isDead()
                && System.currentTimeMillis() - targetTime < 4000;
        return fresh ? target : null;
    }

    static void tick(MinecraftClient mc) {
        if (lastWorld != mc.world) {
            lastWorld = mc.world;
            ATTACKED.clear();
            KILLS.clear();
            RINGS.clear();
            TRAIL.clear();
            target = null;
        }
        var p = mc.player;
        if (JUMP.on && wasOnGround && !p.isOnGround() && p.getVelocity().y > 0) {
            RINGS.add(new double[]{p.getX(), p.getY() + 0.03, p.getZ(), System.currentTimeMillis()});
        }
        wasOnGround = p.isOnGround();

        var it = ATTACKED.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            LivingEntity e = entry.getKey();
            if (e.isDead()) {
                it.remove();
                boolean wanted = e instanceof PlayerEntity ? KILL.opts[3].yes() : KILL.opts[4].yes();
                if (KILL.on && wanted) add(mc, e);
            } else if (System.currentTimeMillis() - entry.getValue() > 6000 || e.isRemoved()) {
                it.remove();
            }
        }
        KILLS.removeIf(k -> !KILL.on || System.currentTimeMillis() - k.start > life(k.type));
    }

    private static void add(MinecraftClient mc, LivingEntity e) {
        String type = KILL.opts[0].get();
        Kill kill = new Kill(e, type);
        double yaw = Math.toRadians(mc.player.getYaw());
        kill.ahead = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
        KILLS.add(kill);
        if (type.equals("Шахед")) {
            own(mc, "shahed");
        } else if (type.equals("ТЦК Бусик")) {
            play(mc, SoundEvents.ENTITY_MINECART_RIDING, 1.2f);
        } else if (KILL.opts[7].get().equals("Клип")) {
            own(mc, "clip4");
        } else if (!type.equals("ПотужноЛіт")) {
            play(mc, switch (type) {
                case "Молния" -> SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER;
                case "Фейерверк" -> SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST;
                case "Осколки", "Заморозка" -> SoundEvents.BLOCK_GLASS_BREAK;
                default -> SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP;
            }, 1f);
        }
    }

    private static void own(MinecraftClient mc, String name) {
        play(mc, SoundEvent.of(Identifier.of("neronvisuals", name)), 1f);
    }

    private static void play(MinecraftClient mc, SoundEvent sound, float pitch) {
        float volume = Integer.parseInt(KILL.opts[8].get().replace("%", "")) / 100f;
        if (KILL.opts[5].yes() && volume > 0) mc.getSoundManager().play(PositionedSoundInstance.ui(sound, pitch, volume));
    }

    /** сколько миллисекунд живёт эффект */
    private static double life(String type) {
        // Шахед идёт под свой звук, поэтому его длина не меняется
        if (type.equals("Шахед")) return 7100;
        double speed = Double.parseDouble(KILL.opts[2].get().replace("x", ""));
        if (type.equals("ПотужноЛіт")) return 3500 / speed;
        if (type.equals("ТЦК Бусик")) return 5000 / speed;
        return number(KILL.opts[6]) / speed;
    }

    private static double number(Module.Opt o) {
        return Double.parseDouble(o.get().replaceAll("[^0-9]", ""));
    }

    private static void render(WorldRenderContext context) {
        MinecraftClient mc = MinecraftClient.getInstance();
        var p = mc.player;
        VertexConsumerProvider out = context.consumers();
        if (p == null || out == null) return;
        MatrixStack matrices = context.matrices();
        Vec3d camera = context.worldState().cameraRenderState.pos;
        float delta = mc.getRenderTickCounter().getTickProgress(false);
        Vec3d me = p.getLerpedPos(delta);
        boolean first = mc.options.getPerspective().isFirstPerson();
        long now = System.currentTimeMillis();

        matrices.push();
        matrices.translate(-camera.x, -camera.y, -camera.z);
        Glow glow = new Glow(out, matrices, context.gameRenderer().getCamera(), 1f);

        rings(glow, now);
        trails(out, matrices, me, now);
        if (HAT.on && !(HAT.opts[1].yes() && first)) hat(out, matrices, me, p.getHeight());
        if (RING.on && target != null && !target.isRemoved() && !target.isDead() && now - targetTime < 3000) {
            ring(glow, delta, now);
        }
        for (Kill k : KILLS) {
            double t = Math.min(1, (now - k.start) / life(k.type));
            double size = number(KILL.opts[9]) / 100;
            int color = Module.rgb(KILL.opts[1]) & 0xFFFFFF;
            burst(glow, k, now, color, size);
            switch (k.type) {
                case "Шахед", "ПотужноЛіт" -> flight(mc, glow, out, matrices, k, t, size);
                case "ТЦК Бусик" -> bus(glow, out, matrices, k, t, size, color);
                case "Сакура" -> glow.sakura(k.pos, t, k.start);
                case "Спектр" -> glow.spectre(k.pos, k.height, t, color);
                default -> glow.kill(k.type, k.pos, k.height, t, color, k.start);
            }
        }
        matrices.pop();
    }

    /** вспышка, ударная волна и столб света в начале любого эффекта, кроме прилётов */
    private static void burst(Glow glow, Kill kill, long now, int color, double size) {
        double t = (now - kill.start) / 700.0;
        if (t >= 1 || kill.type.equals("Шахед") || kill.type.equals("ПотужноЛіт")) return;
        double fade = 1 - t, grow = 1 - fade * fade * fade;
        Vec3d mid = kill.pos.add(0, kill.height * 0.5, 0);
        glow.orb(mid, (0.4 + grow * 1.6) * size, color, 200 * fade * fade);
        glow.orb(mid, (0.2 + grow * 0.6) * size, 0xFFFFFF, 230 * fade * fade);
        glow.ring(kill.pos.add(0, 0.05, 0), grow * 3 * size, 0.18, color, 255 * fade);
        for (int i = 0; i < 12; i++) glow.orb(kill.pos.add(0, i * 0.45 * grow, 0), 0.32 * fade * size, color, 170 * fade);
        for (int i = 0; i < 24; i++) {
            double a = i * 2.4, up = (i % 7) / 6.0;
            Vec3d at = mid.add(Math.cos(a) * grow * 2.2 * size, (up - 0.3) * grow * 2 - t * t, Math.sin(a) * grow * 2.2 * size);
            glow.star(at, 0.13 * fade * size, a + t * 9, color, 255 * fade);
        }
    }

    /** ставит модель в точку pos носом по направлению dir */
    private static Shapes place(VertexConsumerProvider out, MatrixStack matrices, Vec3d pos, Vec3d dir, double size) {
        matrices.push();
        matrices.translate(pos.x, pos.y, pos.z);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotation((float) Math.atan2(dir.x, dir.z)));
        matrices.multiply(RotationAxis.POSITIVE_X.rotation((float) Math.atan2(-dir.y, Math.hypot(dir.x, dir.z))));
        matrices.scale((float) size, (float) size, (float) size);
        Shapes model = new Shapes(out, matrices);
        model.at(Vec3d.ZERO, 0);
        return model;
    }

    private static void flight(MinecraftClient mc, Glow glow, VertexConsumerProvider out, MatrixStack matrices,
                               Kill kill, double t, double size) {
        boolean shahed = kill.type.equals("Шахед");
        Vec3d hit = kill.pos.add(0, 0.4, 0);
        // у Шахеда удар на 5,45 секунде звука
        double impact = shahed ? 5450.0 / 7100 : 0.55;
        if (t < impact) {
            double k = t / impact;
            // дуга за целью: сначала сбоку и далеко впереди, потом пике в цель
            Vec3d side = new Vec3d(-kill.ahead.z, 0, kill.ahead.x);
            Vec3d start = hit.add(kill.ahead.multiply(13)).add(side.multiply(16)).add(0, 8, 0);
            Vec3d bend = hit.add(kill.ahead.multiply(11)).add(side.multiply(-9)).add(0, 9, 0);
            double q = k * (0.75 + 0.25 * k);
            Vec3d pos = start.multiply((1 - q) * (1 - q)).add(bend.multiply(2 * (1 - q) * q)).add(hit.multiply(q * q));
            Vec3d dir = bend.subtract(start).multiply(1 - q).add(hit.subtract(bend).multiply(q)).normalize();
            Shapes model = place(out, matrices, pos, dir, size * (shahed ? 1.9 : 1.6));
            if (shahed) model.drone();
            else model.potuzhno(System.currentTimeMillis());
            matrices.pop();
            if (shahed) {
                glow.orb(pos.subtract(dir.multiply(2.0 * size)), 0.3 * size, 0xFFA030, 180);
                for (int i = 1; i <= 16; i++) {
                    glow.orb(pos.subtract(dir.multiply((2 + i * 0.55) * size)), (0.18 + i * 0.025) * size, 0xB9B9B9, 110 * (1 - i / 17.0));
                }
            } else {
                // сине-жёлтый шлейф
                for (int i = 1; i <= 14; i++) {
                    glow.orb(pos.subtract(dir.multiply(i * 0.45)), 0.42 * size * (1 - i / 16.0),
                            i % 2 == 0 ? 0x0057B7 : 0xFFD700, 220 * (1 - i / 15.0));
                }
            }
            return;
        }
        double k = Math.min(1, (t - impact) / (1 - impact));
        if (!kill.boomed) {
            kill.boomed = true;
            // у Шахеда взрыв уже есть в самом звуке
            if (!shahed) play(mc, SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 0.5f);
        }
        Random r = new Random(kill.start);
        double grow = 1 - Math.pow(1 - k, 3), heat = 255 * Math.max(0, 1 - k * 1.8);
        int outer = shahed ? 0xFF7A18 : 0x0057B7, inner = shahed ? 0xFFE28A : 0xFFD700;
        glow.orb(hit.add(0, grow, 0), (0.5 + grow * 3) * size, outer, heat);
        glow.orb(hit.add(0, grow * 0.7, 0), (0.3 + grow * 1.6) * size, inner, heat);
        glow.ring(hit.subtract(0, 0.35, 0), grow * 5 * size, 0.4, inner, heat);
        for (int i = 0; i < 45; i++) {
            Vec3d dir = new Vec3d(r.nextGaussian(), Math.abs(r.nextGaussian()), r.nextGaussian()).normalize();
            Vec3d pos = hit.add(dir.multiply(grow * (1.5 + r.nextDouble() * 3) * size)).add(0, -k * k * 3, 0);
            glow.orb(pos, 0.14 * (1 - k), i % 2 == 0 ? outer : inner, 255 * (1 - k));
        }
        Shapes smoke = new Shapes(out, matrices);
        for (int i = 0; i < 24; i++) {
            Vec3d pos = hit.add(r.nextGaussian() * 0.8 * grow, r.nextDouble() * 3.5 * grow + k, r.nextGaussian() * 0.8 * grow);
            smoke.smoke(pos, glow.right, glow.up, (0.3 + r.nextDouble() * 0.6 * grow) * size, (int) (170 * (1 - k)));
        }
    }

    /** подъезжает, открывает дверь, забирает «душу», уезжает и растворяется */
    private static void bus(Glow glow, VertexConsumerProvider out, MatrixStack matrices, Kill kill, double t,
                            double size, int color) {
        double arrive = Math.min(1, t / 0.35), leave = Math.max(0, (t - 0.72) / 0.28);
        double z = -10 * Math.pow(1 - arrive, 3) + 12 * leave * leave;
        double door = Math.max(0, Math.min(1, Math.min((t - 0.35) / 0.1, (0.72 - t) / 0.08)));
        // дверь справа, поэтому бусик стоит левее цели
        Vec3d pos = kill.pos.add(1.7 * size, 0, z);
        Shapes model = place(out, matrices, pos, new Vec3d(0, 0, 1), size);
        model.at(Vec3d.ZERO, 0);
        model.bus(color, door, z * 3);
        matrices.pop();

        Vec3d inside = pos.add(0, 1.1 * size, -0.2 * size);
        for (int i = -1; i <= 1; i += 2) {
            glow.orb(pos.add(i * 0.49 * size, 0.77 * size, 1.6 * size), 0.28 * size, 0xFFF3B0, 190 * (1 - leave));
        }
        if (t > 0.42 && t < 0.66) {
            double k = (t - 0.42) / 0.24;
            Vec3d from = kill.pos.add(0, kill.height * 0.7, 0);
            for (int i = 0; i < 9; i++) {
                double s = Math.max(0, k - i * 0.05);
                Vec3d soul = from.lerp(inside, s).add(0, Math.sin(s * Math.PI) * 0.8, 0);
                glow.orb(soul, (0.3 - i * 0.028) * size, 0xBFE8FF, 240 - i * 24);
            }
        }
        if (leave > 0) {
            for (int i = 0; i < 16; i++) {
                double a = i * 2.4, up = (leave * 2 + i * 0.13) % 1;
                glow.star(pos.add(Math.cos(a) * 0.9, 0.2 + up * 2, -1.6 * size - up * 1.5), 0.16 * size * (1 - up),
                        a + t * 8, color, 230 * leave);
            }
        }
    }

    private static void rings(Glow glow, long now) {
        double duration = number(JUMP.opts[2]);
        RINGS.removeIf(r -> !JUMP.on || now - r[3] > duration);
        for (double[] r : RINGS) {
            double t = Math.min(1, (now - r[3]) / duration);
            double max = switch (JUMP.opts[1].get()) { case "Большой" -> 2.2; case "Маленький" -> 0.9; default -> 1.5; };
            double radius = 0.2 + max * Math.sin(t * Math.PI / 2);
            glow.ring(new Vec3d(r[0], r[1] + 0.01, r[2]), radius, 0.14 * number(JUMP.opts[3]) / 100,
                    Module.rgb(JUMP.opts[0]) & 0xFFFFFF, 230 * (1 - t));
        }
    }

    private static void trails(VertexConsumerProvider out, MatrixStack matrices, Vec3d me, long now) {
        double length = number(TRAILS.opts[2]);
        if (TRAILS.on) {
            double[] last = TRAIL.isEmpty() ? null : TRAIL.get(TRAIL.size() - 1);
            if (last == null || Math.hypot(me.x - last[0], me.z - last[2]) > 0.04) {
                TRAIL.add(new double[]{me.x, me.y, me.z, now});
            }
        }
        TRAIL.removeIf(q -> !TRAILS.on || now - q[3] > length);
        double base = TRAILS.opts[1].get().equals("Пояс") ? 0.7 : 0.05;
        double width = number(TRAILS.opts[3]) / 100;
        for (int i = 1; i < TRAIL.size(); i++) {
            double[] a = TRAIL.get(i - 1), b = TRAIL.get(i);
            if (b[3] - a[3] > 150) continue;
            int alpha = (int) (2.55 * number(TRAILS.opts[4]) * (1 - (now - b[3]) / length));
            int c = Math.max(0, alpha) << 24 | Module.rgb(TRAILS.opts[0]) & 0xFFFFFF;
            quad(out, matrices, c, c,
                    new Vec3d(a[0], a[1] + base, a[2]), new Vec3d(b[0], b[1] + base, b[2]),
                    new Vec3d(b[0], b[1] + base + width, b[2]), new Vec3d(a[0], a[1] + base + width, a[2]));
        }
    }

    private static void hat(VertexConsumerProvider out, MatrixStack matrices, Vec3d me, double height) {
        double top = me.y + height + 0.3, rim = top - 0.28 * number(HAT.opts[3]) / 100;
        double wide = 0.6 * number(HAT.opts[2]) / 100;
        int c = Module.rgb(HAT.opts[0]) & 0xFFFFFF;
        Vec3d tip = new Vec3d(me.x, top, me.z);
        for (int i = 0; i < 48; i++) {
            double a = i * Math.PI / 24, b = (i + 1) * Math.PI / 24;
            Vec3d p1 = new Vec3d(me.x + Math.cos(a) * wide, rim, me.z + Math.sin(a) * wide);
            Vec3d p2 = new Vec3d(me.x + Math.cos(b) * wide, rim, me.z + Math.sin(b) * wide);
            quad(out, matrices, 0xC0000000 | c, 0x70000000 | c, tip, tip, p2, p1);
        }
    }

    private static void ring(Glow glow, float delta, long now) {
        Vec3d at = target.getLerpedPos(delta);
        double height = target.getHeight();
        int c = Module.rgb(RING.opts[0]) & 0xFFFFFF;
        double turn = now / 350.0 * number(RING.opts[3]) / 100;
        double esp = number(RING.opts[2]) / 100, radius = number(RING.opts[5]) / 100;
        int count = (int) number(RING.opts[4]);
        switch (RING.opts[1].get()) {
            case "Кольцо" -> glow.ring(at.add(0, (Math.sin(turn) + 1) / 2 * height, 0), radius, 0.08 * esp, c, 255);
            case "Звёзды" -> {
                for (int i = 0; i < count * 2; i++) {
                    double a = turn * 0.5 + i * Math.PI / count;
                    double y = height * ((i * 0.31 + turn * 0.08) % 1);
                    glow.star(at.add(Math.cos(a) * radius, y, Math.sin(a) * radius), 0.22 * esp, turn * 2 + i, c, 230);
                }
            }
            default -> {
                for (int i = 0; i < count; i++) {
                    double a = turn * 0.7 + i * Math.PI * 2 / count;
                    double y = height * (i % 3 + 1) / 4 + Math.sin(turn + i) * 0.15;
                    Vec3d pos = at.add(Math.cos(a) * radius, y, Math.sin(a) * radius);
                    glow.crystal(pos, 0.14 * esp, turn * 3 + i, c, 240);
                    glow.orb(pos, 0.35 * esp, c, 80);
                }
            }
        }
    }

    // первые две точки получают цвет c1, последние две — c2
    private static void quad(VertexConsumerProvider out, MatrixStack m, int c1, int c2, Vec3d a, Vec3d b, Vec3d c, Vec3d d) {
        VertexConsumer buffer = out.getBuffer(RenderLayers.debugQuads());
        var matrix = m.peek().getPositionMatrix();
        buffer.vertex(matrix, (float) a.x, (float) a.y, (float) a.z).color(c1);
        buffer.vertex(matrix, (float) b.x, (float) b.y, (float) b.z).color(c1);
        buffer.vertex(matrix, (float) c.x, (float) c.y, (float) c.z).color(c2);
        buffer.vertex(matrix, (float) d.x, (float) d.y, (float) d.z).color(c2);
    }
}
