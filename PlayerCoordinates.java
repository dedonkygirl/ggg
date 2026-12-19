package dev.nexus.modules;

import dev.nexus.module.Category;
import dev.nexus.module.Module;
import dev.nexus.setting.BoolSetting;
import dev.nexus.setting.ColorSetting;
import dev.nexus.setting.ModeSetting;
import dev.nexus.setting.NumberSetting;
import dev.nexus.util.ChunkUtil;
import dev.nexus.util.Hud;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class PlayerCoordinates extends Module {
    private final NumberSetting decimals = add(new NumberSetting("Decimals", 1, 0, 3, 1));
    private final BoolSetting facing = add(new BoolSetting("Show Facing", true));
    private final BoolSetting chunk = add(new BoolSetting("Show Chunk", true));
    private final BoolSetting converted = add(new BoolSetting("Show Nether/Overworld Coords", true));
    private final BoolSetting biome = add(new BoolSetting("Show Biome", false));
    private final BoolSetting others = add(new BoolSetting("Show Other Players", true));
    private final NumberSetting maxOthers = add(new NumberSetting("Max Other Players", 5, 1, 20, 1));
    private final ColorSetting color = add(new ColorSetting("Color", 0x7CFC00));
    private final ModeSetting anchor = add(new ModeSetting("HUD Anchor", "Top Left", Hud.ANCHORS));

    public PlayerCoordinates() {
        super("Player Coordinates", "Shows your coordinates, facing, chunk, converted dimension coordinates and nearby players' coordinates.", Category.HUD);
    }

    private String fmt(double v) {
        return String.format(Locale.ROOT, "%." + decimals.i() + "f", v);
    }

    @Override
    public void onHud(DrawContext ctx) {
        if (mc.player == null || mc.world == null) return;
        List<String> lines = new ArrayList<>();
        double x = mc.player.getX(), y = mc.player.getY(), z = mc.player.getZ();
        lines.add("XYZ: " + fmt(x) + " / " + fmt(y) + " / " + fmt(z));
        String dim = ChunkUtil.dimension();
        if (converted.on()) {
            if (dim.endsWith("overworld")) {
                lines.add("Nether: " + fmt(x / 8.0) + " / " + fmt(z / 8.0));
            } else if (dim.endsWith("the_nether")) {
                lines.add("Overworld: " + fmt(x * 8.0) + " / " + fmt(z * 8.0));
            }
        }
        if (facing.on()) {
            float yaw = MathHelper.wrapDegrees(mc.player.getYaw());
            lines.add(String.format(Locale.ROOT, "Facing: %s (%.1f / %.1f)", mc.player.getHorizontalFacing().asString(),
                    yaw, mc.player.getPitch()));
        }
        if (chunk.on()) {
            int cx = mc.player.getBlockX() >> 4, cz = mc.player.getBlockZ() >> 4;
            lines.add("Chunk: " + cx + ", " + cz + "  (in-chunk " + (mc.player.getBlockX() & 15) + ", " + (mc.player.getBlockZ() & 15) + ")");
        }
        if (biome.on()) {
            BlockPos bp = mc.player.getBlockPos();
            String b = mc.world.getBiome(bp).getKey().map(k -> k.getValue().getPath()).orElse("unknown");
            lines.add("Biome: " + b);
        }
        lines.add("Dim: " + dim);
        if (others.on()) {
            List<PlayerEntity> list = new ArrayList<>();
            for (PlayerEntity p : mc.world.getPlayers()) {
                if (p != mc.player) list.add(p);
            }
            list.sort(Comparator.comparingDouble(p -> mc.player.squaredDistanceTo(p)));
            int n = Math.min(list.size(), maxOthers.i());
            for (int i = 0; i < n; i++) {
                PlayerEntity p = list.get(i);
                lines.add(String.format(Locale.ROOT, "%s: %s / %s / %s (%.0fm)", p.getName().getString(),
                        fmt(p.getX()), fmt(p.getY()), fmt(p.getZ()), mc.player.distanceTo(p)));
            }
        }
        Hud.draw(ctx, anchor.get(), "Coordinates", lines, color.rgb());
    }
}
