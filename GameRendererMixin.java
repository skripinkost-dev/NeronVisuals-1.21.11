package neron.mixin;

import neron.Tweaks;
import net.minecraft.client.render.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Inject(method = "getBasicProjectionMatrix", at = @At("RETURN"), cancellable = true)
    private void neron$aspect(CallbackInfoReturnable<Matrix4f> cir) {
        float k = Tweaks.stretch();
        if (k != 1f) cir.setReturnValue(new Matrix4f(cir.getReturnValue()).scaleLocal(k, 1f, 1f));
    }

    @Inject(method = "tiltViewWhenHurt", at = @At("HEAD"), cancellable = true)
    private void neron$hurt(CallbackInfo ci) {
        if (Tweaks.hideHurt()) ci.cancel();
    }
}
