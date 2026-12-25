package neron.mixin;

import neron.Tweaks;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Arm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public class ArmMixin {
    @Inject(method = "renderArmHoldingItem", at = @At("HEAD"), cancellable = true, require = 0)
    private void neron$arm(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, float equip, float swing,
                           Arm arm, CallbackInfo ci) {
        if (Tweaks.arm(matrices, queue, equip, swing, arm == Arm.LEFT)) ci.cancel();
    }
}
