package neron;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Косметика на своём игроке и 3D-нож. */
public final class Wardrobe {
    private static final Module KNIFE = new Module("knife", "3D-нож", "Cosmetics",
            Module.choice("Вид", "Бабочка", "Керамбит", "Кинжал", "Тесак", "Штык М9", "Катана", "Стилет"), Module.color(),
            Module.slider("Размер", 50, 180, 10, 100, "%"), Module.choice("Раскраска", "Цвет", "Радуга", "Золото", "Чёрный"));
    private static final Module WINGS = new Module("wings", "Крылья", "Cosmetics", Module.color(),
            Module.slider("Размер", 50, 200, 5, 100, "%"), Module.yes("Только от 3 лица"),
            Module.slider("Взмах", 20, 300, 10, 100, "%"), Module.choice("Стиль", "Перья", "Демон", "Неон"));
    private static final Module CAPE = new Module("cape", "Плащ", "Cosmetics", Module.color(),
            Module.yes("Только от 3 лица"), Module.choice("Узор", "Цвет", "Флаг Украины"));
    private static final Module HEADWEAR = new Module("headwear", "3D-шапка", "Cosmetics",
            Module.choice("Вид", "Корона", "Рожки", "Цилиндр", "Уши кота", "Колпак ведьмы", "Наушники"));
    private static final Module SWORD = new Module("backsword", "Меч на спине", "Cosmetics", Module.color());
    private static final Module DRAGON = new Module("dragon", "Дракончик", "Cosmetics", Module.color(),
            Module.slider("Размер", 50, 200, 10, 100, "%"));
    private static final Module SHOULDER = new Module("shoulder", "Питомец на плече", "Cosmetics",
            Module.choice("Кто", "Котик", "Попугай", "Слайм"));
    private static final Module DOG = new Module("dog", "Такса", "Cosmetics",
            Module.choice("Окрас", "Чёрный", "Рыжий", "Шоколадный", "Белый", "Гепард"),
            Module.slider("Размер", 50, 250, 10, 100, "%"), Module.slider("Дистанция", 50, 300, 10, 100, "%"));
    private static final Module HALO = new Module("halo", "Нимб", "Cosmetics", Module.color(),
            Module.yes("Только от 3 лица"), Module.slider("Размер", 50, 200, 5, 100, "%"));

    private static Vec3d dogPos, last;
    private static float dogYaw;
    private static double dogStep, speed;
    private static long dogTime;

