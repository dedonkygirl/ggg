package dev.nexus.modules;

import dev.nexus.module.Category;
import dev.nexus.module.Module;
import dev.nexus.setting.BoolSetting;
import dev.nexus.setting.ColorSetting;
import dev.nexus.setting.DynamicListSetting;
import dev.nexus.setting.ModeSetting;
import dev.nexus.setting.NumberSetting;
import dev.nexus.util.ChunkUtil;
import dev.nexus.util.Hud;
import dev.nexus.util.Render3D;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Follows one player: draws their path, remembers where they were last seen, and shows live stats. */
public class PlayerTracker extends Module {
    private static final String NEAREST = "Nearest";
    private static final String[] COMPASS = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};

    private final DynamicListSetting target = add(new DynamicListSetting("Target (tap to cycle)", NEAREST, this::options));
    private final NumberSetting trailLength = add(new NumberSetting("Trail Length (ticks)", 600, 20, 3000, 20));
    private final BoolSetting showTrail = add(new BoolSetting("Show Trail", true));
    private final BoolSetting showLast = add(new BoolSetting("Show Last Known Position", true));
    private final BoolSetting tracer = add(new BoolSetting("Tracer", true));
    private final ModeSetting mode = add(new ModeSetting("Box Mode", "Outline", "Outline", "Fill", "Both"));
    private final ColorSetting color = add(new ColorSetting("Color", 0xFF9500));
    private final NumberSetting width = add(new NumberSetting("Line Width", 2.0, 1.0, 6.0, 0.5));
    private final ModeSetting anchor = add(new ModeSetting("HUD Anchor", "Top Right", Hud.ANCHORS));

    private final ArrayDeque<Vec3d> trail = new ArrayDeque<>();
    private final ArrayDeque<Vec3d> recent = new ArrayDeque<>();
    private UUID lockedId;
    private String lockedName = "";
    private String lastTargetSetting = "";
    private String dim = "";
    private Vec3d lastPos;
    private Vec3d lastBox;
    private long lastSeenTick = -1;
    private boolean visible;
    private double speed;

    public PlayerTracker() {
        super("Player Tracker", "Follows a chosen player: trail, last-known position, bearing, speed.", Category.PLAYER);
    }

    private List<String> options() {
        List<String> names = new ArrayList<>();
        names.add(NEAREST);
        if (mc.getNetworkHandler() != null && mc.player != null) {
            List<String> online = new ArrayList<>();
            String me = mc.player.getName().getString();
            for (PlayerListEntry e : mc.getNetworkHandler().getPlayerList()) {
                String n = e.getProfile().getName();
                if (!n.equals(me)) online.add(n);
            }
            Collections.sort(online, String.CASE_INSENSITIVE_ORDER);
            names.addAll(online);
        }
        return names;
    }

    private void clearAll() {
        trail.clear();
        recent.clear();
        lockedId = null;
        lockedName = "";
        lastPos = null;
        lastBox = null;
        lastSeenTick = -1;
        visible = false;
        speed = 0;
        dim = "";
    }

    @Override
    protected void onEnable() {
        clearAll();
    }

    @Override
    public void onDisconnect() {
        clearAll();
    }

    private PlayerEntity resolve() {
        String want = target.get();
        if (!want.equals(lastTargetSetting)) {
            clearAll();
            lastTargetSetting = want;
        }
        if (want.equals(NEAREST)) {
            if (lockedId != null) {
                PlayerEntity p = mc.world.getPlayerByUuid(lockedId);
                if (p != null && p != mc.player) return p;
            }
            PlayerEntity best = null;
            double bd = Double.MAX_VALUE;
            for (PlayerEntity p : mc.world.getPlayers()) {
                if (p == mc.player) continue;
                double d = mc.player.squaredDistanceTo(p);
                if (d < bd) {
                    bd = d;
                    best = p;
                }
            }
            if (best != null && !best.getUuid().equals(lockedId)) {
                trail.clear();
                recent.clear();
                lockedId = best.getUuid();
            }
            return best;
        }
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p != mc.player && p.getName().getString().equalsIgnoreCase(want)) return p;
        }
        return null;
    }

    @Override
    public void onTick() {
        PlayerEntity p = resolve();
        if (p == null) {
            visible = false;
            return;
        }
        visible = true;
        lockedName = p.getName().getString();
        String d = ChunkUtil.dimension();
        if (!d.equals(dim)) {
            trail.clear();
            recent.clear();
            dim = d;
        }
        Vec3d pos = p.getPos();
        if (lastPos == null || pos.squaredDistanceTo(lastPos) > 0.0025) {
            trail.addLast(pos);
            while (trail.size() > trailLength.i()) trail.pollFirst();
        }
        lastPos = pos;
        lastBox = pos;
        lastSeenTick = mc.world.getTime();
        recent.addLast(pos);
        while (recent.size() > 11) recent.pollFirst();
        if (recent.size() >= 2) {
            Vec3d a = recent.peekFirst();
            Vec3d b = recent.peekLast();
            double dx = b.x - a.x, dz = b.z - a.z;
            speed = Math.sqrt(dx * dx + dz * dz) / ((recent.size() - 1) / 20.0);
        }
    }

    @Override
    public void onRender3D() {
        float td = mc.getRenderTickCounter().getTickDelta(false);
        int rgb = color.rgb();
        if (showTrail.on() && trail.size() > 1) {
            Vec3d prev = null;
            for (Vec3d v : trail) {
                if (prev != null) Render3D.line(prev, v, color.argb(200), Math.max(1.0f, width.f() * 0.75f));
                prev = v;
            }
        }
        PlayerEntity p = visible && lockedName != null ? findLive() : null;
        if (p != null) {
            Vec3d lp = p.getLerpedPos(td);
            Box bb = p.getBoundingBox().offset(lp.subtract(p.getPos()));
            Render3D.espBox(bb, rgb, mode.get(), 50, width.f());
            if (tracer.on()) Render3D.line(Render3D.tracerStart(), bb.getCenter(), color.argb(255), Math.max(1.0f, width.f() * 0.5f));
            Render3D.label(new Vec3d(lp.x, bb.maxY + 0.8, lp.z), "TRACKED: " + lockedName, rgb, 0.025f);
        } else if (showLast.on() && lastBox != null) {
            Box ghost = new Box(lastBox.x - 0.3, lastBox.y, lastBox.z - 0.3, lastBox.x + 0.3, lastBox.y + 1.8, lastBox.z + 0.3);
            Render3D.outlineBox(ghost, 0x99000000 | rgb, width.f());
            long ago = lastSeenTick < 0 ? 0 : (mc.world.getTime() - lastSeenTick) / 20;
            Render3D.label(new Vec3d(lastBox.x, lastBox.y + 2.3, lastBox.z),
                    lockedName + " last seen " + ago + "s ago", rgb, 0.025f);
            if (tracer.on()) Render3D.line(Render3D.tracerStart(), ghost.getCenter(), color.argb(120), Math.max(1.0f, width.f() * 0.5f));
        }
    }

    private PlayerEntity findLive() {
        if (target.get().equals(NEAREST)) {
            return lockedId == null ? null : mc.world.getPlayerByUuid(lockedId);
        }
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p != mc.player && p.getName().getString().equalsIgnoreCase(target.get())) return p;
        }
        return null;
    }

    @Override
    public void onHud(DrawContext ctx) {
        if (mc.player == null) return;
        List<String> lines = new ArrayList<>();
        String want = target.get();
        if (lastBox == null) {
            lines.add("Target: " + want);
            lines.add("Waiting for player in range...");
            Hud.draw(ctx, anchor.get(), "Player Tracker", lines, color.rgb());
            return;
        }
        Vec3d me = mc.player.getPos();
        double dx = lastBox.x - me.x, dz = lastBox.z - me.z;
        double dist = me.distanceTo(lastBox);
        float yawTo = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float rel = MathHelper.wrapDegrees(yawTo - mc.player.getYaw());
        int idx = Math.floorMod(Math.round(MathHelper.wrapDegrees(yawTo) / 45.0f) + 8, 8);
        String relText = Math.abs(rel) < 5 ? "ahead" : String.format(Locale.ROOT, "%.0f\u00B0 %s", Math.abs(rel), rel > 0 ? "right" : "left");
        lines.add("Target: " + lockedName);
        lines.add(String.format(Locale.ROOT, "Pos: %d, %d, %d", (int) Math.floor(lastBox.x), (int) Math.floor(lastBox.y), (int) Math.floor(lastBox.z)));
        lines.add(String.format(Locale.ROOT, "Dist: %.1fm  Dir: %s (%s)", dist, COMPASS[idx], relText));
        if (visible) {
            lines.add(String.format(Locale.ROOT, "Speed: %.1f b/s", speed));
            lines.add("Status: in range");
        } else {
            long ago = lastSeenTick < 0 ? 0 : (mc.world.getTime() - lastSeenTick) / 20;
            lines.add("Status: out of range (last seen " + ago + "s ago)");
        }
        lines.add("Dim: " + dim);
        Hud.draw(ctx, anchor.get(), "Player Tracker", lines, color.rgb());
    }
}
