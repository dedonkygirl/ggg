package dev.nexus.modules;

import dev.nexus.module.Category;
import dev.nexus.module.Module;
import dev.nexus.setting.BoolSetting;
import dev.nexus.setting.ModeSetting;
import dev.nexus.setting.NumberSetting;
import dev.nexus.util.ChunkUtil;
import dev.nexus.util.Hud;
import dev.nexus.util.Render3D;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Incrementally scans loaded chunks for selected block types and highlights what it finds. */
public class ChunkScanner extends Module {
    private static final class Group {
        final String name;
        final int rgb;
        final String[] ids;
        final Set<Block> blocks = new HashSet<>();
        BoolSetting enabled;

        Group(String name, int rgb, String... ids) {
            this.name = name;
            this.rgb = rgb;
            this.ids = ids;
            for (String id : ids) {
                Identifier ident = Identifier.tryParse(id);
                if (ident == null) continue;
                Block b = Registries.BLOCK.get(ident);
                if (b != net.minecraft.block.Blocks.AIR) blocks.add(b);
            }
        }
    }

    private static final class Found {
        final BlockPos pos;
        final int group;

        Found(BlockPos pos, int group) {
            this.pos = pos;
            this.group = group;
        }
    }

    private static final class ChunkResult {
        final int[] counts;
        final List<Found> found = new ArrayList<>();

        ChunkResult(int groups) {
            counts = new int[groups];
        }

        int total() {
            int t = 0;
            for (int c : counts) t += c;
            return t;
        }
    }

    private final List<Group> groups = new ArrayList<>();
    private final NumberSetting radius = add(new NumberSetting("Scan Radius (chunks)", 10, 1, 32, 1));
    private final NumberSetting perTick = add(new NumberSetting("Chunks Per Tick", 1, 1, 8, 1));
    private final NumberSetting rescan = add(new NumberSetting("Rescan Delay (s)", 10, 1, 120, 1));
    private final NumberSetting minY = add(new NumberSetting("Min Y", -64, -64, 320, 1));
    private final NumberSetting maxY = add(new NumberSetting("Max Y", 320, -64, 320, 1));
    private final NumberSetting maxBoxes = add(new NumberSetting("Max Highlights", 150, 10, 1000, 10));
    private final NumberSetting range = add(new NumberSetting("Highlight Range", 128, 16, 512, 16));
    private final ModeSetting mode = add(new ModeSetting("Mode", "Both", "Outline", "Fill", "Both"));
    private final NumberSetting fillAlpha = add(new NumberSetting("Fill Alpha", 60, 10, 200, 10));
    private final NumberSetting width = add(new NumberSetting("Line Width", 2.0, 1.0, 6.0, 0.5));
    private final BoolSetting tracers = add(new BoolSetting("Tracers", false));
    private final BoolSetting highlightChunks = add(new BoolSetting("Outline Chunks With Finds", false));
    private final NumberSetting listSize = add(new NumberSetting("Top Chunks Listed", 4, 1, 10, 1));
    private final ModeSetting anchor = add(new ModeSetting("HUD Anchor", "Top Left", Hud.ANCHORS));

    private final Map<Long, ChunkResult> results = new HashMap<>();
    private final ArrayDeque<Long> queue = new ArrayDeque<>();
    private List<Found> render = new ArrayList<>();
    private long lastPassStart;
    private int scannedThisPass, queuedThisPass;
    private int tick;

    public ChunkScanner() {
        super("Chunk Scanner", "Scans loaded chunks for chosen blocks (ores, portals, spawners, TNT...) and highlights them.", Category.WORLD);
        addGroup("Ancient Debris", 0xA2845E, "minecraft:ancient_debris");
        addGroup("Diamond Ore", 0x00E5FF, "minecraft:diamond_ore", "minecraft:deepslate_diamond_ore");
        addGroup("Emerald Ore", 0x34C759, "minecraft:emerald_ore", "minecraft:deepslate_emerald_ore");
        addGroup("Gold Ore", 0xFFD60A, "minecraft:gold_ore", "minecraft:deepslate_gold_ore", "minecraft:nether_gold_ore");
        addGroup("Spawner Blocks", 0xFF2D95, "minecraft:spawner");
        addGroup("Obsidian", 0xBF5AF2, "minecraft:obsidian", "minecraft:crying_obsidian");
        addGroup("Nether Portal", 0xFF3B30, "minecraft:nether_portal");
        addGroup("End Portal Frame", 0x7CFC00, "minecraft:end_portal_frame", "minecraft:end_portal");
        addGroup("TNT", 0xFF9500, "minecraft:tnt");
        addGroup("Beacon", 0xFFFFFF, "minecraft:beacon");
        addGroup("Torches", 0xFFD60A, "minecraft:torch", "minecraft:wall_torch", "minecraft:soul_torch", "minecraft:soul_wall_torch", "minecraft:lantern");
        addGroup("Rails", 0x8E8E93, "minecraft:rail", "minecraft:powered_rail", "minecraft:detector_rail", "minecraft:activator_rail");
        groups.get(0).enabled.set(true);
        groups.get(1).enabled.set(true);
        groups.get(4).enabled.set(true);
    }

