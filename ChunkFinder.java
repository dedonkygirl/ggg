package dev.nexus.modules;

import dev.nexus.module.Category;
import dev.nexus.module.Module;
import dev.nexus.setting.BoolSetting;
import dev.nexus.setting.ColorSetting;
import dev.nexus.setting.ModeSetting;
import dev.nexus.setting.NumberSetting;
import dev.nexus.util.BlockEntityCache;
import dev.nexus.util.BlockEntityCache.Kind;
import dev.nexus.util.ChunkUtil;
import dev.nexus.util.Hud;
import dev.nexus.util.Render3D;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Finds chunks that contain a suspicious concentration of storage / spawner block entities. */
public class ChunkFinder extends Module {
    private final NumberSetting minCount = add(new NumberSetting("Min Block Entities", 4, 1, 50, 1));
    private final BoolSetting storage = add(new BoolSetting("Storage (chests, barrels)", true));
    private final BoolSetting shulkers = add(new BoolSetting("Shulker Boxes", true));
    private final BoolSetting spawners = add(new BoolSetting("Spawners", true));
    private final BoolSetting hoppers = add(new BoolSetting("Hoppers", false));
    private final BoolSetting furnaces = add(new BoolSetting("Furnaces", false));
    private final BoolSetting dispensers = add(new BoolSetting("Dispensers/Droppers", false));
    private final BoolSetting highlight = add(new BoolSetting("Highlight Chunks", true));
    private final ModeSetting column = add(new ModeSetting("Column Height", "Near Player", "Near Player", "Full Height"));
    private final ModeSetting mode = add(new ModeSetting("Mode", "Both", "Outline", "Fill", "Both"));
    private final ColorSetting color = add(new ColorSetting("Color", 0xFFD60A));
    private final NumberSetting fillAlpha = add(new NumberSetting("Fill Alpha", 30, 10, 200, 10));
    private final NumberSetting width = add(new NumberSetting("Line Width", 2.0, 1.0, 6.0, 0.5));
    private final BoolSetting labels = add(new BoolSetting("World Labels", true));
    private final BoolSetting tracers = add(new BoolSetting("Tracers", false));
    private final NumberSetting listSize = add(new NumberSetting("List Size", 5, 1, 15, 1));
    private final ModeSetting anchor = add(new ModeSetting("HUD Anchor", "Top Left", Hud.ANCHORS));

    private static final class Result {
        final int cx, cz;
        int count;
        double sumY;
        final EnumMap<Kind, Integer> kinds = new EnumMap<>(Kind.class);

        Result(int cx, int cz) {
            this.cx = cx;
            this.cz = cz;
        }

        double centerX() {
            return cx * 16.0 + 8.0;
        }

        double centerZ() {
            return cz * 16.0 + 8.0;
        }

        double avgY() {
            return count == 0 ? 64 : sumY / count;
        }
    }

    private List<Result> results = new ArrayList<>();
    private int tick;

    public ChunkFinder() {
        super("Chunk Finder", "Finds chunks packed with chests, shulkers, spawners and other block entities (bases, farms, dungeons).", Category.WORLD);
    }

    private boolean accepts(Kind k) {
        switch (k) {
            case CHEST:
            case TRAPPED_CHEST:
            case ENDER_CHEST:
            case BARREL:
                return storage.on();
            case SHULKER_BOX:
                return shulkers.on();
            case SPAWNER:
            case TRIAL_SPAWNER:
                return spawners.on();
            case HOPPER:
                return hoppers.on();
            case FURNACE:
                return furnaces.on();
            case DISPENSER:
                return dispensers.on();
            default:
                return false;
        }
    }

    @Override
    protected void onEnable() {
        results = new ArrayList<>();
        tick = 0;
    }

    @Override
    public void onDisconnect() {
        results = new ArrayList<>();
    }

    @Override
    public void onTick() {
        if (tick++ % 10 != 0) return;
        Map<Long, Result> map = new HashMap<>();
        for (BlockEntityCache.Entry e : BlockEntityCache.entries()) {
            if (!accepts(e.kind)) continue;
            int cx = e.pos.getX() >> 4, cz = e.pos.getZ() >> 4;
            Result r = map.computeIfAbsent(ChunkUtil.key(cx, cz), k -> new Result(cx, cz));
            r.count++;
            r.sumY += e.pos.getY();
            r.kinds.merge(e.kind, 1, Integer::sum);
        }
        List<Result> out = new ArrayList<>();
        for (Result r : map.values()) {
            if (r.count >= minCount.i()) out.add(r);
        }
        double px = mc.player.getX(), pz = mc.player.getZ();
        out.sort(Comparator.<Result>comparingInt(r -> -r.count)
                .thenComparingDouble(r -> sq(r.centerX() - px) + sq(r.centerZ() - pz)));
        results = out;
    }

    private static double sq(double v) {
        return v * v;
    }

    private String describe(Result r) {
        List<Map.Entry<Kind, Integer>> list = new ArrayList<>(r.kinds.entrySet());
        list.sort((a, b) -> b.getValue() - a.getValue());
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(3, list.size()); i++) {
            if (i > 0) sb.append(", ");
            sb.append(list.get(i).getValue()).append(' ').append(list.get(i).getKey().label);
        }
        return sb.toString();
    }

    @Override
    public void onRender3D() {
        if (!highlight.on()) return;
        int bottom = mc.world.getBottomY();
        int top = mc.world.getTopY();
        Vec3d cam = Render3D.cam();
        for (Result r : results) {
            double y0 = column.is("Full Height") ? bottom : Math.max(bottom, cam.y - 32);
            double y1 = column.is("Full Height") ? top : Math.min(top, cam.y + 32);
            Box b = new Box(r.cx * 16.0, y0, r.cz * 16.0, r.cx * 16.0 + 16.0, y1, r.cz * 16.0 + 16.0);
            Render3D.espBox(b, color.rgb(), mode.get(), fillAlpha.i(), width.f());
            if (labels.on()) {
                double dist = Math.sqrt(sq(r.centerX() - mc.player.getX()) + sq(r.centerZ() - mc.player.getZ()));
                String text = r.count + " block entities: " + describe(r) + String.format(Locale.ROOT, " (%.0fm)", dist);
                Render3D.label(new Vec3d(r.centerX(), r.avgY() + 2.0, r.centerZ()), text, color.rgb(), 0.03f);
            }
            if (tracers.on()) {
                Render3D.line(Render3D.tracerStart(), new Vec3d(r.centerX(), r.avgY(), r.centerZ()),
                        color.argb(255), Math.max(1.0f, width.f() * 0.5f));
            }
        }
    }

    @Override
    public void onHud(DrawContext ctx) {
        if (mc.player == null) return;
        List<String> lines = new ArrayList<>();
        if (results.isEmpty()) {
            lines.add("No chunks with >= " + minCount.i() + " block entities");
        }
        int n = Math.min(results.size(), listSize.i());
        for (int i = 0; i < n; i++) {
            Result r = results.get(i);
            double dist = Math.sqrt(sq(r.centerX() - mc.player.getX()) + sq(r.centerZ() - mc.player.getZ()));
            lines.add(String.format(Locale.ROOT, "[%d,%d] x%d at %d, %d (%.0fm)", r.cx, r.cz, r.count,
                    (int) r.centerX(), (int) r.centerZ(), dist));
        }
        if (results.size() > n) lines.add("... +" + (results.size() - n) + " more");
        Hud.draw(ctx, anchor.get(), "Chunk Finder", lines, color.rgb());
    }
}
