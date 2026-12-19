package dev.nexus.modules;

import dev.nexus.module.Category;
import dev.nexus.module.Module;
import dev.nexus.setting.BoolSetting;
import dev.nexus.setting.ColorSetting;
import dev.nexus.setting.ModeSetting;
import dev.nexus.setting.NumberSetting;
import dev.nexus.util.Hud;
import dev.nexus.util.Render3D;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Lists every player the client knows about, with coordinates for those in range. */
public class PlayerFinder extends Module {
    private final BoolSetting listOutOfRange = add(new BoolSetting("List Out-Of-Range Players", true));
    private final NumberSetting maxEntries = add(new NumberSetting("Max Entries", 8, 1, 30, 1));
    private final BoolSetting tracers = add(new BoolSetting("Tracers", true));
    private final BoolSetting nearestOnly = add(new BoolSetting("Tracer Nearest Only", false));
    private final ColorSetting color = add(new ColorSetting("Color", 0x0A84FF));
    private final NumberSetting width = add(new NumberSetting("Line Width", 1.5, 1.0, 6.0, 0.5));
    private final BoolSetting alerts = add(new BoolSetting("Chat Alerts (enter/leave range)", true));
    private final ModeSetting anchor = add(new ModeSetting("HUD Anchor", "Top Right", Hud.ANCHORS));

    private final Map<UUID, String> inRange = new HashMap<>();
    private final List<PlayerEntity> sorted = new ArrayList<>();
    private int tick;

    public PlayerFinder() {
        super("Player Finder", "Lists every player in your tab list and shows exact coordinates for those within render range.", Category.PLAYER);
    }

    @Override
    protected void onEnable() {
        inRange.clear();
        sorted.clear();
        tick = 0;
    }

    @Override
    public void onDisconnect() {
        inRange.clear();
        sorted.clear();
    }

    @Override
    public void onTick() {
        sorted.clear();
        Map<UUID, String> now = new HashMap<>();
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p == mc.player) continue;
            sorted.add(p);
            now.put(p.getUuid(), p.getName().getString());
        }
        sorted.sort(Comparator.comparingDouble(p -> mc.player.squaredDistanceTo(p)));
        if (alerts.on() && tick++ > 20) {
            for (Map.Entry<UUID, String> e : now.entrySet()) {
                if (!inRange.containsKey(e.getKey())) {
                    PlayerEntity p = mc.world.getPlayerByUuid(e.getKey());
                    String where = p == null ? "" : String.format(Locale.ROOT, " at %d, %d, %d",
                            p.getBlockX(), p.getBlockY(), p.getBlockZ());
                    chat("\u00A7b" + e.getValue() + "\u00A7r entered range" + where);
                }
            }
            for (Map.Entry<UUID, String> e : inRange.entrySet()) {
                if (!now.containsKey(e.getKey())) {
                    chat("\u00A7b" + e.getValue() + "\u00A7r left range");
                }
            }
        }
        inRange.clear();
        inRange.putAll(now);
    }

    private void chat(String msg) {
        mc.inGameHud.getChatHud().addMessage(Text.literal("[Nexus] " + msg));
    }

    @Override
    public void onRender3D() {
        if (!tracers.on()) return;
        float td = mc.getRenderTickCounter().getTickDelta(false);
        int n = 0;
        for (PlayerEntity p : sorted) {
            Vec3d c = p.getLerpedPos(td).add(0, p.getHeight() * 0.5, 0);
            Render3D.line(Render3D.tracerStart(), c, color.argb(255), width.f());
            if (nearestOnly.on() && ++n >= 1) break;
        }
    }

    @Override
    public void onHud(DrawContext ctx) {
        if (mc.player == null || mc.getNetworkHandler() == null) return;
        List<String> lines = new ArrayList<>();
        int max = maxEntries.i();
        Set<String> shown = new HashSet<>();
        for (PlayerEntity p : sorted) {
            if (lines.size() >= max) break;
            String name = p.getName().getString();
            shown.add(name);
            lines.add(String.format(Locale.ROOT, "%s  %.0fm  (%d, %d, %d)", name, mc.player.distanceTo(p),
                    p.getBlockX(), p.getBlockY(), p.getBlockZ()));
        }
        int visible = sorted.size();
        int others = 0;
        if (listOutOfRange.on()) {
            for (PlayerListEntry entry : mc.getNetworkHandler().getPlayerList()) {
                String name = entry.getProfile().getName();
                if (name.equals(mc.player.getName().getString()) || shown.contains(name)) continue;
                boolean loaded = false;
                for (PlayerEntity p : sorted) {
                    if (p.getName().getString().equals(name)) {
                        loaded = true;
                        break;
                    }
                }
                if (loaded) continue;
                others++;
                if (lines.size() < max) lines.add(name + "  (out of range)");
            }
        }
        if (visible + others > lines.size()) lines.add("... +" + (visible + others - lines.size()) + " more");
        if (lines.isEmpty()) lines.add("No other players");
        Hud.draw(ctx, anchor.get(), "Players (" + visible + " nearby, " + others + " far)", lines, color.rgb());
    }
}
