package dev.nexus.modules;

import dev.nexus.module.Category;
import dev.nexus.module.Module;
import dev.nexus.setting.BoolSetting;
import dev.nexus.setting.ColorSetting;
import dev.nexus.setting.ModeSetting;
import dev.nexus.setting.NumberSetting;
import dev.nexus.util.BlockEntityCache;
import dev.nexus.util.Render3D;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.ShulkerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

public class ShulkerEsp extends Module {
    private final ModeSetting mode = add(new ModeSetting("Mode", "Both", "Outline", "Fill", "Both"));
    private final BoolSetting dyeColors = add(new BoolSetting("Use Dye Colors", true));
    private final ColorSetting color = add(new ColorSetting("Color", 0xBF5AF2));
    private final BoolSetting mobs = add(new BoolSetting("Shulker Mobs", true));
    private final NumberSetting fillAlpha = add(new NumberSetting("Fill Alpha", 50, 10, 200, 10));
    private final NumberSetting width = add(new NumberSetting("Line Width", 2.0, 1.0, 6.0, 0.5));
    private final NumberSetting range = add(new NumberSetting("Max Range", 128, 16, 512, 16));
    private final BoolSetting tracers = add(new BoolSetting("Tracers", false));

    public ShulkerEsp() {
        super("Shulker ESP", "Highlights shulker boxes (and optionally shulker mobs) through walls.", Category.RENDER);
    }

    @Override
    public void onRender3D() {
        double r2 = range.d() * range.d();
        for (BlockEntityCache.Entry e : BlockEntityCache.entries()) {
            if (e.kind != BlockEntityCache.Kind.SHULKER_BOX) continue;
            Vec3d c = e.box.getCenter();
            if (mc.player.squaredDistanceTo(c) > r2) continue;
            int rgb = (dyeColors.on() && e.dyeRgb >= 0) ? e.dyeRgb : color.rgb();
            Render3D.espBox(e.box, rgb, mode.get(), fillAlpha.i(), width.f());
            if (tracers.on()) {
                Render3D.line(Render3D.tracerStart(), c, 0xFF000000 | rgb, Math.max(1.0f, width.f() * 0.5f));
            }
        }
        if (mobs.on()) {
            float td = mc.getRenderTickCounter().getTickDelta(false);
            for (Entity ent : mc.world.getEntities()) {
                if (!(ent instanceof ShulkerEntity)) continue;
                if (mc.player.squaredDistanceTo(ent) > r2) continue;
                Vec3d lp = ent.getLerpedPos(td);
                Box bb = ent.getBoundingBox().offset(lp.subtract(ent.getPos()));
                Render3D.espBox(bb, color.rgb(), mode.get(), fillAlpha.i(), width.f());
                if (tracers.on()) {
                    Render3D.line(Render3D.tracerStart(), bb.getCenter(), color.argb(255), Math.max(1.0f, width.f() * 0.5f));
                }
            }
        }
    }
}
