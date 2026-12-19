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

public class ChestEsp extends Module {
    private final ModeSetting mode = add(new ModeSetting("Mode", "Both", "Outline", "Fill", "Both"));
    private final BoolSetting chests = add(new BoolSetting("Chests", true));
    private final BoolSetting trapped = add(new BoolSetting("Trapped Chests", true));
    private final BoolSetting ender = add(new BoolSetting("Ender Chests", true));
    private final BoolSetting barrels = add(new BoolSetting("Barrels", true));
    private final ColorSetting chestColor = add(new ColorSetting("Chest Color", 0xFF9500));
    private final ColorSetting trappedColor = add(new ColorSetting("Trapped Color", 0xFF3B30));
    private final ColorSetting enderColor = add(new ColorSetting("Ender Color", 0xBF5AF2));
    private final ColorSetting barrelColor = add(new ColorSetting("Barrel Color", 0xA2845E));
    private final NumberSetting fillAlpha = add(new NumberSetting("Fill Alpha", 50, 10, 200, 10));
    private final NumberSetting width = add(new NumberSetting("Line Width", 2.0, 1.0, 6.0, 0.5));
    private final NumberSetting range = add(new NumberSetting("Max Range", 128, 16, 512, 16));
    private final BoolSetting tracers = add(new BoolSetting("Tracers", false));

    public ChestEsp() {
        super("Chest ESP", "Highlights chests, trapped chests, ender chests and barrels through walls.", Category.RENDER);
    }

    private int colorFor(BlockEntityCache.Kind k) {
        switch (k) {
            case CHEST:
                return chests.on() ? chestColor.rgb() : -1;
            case TRAPPED_CHEST:
                return trapped.on() ? trappedColor.rgb() : -1;
            case ENDER_CHEST:
                return ender.on() ? enderColor.rgb() : -1;
            case BARREL:
                return barrels.on() ? barrelColor.rgb() : -1;
            default:
                return -1;
        }
    }

    @Override
    public void onRender3D() {
        double r2 = range.d() * range.d();
        for (BlockEntityCache.Entry e : BlockEntityCache.entries()) {
            int rgb = colorFor(e.kind);
            if (rgb < 0) continue;
            Vec3d c = e.box.getCenter();
            if (mc.player.squaredDistanceTo(c) > r2) continue;
            Render3D.espBox(e.box, rgb, mode.get(), fillAlpha.i(), width.f());
            if (tracers.on()) {
                Render3D.line(Render3D.tracerStart(), c, 0xFF000000 | rgb, Math.max(1.0f, width.f() * 0.5f));
            }
        }
    }
}
