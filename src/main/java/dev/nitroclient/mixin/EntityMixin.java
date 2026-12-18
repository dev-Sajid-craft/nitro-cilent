package dev.nitroclient.mixin;

import dev.nitroclient.core.ModuleManager;
import dev.nitroclient.modules.combat.Hitbox;
import dev.nitroclient.modules.movement.FreeCam;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Two small hooks on Entity:
 * 1. getPickRadius: the Hitbox module's "Expand" setting makes targets easier to hit with the crosshair.
 * 2. turn: while Free Cam is on, mouse movement rotates the free camera instead of your player.
 */
@Mixin(Entity.class)
public abstract class EntityMixin {

    @Inject(method = "getPickRadius", at = @At("HEAD"), cancellable = true, require = 0)
    private void nitroclient$pickRadius(CallbackInfoReturnable<Float> cir) {
        Float radius = Hitbox.radiusFor((Entity) (Object) this);
        if (radius != null) {
            cir.setReturnValue(radius);
        }
    }

    @Inject(method = "turn", at = @At("HEAD"), cancellable = true, require = 0)
    private void nitroclient$turn(double yRot, double xRot, CallbackInfo ci) {
        if ((Object) this != Minecraft.getInstance().player) {
            return;
        }
        FreeCam freeCam = ModuleManager.get(FreeCam.class);
        if (freeCam != null && freeCam.isEnabled() && freeCam.hasCamera()) {
            freeCam.turn(yRot, xRot);
            ci.cancel();
        }
    }
}
