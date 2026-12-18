package dev.nitroclient.mixin;

import dev.nitroclient.modules.combat.Hitbox;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The only mixin in the mod. The crosshair picks entities using their bounding box inflated by
 * getPickRadius(); the Hitbox module returns a bigger value for other players/mobs.
 * If this method no longer exists in a future version the mixin is skipped (see nitroclient.mixins.json)
 * and the Hitbox module warns in chat.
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
}
