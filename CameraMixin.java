package dev.nexus.mixin;

import dev.nexus.modules.Freecam;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void setPos(double x, double y, double z);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    private boolean thirdPerson;

    @Inject(method = "update", at = @At("TAIL"))
    private void nexus$freecam(BlockView area, Entity focusedEntity, boolean thirdPerson, boolean inverseView,
                               float tickDelta, CallbackInfo ci) {
        if (!Freecam.isActive()) return;
        Freecam fc = Freecam.instance();
        double x = fc.prevX + (fc.x - fc.prevX) * tickDelta;
        double y = fc.prevY + (fc.y - fc.prevY) * tickDelta;
        double z = fc.prevZ + (fc.z - fc.prevZ) * tickDelta;
        this.setPos(x, y, z);
        this.setRotation(fc.yaw, fc.pitch);
        this.thirdPerson = true;
    }
}
