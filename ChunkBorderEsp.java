package dev.nexus.modules;

import dev.nexus.module.Category;
import dev.nexus.module.Module;
import dev.nexus.setting.BoolSetting;
import dev.nexus.setting.ColorSetting;
import dev.nexus.setting.ModeSetting;
import dev.nexus.setting.NumberSetting;
import dev.nexus.util.Render3D;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public class ChunkBorderEsp extends Module {
    private final NumberSetting radius = add(new NumberSetting("Radius (chunks)", 1, 0, 8, 1));
    private final NumberSetting vRange = add(new NumberSetting("Vertical Range", 48, 16, 320, 16));
    private final ModeSetting spacing = add(new ModeSetting("Line Spacing", "4", "1", "2", "4", "8", "16"));
    private final ColorSetting currentColor = add(new ColorSetting("Current Chunk", 0x00E5FF));
    private final ColorSetting otherColor = add(new ColorSetting("Other Chunks", 0x8E8E93));
    private final NumberSetting width = add(new NumberSetting("Line Width", 2.0, 1.0, 6.0, 0.5));
    private final BoolSetting pillars = add(new BoolSetting("Corner Pillars", true));
    private final BoolSetting showCoords = add(new BoolSetting("Label Current Chunk", true));

    public ChunkBorderEsp() {
        super("Chunk Border ESP", "Draws chunk borders and sub-chunk grid lines around you.", Category.RENDER);
    }

    @Override
    public void onRender3D() {
        Vec3d cam = Render3D.cam();
        int cx = MathHelper.floor(cam.x) >> 4;
        int cz = MathHelper.floor(cam.z) >> 4;
        int sp = Integer.parseInt(spacing.get());
        int bottom = mc.world.getBottomY();
        int top = mc.world.getTopY();
        int minY = Math.max(bottom, MathHelper.floor(cam.y - vRange.d()));
        int maxY = Math.min(top, MathHelper.ceil(cam.y + vRange.d()));
        minY = Math.floorDiv(minY, sp) * sp;
        int r = radius.i();
        float w = width.f();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                boolean cur = dx == 0 && dz == 0;
                int rgb = cur ? currentColor.rgb() : otherColor.rgb();
                int argb = 0xFF000000 | rgb;
                int step = cur ? sp : Math.max(sp, 16);
                double x0 = (cx + dx) * 16.0, z0 = (cz + dz) * 16.0;
                double x1 = x0 + 16.0, z1 = z0 + 16.0;
                if (pillars.on()) {
                    Render3D.line(x0, minY, z0, x0, maxY, z0, argb, w);
                    Render3D.line(x1, minY, z0, x1, maxY, z0, argb, w);
                    Render3D.line(x0, minY, z1, x0, maxY, z1, argb, w);
                    Render3D.line(x1, minY, z1, x1, maxY, z1, argb, w);
                }
                int y = Math.floorDiv(minY, step) * step;
                for (; y <= maxY; y += step) {
                    if (y < bottom) continue;
                    Render3D.line(x0, y, z0, x1, y, z0, argb, w);
                    Render3D.line(x1, y, z0, x1, y, z1, argb, w);
                    Render3D.line(x1, y, z1, x0, y, z1, argb, w);
                    Render3D.line(x0, y, z1, x0, y, z0, argb, w);
                }
            }
        }
        if (showCoords.on()) {
            double lx = cx * 16.0 + 8.0, lz = cz * 16.0 + 8.0;
            double ly = Math.min(maxY, cam.y + 2.0);
            Render3D.label(new Vec3d(lx, ly, lz), "Chunk " + cx + ", " + cz, currentColor.rgb(), 0.03f);
        }
    }
}
