package neron.mixin;

import neron.Tweaks;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.ItemEntityRenderer;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntityRenderer.class)
public class ItemEntityMixin {
    private static final String RENDER = "render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;"
            + "Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;"
            + "Lnet/minecraft/client/render/state/CameraRenderState;)V";

    @Inject(method = RENDER, at = @At("HEAD"))
    private void neron$flat(ItemEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue,
                            CameraRenderState camera, CallbackInfo ci) {
        matrices.push();
        if (!Tweaks.flatItems()) return;
        // возраст 0 — предмет не крутится и не подпрыгивает; у каждого свой поворот
        float turn = state.uniqueOffset;
        state.age = 0;
        state.uniqueOffset = 0;
        matrices.translate(0f, 0.12f, 0f);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotation(turn));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90));
        matrices.translate(0f, -0.2f, 0f);
    }

    @Inject(method = RENDER, at = @At("RETURN"))
    private void neron$flatEnd(ItemEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue,
                               CameraRenderState camera, CallbackInfo ci) {
        matrices.pop();
    }
}
