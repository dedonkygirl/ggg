package dev.nexus.modules;

import dev.nexus.module.Category;
import dev.nexus.module.Module;
import dev.nexus.setting.BoolSetting;
import dev.nexus.setting.ColorSetting;
import dev.nexus.setting.ModeSetting;
import dev.nexus.setting.NumberSetting;
import dev.nexus.util.BlockEntityCache;
import dev.nexus.util.Render3D;
import net.minecraft.util.math.Vec3d;

import java.util.Locale;

public class SpawnerEsp extends Module {
    private final ModeSetting mode = add(new ModeSetting("Mode", "Both", "Outline", "Fill", "Both"));
    private final ColorSetting color = add(new ColorSetting("Color", 0xFF2D95));
    private final BoolSetting trial = add(new BoolSetting("Trial Spawners", true));
    private final ColorSetting trialColor = add(new ColorSetting("Trial Color", 0x00E5FF));
    private final BoolSetting names = add(new BoolSetting("Show Mob Name", true));
    private final BoolSetting activation = add(new BoolSetting("Show 16-Block Range", false));
    private final NumberSetting fillAlpha = add(new NumberSetting("Fill Alpha", 60, 10, 200, 10));
    private final NumberSetting width = add(new NumberSetting("Line Width", 2.0, 1.0, 6.0, 0.5));
    private final NumberSetting range = add(new NumberSetting("Max Range", 192, 16, 512, 16));
    private final BoolSetting tracers = add(new BoolSetting("Tracers", true));

    public SpawnerEsp() {
        super("Spawner ESP", "Highlights mob spawners and trial spawners, with the mob type and activation range.", Category.RENDER);
    }

    @Override
    public void onRender3D() {
        double r2 = range.d() * range.d();
        for (BlockEntityCache.Entry e : BlockEntityCache.entries()) {
            boolean isTrial = e.kind == BlockEntityCache.Kind.TRIAL_SPAWNER;
            if (e.kind != BlockEntityCache.Kind.SPAWNER && !(isTrial && trial.on())) continue;
            Vec3d c = e.box.getCenter();
            double d2 = mc.player.squaredDistanceTo(c);
            if (d2 > r2) continue;
            int rgb = isTrial ? trialColor.rgb() : color.rgb();
            Render3D.espBox(e.box, rgb, mode.get(), fillAlpha.i(), width.f());
            if (tracers.on()) {
                Render3D.line(Render3D.tracerStart(), c, 0xFF000000 | rgb, Math.max(1.0f, width.f() * 0.5f));
            }
            if (names.on()) {
                String label = (isTrial ? "Trial Spawner" : e.info + " Spawner")
                        + String.format(Locale.ROOT, " %.0fm", Math.sqrt(d2));
                Render3D.label(new Vec3d(c.x, e.box.maxY + 0.6, c.z), label, rgb, 0.025f);
            }
            if (activation.on() && d2 < 64.0 * 64.0) {
                int ring = 0x99000000 | rgb;
                float w = Math.max(1.0f, width.f() * 0.5f);
                Render3D.circle(c.x, c.y, c.z, 16.0, 48, 0, ring, w);
                Render3D.circle(c.x, c.y, c.z, 16.0, 48, 1, ring, w);
                Render3D.circle(c.x, c.y, c.z, 16.0, 48, 2, ring, w);
            }
        }
    }
}
