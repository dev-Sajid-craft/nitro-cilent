package larppvp.mixin;

import net.minecraft.class_759;
import org.lwjgl.opengl.GL11;
import larppvp.Config;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = class_759.class, remap = false)
public class FireMixin {
    private static boolean larppvp$lowered;

    @Inject(method = "method_3236()V", at = @At("HEAD"), remap = false, require = 0)
    private void larppvp$lower(CallbackInfo ci) {
        larppvp$lowered = Config.active(Config.FIRE);
        if (larppvp$lowered) {
            GL11.glPushMatrix();
            GL11.glTranslatef(0f, -0.3f, 0f);
        }
    }

    @Inject(method = "method_3236()V", at = @At("RETURN"), remap = false, require = 0)
    private void larppvp$restore(CallbackInfo ci) {
        if (larppvp$lowered) GL11.glPopMatrix();
        larppvp$lowered = false;
    }
}
