package neron.mixin;

import neron.Tweaks;
import net.minecraft.client.render.fog.FogRenderer;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FogRenderer.class)
public class FogMixin {
    @Inject(method = "getFogColor", at = @At("RETURN"), require = 0)
    private void neron$fog(CallbackInfoReturnable<Vector4f> cir) {
        int color = Tweaks.fog();
        if (color == 0) return;
        Vector4f result = cir.getReturnValue();
        result.set(((color >> 16) & 255) / 255f, ((color >> 8) & 255) / 255f, (color & 255) / 255f, result.w);
    }
}
