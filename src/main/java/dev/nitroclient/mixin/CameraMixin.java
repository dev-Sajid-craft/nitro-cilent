package dev.nitroclient.mixin;

import dev.nitroclient.core.ModuleManager;
import dev.nitroclient.modules.movement.FreeCam;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hooks the camera update that runs once per frame:
 * - at the start, modules that turn your view (Aim Assist, Kill Aura) get a per-frame callback, so locking on is smooth;
 * - at the end, Free Cam overrides the camera position and rotation.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    private boolean detached;

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Inject(method = "setup", at = @At("HEAD"))
    private void nitroclient$head(Level level, Entity entity, boolean thirdPerson, boolean mirrored, float partial,
                                  CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if ((Object) this == mc.gameRenderer.getMainCamera()) {
            ModuleManager.preRender(mc, partial);
        }
    }

    @Inject(method = "setup", at = @At("TAIL"))
    private void nitroclient$tail(Level level, Entity entity, boolean thirdPerson, boolean mirrored, float partial,
                                  CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if ((Object) this != mc.gameRenderer.getMainCamera()) {
            return;
        }
        FreeCam freeCam = ModuleManager.get(FreeCam.class);
        if (freeCam != null && freeCam.isEnabled() && freeCam.hasCamera()) {
            setPosition(freeCam.x(partial), freeCam.y(partial), freeCam.z(partial));
            setRotation(freeCam.yaw(), freeCam.pitch());
            detached = true;
        }
    }
}