    static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(Wardrobe::render);
    }

    static void tick(MinecraftClient mc) {
        Vec3d now = new Vec3d(mc.player.getX(), mc.player.getY(), mc.player.getZ());
        speed = last == null ? 0 : Math.min(1, Math.hypot(now.x - last.x, now.z - last.z));
        last = now;
    }

    /** вызывается из миксина; true — меч не рисовать, вместо него уже есть нож */
    public static boolean knife(LivingEntity entity, ItemStack stack, ItemDisplayContext mode, MatrixStack matrices,
                                OrderedRenderCommandQueue queue) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!KNIFE.on || entity != mc.player || !stack.isIn(ItemTags.SWORDS)) return false;
        int side = mode == ItemDisplayContext.FIRST_PERSON_LEFT_HAND ? -1 : 1;
        float delta = mc.getRenderTickCounter().getTickProgress(false);
        Knife.draw(queue, matrices, KNIFE.opts[0].get(), finish(), side,
                percent(KNIFE.opts[2]), mc.player.getHandSwingProgress(delta));
        return true;
    }

    private static int finish() {
        return switch (KNIFE.opts[3].get()) {
            case "Радуга" -> java.awt.Color.HSBtoRGB(System.currentTimeMillis() % 4000 / 4000f, 0.75f, 1f) & 0xFFFFFF;
            case "Золото" -> 0xE8B530;
            case "Чёрный" -> 0x30303A;
            default -> Module.rgb(KNIFE.opts[1]) & 0xFFFFFF;
        };
    }

    private static float percent(Module.Opt o) {
        return Integer.parseInt(o.get().replace("%", "")) / 100f;
    }

    private static int color(Module m) {
        return Module.rgb(m.opts[0]) & 0xFFFFFF;
    }

    private static void render(WorldRenderContext context) {
        MinecraftClient mc = MinecraftClient.getInstance();
        var p = mc.player;
        VertexConsumerProvider out = context.consumers();
        if (p == null || out == null || p.isInvisible() || p.isSpectator()) return;
        MatrixStack matrices = context.matrices();
        Vec3d camera = context.worldState().cameraRenderState.pos;
        float delta = mc.getRenderTickCounter().getTickProgress(false);
        Vec3d me = p.getLerpedPos(delta);
        float yaw = MathHelper.lerpAngleDegrees(delta, p.lastBodyYaw, p.bodyYaw);
        boolean first = mc.options.getPerspective().isFirstPerson();
        double shoulders = p.isSneaking() ? 1.15 : 1.4;
        boolean upright = !p.isSwimming() && !p.isGliding() && !p.isSleeping();
        long now = System.currentTimeMillis();

        matrices.push();
        matrices.translate(-camera.x, -camera.y, -camera.z);
        Shapes model = new Shapes(out, matrices);
        model.at(me, yaw);
        if (upright && !first) {
            if (HEADWEAR.on) model.headwear(HEADWEAR.opts[0].get(), p.getHeight() + (p.isSneaking() ? -0.02 : 0.06));
            if (SWORD.on) model.backSword(shoulders, color(SWORD));
            if (SHOULDER.on) model.shoulder(SHOULDER.opts[0].get(), shoulders + 0.02, now);
        }
        if (WINGS.on && upright && !(WINGS.opts[2].yes() && first)) {
            double beat = Math.sin(now * percent(WINGS.opts[3]) / (p.isOnGround() ? 500.0 : 120.0));
            model.wings(shoulders, beat, color(WINGS), percent(WINGS.opts[1]), WINGS.opts[4].get());
        }
        if (CAPE.on && upright && !(CAPE.opts[1].yes() && first)) {
            model.cape(shoulders, speed, now, color(CAPE), CAPE.opts[2].get().equals("Флаг Украины"));
        }
        if (HALO.on && !(HALO.opts[1].yes() && first)) {
            double y = me.y + p.getHeight() + 0.3 + Math.sin(now / 300.0) * 0.04, k = percent(HALO.opts[2]);
            Glow glow = new Glow(out, matrices, context.gameRenderer().getCamera(), 1f);
            glow.ring(new Vec3d(me.x, y, me.z), 0.29 * k, 0.07 * k, color(HALO), 255);
        }
        if (DRAGON.on && !first) {
            double turn = now / 900.0;
            matrices.push();
            matrices.translate(me.x + Math.cos(turn) * 1.1, me.y + 1.7 + Math.sin(now / 400.0) * 0.15, me.z + Math.sin(turn) * 1.1);
            float s = percent(DRAGON.opts[1]);
            matrices.scale(s, s, s);
            // летит по кругу носом вперёд
            model.at(Vec3d.ZERO, (float) Math.toDegrees(turn));
            model.dragon(now, color(DRAGON));
            matrices.pop();
        }
        if (DOG.on) dog(matrices, model, me, yaw, now);
        else dogPos = null;
        matrices.pop();
    }

    /** такса бежит за игроком и останавливается чуть сбоку */
    private static void dog(MatrixStack matrices, Shapes model, Vec3d me, float yaw, long now) {
        double a = Math.toRadians(yaw);
        double far = 0.9 * percent(DOG.opts[2]);
        Vec3d home = me.add((Math.sin(a) + Math.cos(a)) * far, 0, (Math.sin(a) - Math.cos(a)) * far);
        if (dogPos == null || dogPos.distanceTo(me) > 12) {
            dogPos = home;
            dogYaw = yaw;
        }
        double passed = Math.min(0.1, (now - dogTime) / 1000.0);
        dogTime = now;
        Vec3d to = home.subtract(dogPos);
        double flat = Math.hypot(to.x, to.z), move = flat * Math.min(1, passed * 4);
        if (flat > 0.15) {
            float want = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
            dogYaw = MathHelper.lerpAngleDegrees((float) Math.min(1, passed * 10), dogYaw, want);
        }
        dogPos = dogPos.add(to.multiply(Math.min(1, passed * 4)));
        double walk = Math.min(1, move / Math.max(0.001, passed) / 1.5);
        dogStep += move * 12;
        float scale = percent(DOG.opts[1]);
        int body = switch (DOG.opts[0].get()) {
            case "Рыжий" -> 0xA8561F;
            case "Шоколадный" -> 0x54301D;
            case "Белый" -> 0xE8E2D8;
            case "Гепард" -> 0xE0A83C;
            default -> 0x221C1A;
        };
        matrices.push();
        matrices.translate(dogPos.x, dogPos.y, dogPos.z);
        matrices.scale(scale, scale, scale);
        model.at(Vec3d.ZERO, dogYaw);
        model.dog(dogStep, walk, now, body);
        if (DOG.opts[0].get().equals("Гепард")) model.spots();
        matrices.pop();
    }
}