    private void addGroup(String name, int rgb, String... ids) {
        Group g = new Group(name, rgb, ids);
        g.enabled = add(new BoolSetting("Find " + name, false));
        groups.add(g);
    }

    @Override
    protected void onEnable() {
        reset();
    }

    @Override
    public void onDisconnect() {
        reset();
    }

    private void reset() {
        results.clear();
        queue.clear();
        render = new ArrayList<>();
        lastPassStart = 0;
        scannedThisPass = 0;
        queuedThisPass = 0;
        tick = 0;
    }

    private boolean anyEnabled() {
        for (Group g : groups) {
            if (g.enabled.on()) return true;
        }
        return false;
    }

    @Override
    public void onTick() {
        if (mc.world == null || mc.player == null) return;
        if (!anyEnabled()) {
            results.clear();
            render = new ArrayList<>();
            return;
        }
        long now = System.currentTimeMillis();
        if (queue.isEmpty() && now - lastPassStart >= rescan.i() * 1000L) {
            refill();
            lastPassStart = now;
        }
        int n = perTick.i();
        while (n-- > 0 && !queue.isEmpty()) {
            long key = queue.pollFirst();
            WorldChunk chunk = ChunkUtil.chunk(ChunkUtil.keyX(key), ChunkUtil.keyZ(key));
            if (chunk != null) {
                results.put(key, scan(chunk));
                scannedThisPass++;
            }
        }
        if (tick++ % 10 == 0) rebuildRender();
    }

