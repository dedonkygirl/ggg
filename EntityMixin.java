package dev.nexus.mixin;

import dev.nexus.modules.Freecam;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true)
    private void nexus$freecamLook(double cursorDeltaX, double cursorDeltaY, CallbackInfo ci) {
        if (Freecam.isActive() && (Object) this == MinecraftClient.getInstance().player) {
            Freecam.instance().look(cursorDeltaX, cursorDeltaY);
            ci.cancel();
        }
    }
}
