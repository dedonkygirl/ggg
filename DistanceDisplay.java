package dev.nexus.modules;

import dev.nexus.module.Category;
import dev.nexus.module.Module;
import dev.nexus.setting.BoolSetting;
import dev.nexus.setting.ColorSetting;
import dev.nexus.setting.ModeSetting;
import dev.nexus.setting.NumberSetting;
import dev.nexus.util.BlockEntityCache;
import dev.nexus.util.Hud;
import dev.nexus.util.Render3D;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class DistanceDisplay extends Module {
    private final BoolSetting players = add(new BoolSetting("Players", true));
    private final BoolSetting hostiles = add(new BoolSetting("Hostile Mobs", true));
    private final BoolSetting passives = add(new BoolSetting("Passive Mobs", false));
    private final BoolSetting items = add(new BoolSetting("Dropped Items", false));
    private final BoolSetting storage = add(new BoolSetting("Chests/Shulkers/Spawners", true));
    private final NumberSetting range = add(new NumberSetting("Range", 64, 8, 256, 8));
    private final NumberSetting maxLabels = add(new NumberSetting("Max Labels", 20, 3, 60, 1));
    private final ColorSetting color = add(new ColorSetting("Label Color", 0xFFFFFF));
    private final BoolSetting lookingAt = add(new BoolSetting("HUD: Looking At", true));
    private final NumberSetting lookRange = add(new NumberSetting("Look Range", 100, 8, 256, 4));
    private final ModeSetting anchor = add(new ModeSetting("HUD Anchor", "Bottom Right", Hud.ANCHORS));

    private static final class Target {
        final Vec3d pos;
        final String text;
        final double dist;

        Target(Vec3d pos, String text, double dist) {
            this.pos = pos;
            this.text = text;
            this.dist = dist;
        }
    }

    public DistanceDisplay() {
        super("Distance Display", "Shows the distance to players, mobs, storage blocks and whatever you are looking at.", Category.HUD);
    }

    @Override
    public void onRender3D() {
        double r2 = range.d() * range.d();
        float td = mc.getRenderTickCounter().getTickDelta(false);
        Vec3d me = mc.player.getPos();
        List<Target> targets = new ArrayList<>();
        for (Entity e : mc.world.getEntities()) {
            if (e == mc.player) continue;
            boolean ok = (players.on() && e instanceof PlayerEntity)
                    || (hostiles.on() && e instanceof Monster)
                    || (passives.on() && e instanceof PassiveEntity)
                    || (items.on() && e instanceof ItemEntity);
            if (!ok) continue;
            double d2 = mc.player.squaredDistanceTo(e);
            if (d2 > r2) continue;
            Vec3d lp = e.getLerpedPos(td);
            String name = e instanceof ItemEntity ie ? ie.getStack().getName().getString() : e.getName().getString();
            targets.add(new Target(new Vec3d(lp.x, lp.y + e.getHeight() + 0.3, lp.z),
                    String.format(Locale.ROOT, "%s %.1fm", name, Math.sqrt(d2)), d2));
        }
        if (storage.on()) {
            for (BlockEntityCache.Entry e : BlockEntityCache.entries()) {
                if (e.kind == BlockEntityCache.Kind.HOPPER || e.kind == BlockEntityCache.Kind.FURNACE
                        || e.kind == BlockEntityCache.Kind.DISPENSER) continue;
                Vec3d c = e.box.getCenter();
                double d2 = me.squaredDistanceTo(c);
                if (d2 > r2) continue;
                targets.add(new Target(new Vec3d(c.x, e.box.maxY + 0.4, c.z),
                        String.format(Locale.ROOT, "%s %.1fm", e.kind.label, Math.sqrt(d2)), d2));
            }
        }
        targets.sort(Comparator.comparingDouble(t -> t.dist));
        int n = Math.min(targets.size(), maxLabels.i());
        for (int i = 0; i < n; i++) {
            Target t = targets.get(i);
            Render3D.label(t.pos, t.text, color.rgb(), 0.02f);
        }
    }

    @Override
    public void onHud(DrawContext ctx) {
        if (!lookingAt.on() || mc.player == null || mc.world == null) return;
        float td = mc.getRenderTickCounter().getTickDelta(false);
        Vec3d eye = mc.player.getCameraPosVec(td);
        String line = null;
        HitResult ch = mc.crosshairTarget;
        if (ch instanceof EntityHitResult ehr) {
            line = ehr.getEntity().getName().getString() + "  " + String.format(Locale.ROOT, "%.1fm", eye.distanceTo(ehr.getPos()));
        } else {
            HitResult hr = mc.player.raycast(lookRange.d(), td, false);
            if (hr instanceof BlockHitResult bhr && hr.getType() == HitResult.Type.BLOCK) {
                String name = mc.world.getBlockState(bhr.getBlockPos()).getBlock().getName().getString();
                line = name + "  " + String.format(Locale.ROOT, "%.1fm", eye.distanceTo(bhr.getPos()))
                        + "  (" + bhr.getBlockPos().getX() + ", " + bhr.getBlockPos().getY() + ", " + bhr.getBlockPos().getZ() + ")";
            }
        }
        List<String> lines = new ArrayList<>();
        lines.add(line == null ? "Nothing in range" : line);
        Hud.draw(ctx, anchor.get(), "Looking At", lines, color.rgb());
    }
}