    private void refill() {
        int r = radius.i();
        int pcx = ChunkUtil.playerChunkX();
        int pcz = ChunkUtil.playerChunkZ();
        List<long[]> candidates = new ArrayList<>();
        Set<Long> keep = new HashSet<>();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                int cx = pcx + dx, cz = pcz + dz;
                if (!ChunkUtil.isLoaded(cx, cz)) continue;
                long key = ChunkUtil.key(cx, cz);
                keep.add(key);
                candidates.add(new long[]{key, (long) dx * dx + (long) dz * dz});
            }
        }
        results.keySet().retainAll(keep);
        candidates.sort(Comparator.comparingLong(a -> a[1]));
        queue.clear();
        for (long[] c : candidates) queue.addLast(c[0]);
        scannedThisPass = 0;
        queuedThisPass = queue.size();
    }

    private ChunkResult scan(WorldChunk chunk) {
        ChunkResult res = new ChunkResult(groups.size());
        Map<Block, Integer> lookup = new HashMap<>();
        for (int gi = 0; gi < groups.size(); gi++) {
            Group g = groups.get(gi);
            if (!g.enabled.on()) continue;
            for (Block b : g.blocks) lookup.put(b, gi);
        }
        if (lookup.isEmpty()) return res;
        ChunkSection[] sections = chunk.getSectionArray();
        int bottomSection = chunk.getBottomSectionCoord();
        int lo = minY.i(), hi = maxY.i();
        int baseX = chunk.getPos().getStartX();
        int baseZ = chunk.getPos().getStartZ();
        for (int i = 0; i < sections.length; i++) {
            ChunkSection sec = sections[i];
            if (sec == null) continue;
            int y0 = (bottomSection + i) * 16;
            if (y0 + 15 < lo || y0 > hi) continue;
            for (int ly = 0; ly < 16; ly++) {
                int wy = y0 + ly;
                if (wy < lo || wy > hi) continue;
                for (int lz = 0; lz < 16; lz++) {
                    for (int lx = 0; lx < 16; lx++) {
                        BlockState s = sec.getBlockState(lx, ly, lz);
                        if (s.isAir()) continue;
                        Integer gi = lookup.get(s.getBlock());
                        if (gi == null) continue;
                        res.counts[gi]++;
                        if (res.found.size() < 256) {
                            res.found.add(new Found(new BlockPos(baseX + lx, wy, baseZ + lz), gi));
                        }
                    }
                }
            }
        }
        return res;
    }

    private void rebuildRender() {
        double px = mc.player.getX(), py = mc.player.getY(), pz = mc.player.getZ();
        double r2 = range.d() * range.d();
        List<Found> all = new ArrayList<>();
        for (ChunkResult cr : results.values()) {
            for (Found f : cr.found) {
                if (!groups.get(f.group).enabled.on()) continue;
                double dx = f.pos.getX() + 0.5 - px, dy = f.pos.getY() + 0.5 - py, dz = f.pos.getZ() + 0.5 - pz;
                if (dx * dx + dy * dy + dz * dz <= r2) all.add(f);
            }
        }
        all.sort(Comparator.comparingDouble(f -> {
            double dx = f.pos.getX() + 0.5 - px, dy = f.pos.getY() + 0.5 - py, dz = f.pos.getZ() + 0.5 - pz;
            return dx * dx + dy * dy + dz * dz;
        }));
        int cap = maxBoxes.i();
        render = all.size() > cap ? new ArrayList<>(all.subList(0, cap)) : all;
    }

    @Override
    public void onRender3D() {
        for (Found f : render) {
            Group g = groups.get(f.group);
            if (!g.enabled.on()) continue;
            Box b = new Box(f.pos);
            Render3D.espBox(b, g.rgb, mode.get(), fillAlpha.i(), width.f());
            if (tracers.on()) {
                Render3D.line(Render3D.tracerStart(), b.getCenter(), 0xFF000000 | g.rgb, Math.max(1.0f, width.f() * 0.5f));
            }
        }
        if (highlightChunks.on()) {
            double y = Render3D.cam().y - 1.4;
            for (Map.Entry<Long, ChunkResult> e : results.entrySet()) {
                if (e.getValue().total() == 0) continue;
                int cx = ChunkUtil.keyX(e.getKey()), cz = ChunkUtil.keyZ(e.getKey());
                double x0 = cx * 16.0, z0 = cz * 16.0, x1 = x0 + 16.0, z1 = z0 + 16.0;
                int argb = 0xFFFFFFFF;
                float w = Math.max(1.0f, width.f() * 0.5f);
                Render3D.line(x0, y, z0, x1, y, z0, argb, w);
                Render3D.line(x1, y, z0, x1, y, z1, argb, w);
                Render3D.line(x1, y, z1, x0, y, z1, argb, w);
                Render3D.line(x0, y, z1, x0, y, z0, argb, w);
            }
        }
    }

    @Override
    public void onHud(DrawContext ctx) {
        if (mc.player == null) return;
        List<String> lines = new ArrayList<>();
        if (!anyEnabled()) {
            lines.add("No block types selected");
        } else {
            lines.add("Scanned " + scannedThisPass + "/" + queuedThisPass + " chunks (" + results.size() + " cached)");
            long[] totals = new long[groups.size()];
            int[] chunksWith = new int[groups.size()];
            for (ChunkResult cr : results.values()) {
                for (int i = 0; i < totals.length; i++) {
                    totals[i] += cr.counts[i];
                    if (cr.counts[i] > 0) chunksWith[i]++;
                }
            }
            for (int i = 0; i < groups.size(); i++) {
                if (!groups.get(i).enabled.on()) continue;
                lines.add(groups.get(i).name + ": " + totals[i] + " in " + chunksWith[i] + " chunks");
            }
            List<Map.Entry<Long, ChunkResult>> top = new ArrayList<>(results.entrySet());
            top.removeIf(e -> e.getValue().total() == 0);
            top.sort((a, b) -> b.getValue().total() - a.getValue().total());
            int n = Math.min(top.size(), listSize.i());
            for (int i = 0; i < n; i++) {
                Map.Entry<Long, ChunkResult> e = top.get(i);
                int cx = ChunkUtil.keyX(e.getKey()), cz = ChunkUtil.keyZ(e.getKey());
                Vec3d c = new Vec3d(cx * 16.0 + 8.0, mc.player.getY(), cz * 16.0 + 8.0);
                lines.add(String.format(Locale.ROOT, "[%d,%d] %d hits at %d, %d (%.0fm)", cx, cz,
                        e.getValue().total(), (int) c.x, (int) c.z,
                        Math.sqrt((c.x - mc.player.getX()) * (c.x - mc.player.getX()) + (c.z - mc.player.getZ()) * (c.z - mc.player.getZ()))));
            }
        }
        Hud.draw(ctx, anchor.get(), "Chunk Scanner", lines, 0x00E5FF);
    }
}
