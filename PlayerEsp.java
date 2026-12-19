package dev.nexus.modules;

import dev.nexus.module.Category;
import dev.nexus.module.Module;
import dev.nexus.setting.BoolSetting;
import dev.nexus.setting.ColorSetting;
import dev.nexus.setting.ModeSetting;
import dev.nexus.setting.NumberSetting;
import dev.nexus.util.Render3D;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.Locale;

public class PlayerEsp extends Module {
    private final ModeSetting mode = add(new ModeSetting("Mode", "Both", "Outline", "Fill", "Both"));
    private final ColorSetting color = add(new ColorSetting("Color", 0xFF3B30));
    private final NumberSetting fillAlpha = add(new NumberSetting("Fill Alpha", 50, 10, 200, 10));
    private final NumberSetting width = add(new NumberSetting("Line Width", 2.0, 1.0, 6.0, 0.5));
    private final NumberSetting range = add(new NumberSetting("Max Range", 256, 16, 512, 16));
    private final BoolSetting tracers = add(new BoolSetting("Tracers", true));
    private final BoolSetting nametags = add(new BoolSetting("Nametags", true));
    private final BoolSetting health = add(new BoolSetting("Show Health", true));
    private final BoolSetting distance = add(new BoolSetting("Show Distance", true));
    private final BoolSetting self = add(new BoolSetting("Show Self In Freecam", true));

    public PlayerEsp() {
        super("Player ESP", "Highlights other players through walls with boxes, tracers and nametags.", Category.RENDER);
    }

    @Override
    public void onRender3D() {
        float td = mc.getRenderTickCounter().getTickDelta(false);
        double max = range.d();
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p == mc.player && !(self.on() && Freecam.isActive())) continue;
            Vec3d lp = p.getLerpedPos(td);
            Box bb = p.getBoundingBox().offset(lp.subtract(p.getPos()));
            Vec3d center = bb.getCenter();
            double dist = mc.player.getPos().distanceTo(center);
            if (dist > max) continue;
            Render3D.espBox(bb, color.rgb(), mode.get(), fillAlpha.i(), width.f());
            if (tracers.on() && p != mc.player) {
                Render3D.line(Render3D.tracerStart(), center, color.argb(255), Math.max(1.0f, width.f() * 0.5f));
            }
            if (nametags.on()) {
                StringBuilder sb = new StringBuilder(p.getName().getString());
                if (health.on()) {
                    sb.append(String.format(Locale.ROOT, " %.0f\u2764", p.getHealth() + p.getAbsorptionAmount()));
                }
                if (distance.on()) {
                    sb.append(String.format(Locale.ROOT, " %.0fm", dist));
                }
                Render3D.label(new Vec3d(lp.x, bb.maxY + 0.45, lp.z), sb.toString(), 0xFFFFFF, 0.025f);
            }
        }
    }
}
