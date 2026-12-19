package dev.nexus.modules;

import dev.nexus.module.Category;
import dev.nexus.module.Module;
import dev.nexus.setting.BoolSetting;
import dev.nexus.setting.ColorSetting;
import dev.nexus.setting.ModeSetting;
import dev.nexus.setting.NumberSetting;
import dev.nexus.util.ChunkUtil;
import dev.nexus.util.Hud;
import dev.nexus.util.Render3D;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class LoadedChunkFinder extends Module {
    private final ModeSetting display = add(new ModeSetting("Display", "Edge", "Grid", "Edge", "Stats Only"));
    private final ModeSetting yMode = add(new ModeSetting("Height", "Player Y", "Player Y", "Fixed Y"));
    private final NumberSetting fixedY = add(new NumberSetting("Fixed Y", 64, -64, 320, 1));
    private final NumberSetting drawRadius = add(new NumberSetting("Draw Radius", 12, 2, 32, 1));
    private final ColorSetting loadedColor = add(new ColorSetting("Loaded Color", 0x34C759));
    private final ColorSetting holeColor = add(new ColorSetting("Missing Color", 0xFF3B30));
    private final BoolSetting showHoles = add(new BoolSetting("Mark Missing Chunks", true));
    private final NumberSetting width = add(new NumberSetting("Line Width", 2.0, 1.0, 6.0, 0.5));
    private final BoolSetting stats = add(new BoolSetting("HUD Stats", true));
    private final ModeSetting anchor = add(new ModeSetting("HUD Anchor", "Top Left", Hud.ANCHORS));

    private final Set<Long> loaded = new HashSet<>();
    private final List<int[]> holes = new ArrayList<>();
    private int count, minCx, maxCx, minCz, maxCz, viewRadius, holeCount;
    private int[] nearestHole;
    private int tick;

    public LoadedChunkFinder() {
        super("Loaded Chunk Finder", "Shows which chunks your client has loaded, the loaded edge, and any missing chunks.", Category.WORLD);
    }

    @Override
    protected void onEnable() {
        loaded.clear();
        holes.clear();
        tick = 0;
    }

    @Override
    public void onDisconnect() {
        loaded.clear();
        holes.clear();
    }

    @Override
    public void onTick() {
        if (tick++ % 10 != 0) return;
        loaded.clear();
        holes.clear();
        int pcx = ChunkUtil.playerChunkX();
        int pcz = ChunkUtil.playerChunkZ();
        viewRadius = ChunkUtil.viewDistance();
        int scan = Math.max(viewRadius + 2, drawRadius.i());
        count = 0;
        minCx = Integer.MAX_VALUE;
        maxCx = Integer.MIN_VALUE;
        minCz = Integer.MAX_VALUE;
        maxCz = Integer.MIN_VALUE;
        for (int dx = -scan; dx <= scan; dx++) {
            for (int dz = -scan; dz <= scan; dz++) {
                int cx = pcx + dx, cz = pcz + dz;
                if (ChunkUtil.isLoaded(cx, cz)) {
                    loaded.add(ChunkUtil.key(cx, cz));
                    count++;
                    minCx = Math.min(minCx, cx);
                    maxCx = Math.max(maxCx, cx);
                    minCz = Math.min(minCz, cz);
                    maxCz = Math.max(maxCz, cz);
                } else if (Math.abs(dx) <= viewRadius && Math.abs(dz) <= viewRadius) {
                    holes.add(new int[]{cx, cz});
                }
            }
        }
        holeCount = holes.size();
        nearestHole = null;
        int best = Integer.MAX_VALUE;
        for (int[] h : holes) {
            int d = (h[0] - pcx) * (h[0] - pcx) + (h[1] - pcz) * (h[1] - pcz);
            if (d < best) {
                best = d;
                nearestHole = h;
            }
        }
    }

    private boolean isLoadedKey(int cx, int cz) {
        return loaded.contains(ChunkUtil.key(cx, cz));
    }

    @Override
    public void onRender3D() {
        if (display.is("Stats Only")) return;
        double y = yMode.is("Player Y") ? Render3D.cam().y - 1.4 : fixedY.d();
        int pcx = ChunkUtil.playerChunkX();
        int pcz = ChunkUtil.playerChunkZ();
        int r = drawRadius.i();
        float w = width.f();
        int argb = loadedColor.argb(255);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                int cx = pcx + dx, cz = pcz + dz;
                if (!isLoadedKey(cx, cz)) continue;
                double x0 = cx * 16.0, z0 = cz * 16.0, x1 = x0 + 16.0, z1 = z0 + 16.0;
                boolean grid = display.is("Grid");
                if (grid || !isLoadedKey(cx, cz - 1)) Render3D.line(x0, y, z0, x1, y, z0, argb, w);
                if (grid || !isLoadedKey(cx + 1, cz)) Render3D.line(x1, y, z0, x1, y, z1, argb, w);
                if (grid || !isLoadedKey(cx, cz + 1)) Render3D.line(x1, y, z1, x0, y, z1, argb, w);
                if (grid || !isLoadedKey(cx - 1, cz)) Render3D.line(x0, y, z1, x0, y, z0, argb, w);
            }
        }
        if (showHoles.on()) {
            int fill = holeColor.argb(70);
            for (int[] h : holes) {
                if (Math.abs(h[0] - pcx) > r || Math.abs(h[1] - pcz) > r) continue;
                Render3D.fillBox(new Box(h[0] * 16.0, y, h[1] * 16.0, h[0] * 16.0 + 16.0, y + 0.05, h[1] * 16.0 + 16.0), fill);
            }
        }
    }

    @Override
    public void onHud(DrawContext ctx) {
        if (!stats.on() || mc.player == null) return;
        List<String> lines = new ArrayList<>();
        lines.add("Loaded: " + count + " chunks (view dist " + viewRadius + ")");
        if (count > 0) {
            lines.add("Extent X: " + minCx + " to " + maxCx + "  Z: " + minCz + " to " + maxCz);
            lines.add("Block range: " + (minCx * 16) + "," + (minCz * 16) + " to " + (maxCx * 16 + 15) + "," + (maxCz * 16 + 15));
        }
        lines.add("You: chunk " + ChunkUtil.playerChunkX() + ", " + ChunkUtil.playerChunkZ());
        lines.add("Missing in view: " + holeCount);
        if (nearestHole != null) {
            lines.add("Nearest missing: chunk " + nearestHole[0] + ", " + nearestHole[1]
                    + " (block " + (nearestHole[0] * 16 + 8) + ", " + (nearestHole[1] * 16 + 8) + ")");
        }
        Hud.draw(ctx, anchor.get(), "Loaded Chunk Finder", lines, loadedColor.rgb());
    }
}
