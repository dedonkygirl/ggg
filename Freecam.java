package dev.nexus.modules;

import dev.nexus.module.Category;
import dev.nexus.module.Module;
import dev.nexus.setting.BoolSetting;
import dev.nexus.setting.NumberSetting;
import net.minecraft.client.option.GameOptions;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public class Freecam extends Module {
    private static Freecam INSTANCE;
    private static boolean active;

    public double x, y, z, prevX, prevY, prevZ;
    public float yaw, pitch;

    private final NumberSetting speed = add(new NumberSetting("Speed", 0.8, 0.1, 5.0, 0.1));
    private final NumberSetting boost = add(new NumberSetting("Sprint Boost", 2.5, 1.0, 6.0, 0.5));
    private final BoolSetting verticalKeys = add(new BoolSetting("Jump/Sneak = Up/Down", true));

    public Freecam() {
        super("Freecam", "Detach the camera from your body and fly around freely.", Category.RENDER);
        INSTANCE = this;
    }

    public static Freecam instance() {
        return INSTANCE;
    }

    public static boolean isActive() {
        return active;
    }

    @Override
    protected boolean persistEnabled() {
        return false;
    }

    @Override
    protected void onEnable() {
        if (mc.player == null || mc.world == null) {
            // Cannot freecam without a world; flip back off on next tick.
            active = false;
            return;
        }
        Vec3d p = mc.gameRenderer.getCamera().getPos();
        x = prevX = p.x;
        y = prevY = p.y;
        z = prevZ = p.z;
        yaw = mc.player.getYaw();
        pitch = mc.player.getPitch();
        active = true;
    }

    @Override
    protected void onDisable() {
        active = false;
    }

    @Override
    public void onDisconnect() {
        active = false;
        if (isEnabled()) setEnabled(false);
    }

    @Override
    public void onShutdown() {
        active = false;
    }

    public void look(double dx, double dy) {
        yaw += (float) dx * 0.15f;
        pitch = MathHelper.clamp(pitch + (float) dy * 0.15f, -90.0f, 90.0f);
    }

    @Override
    public void onTick() {
        if (!active) {
            if (isEnabled() && mc.player != null) onEnable();
            return;
        }
        prevX = x;
        prevY = y;
        prevZ = z;
        GameOptions o = mc.options;
        double forward = (o.forwardKey.isPressed() ? 1 : 0) - (o.backKey.isPressed() ? 1 : 0);
        double side = (o.rightKey.isPressed() ? 1 : 0) - (o.leftKey.isPressed() ? 1 : 0);
        double up = 0;
        if (verticalKeys.on()) {
            up = (o.jumpKey.isPressed() ? 1 : 0) - (o.sneakKey.isPressed() ? 1 : 0);
        }
        Vec3d look = Vec3d.fromPolar(pitch, yaw);
        Vec3d right = Vec3d.fromPolar(0.0f, yaw + 90.0f);
        Vec3d move = look.multiply(forward).add(right.multiply(side)).add(0, up, 0);
        if (move.lengthSquared() > 1.0e-6) {
            double s = speed.d() * (o.sprintKey.isPressed() ? boost.d() : 1.0);
            move = move.normalize().multiply(s);
            x += move.x;
            y += move.y;
            z += move.z;
        }
    }
}
