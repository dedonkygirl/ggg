package dev.nexus.module;

import dev.nexus.NexusClient;
import dev.nexus.modules.ChestEsp;
import dev.nexus.modules.ChunkBorderEsp;
import dev.nexus.modules.ChunkFinder;
import dev.nexus.modules.ChunkScanner;
import dev.nexus.modules.DistanceDisplay;
import dev.nexus.modules.Freecam;
import dev.nexus.modules.Fullbright;
import dev.nexus.modules.LoadedChunkFinder;
import dev.nexus.modules.PlayerCoordinates;
import dev.nexus.modules.PlayerEsp;
import dev.nexus.modules.PlayerFinder;
import dev.nexus.modules.PlayerTracker;
import dev.nexus.modules.ShulkerEsp;
import dev.nexus.modules.SpawnerEsp;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ModuleManager {
    private static final List<Module> MODULES = new ArrayList<>();
    private static final Set<Module> FAILED_LOGGED = new HashSet<>();

    private ModuleManager() {
    }

    public static void init() {
        MODULES.clear();
        MODULES.add(new PlayerEsp());
        MODULES.add(new ChestEsp());
        MODULES.add(new ShulkerEsp());
        MODULES.add(new SpawnerEsp());
        MODULES.add(new Freecam());
        MODULES.add(new Fullbright());
        MODULES.add(new ChunkBorderEsp());
        MODULES.add(new ChunkFinder());
        MODULES.add(new ChunkScanner());
        MODULES.add(new LoadedChunkFinder());
        MODULES.add(new PlayerFinder());
        MODULES.add(new PlayerTracker());
        MODULES.add(new PlayerCoordinates());
        MODULES.add(new DistanceDisplay());
    }

    public static List<Module> all() {
        return Collections.unmodifiableList(MODULES);
    }

    public static List<Module> byCategory(Category c) {
        List<Module> out = new ArrayList<>();
        for (Module m : MODULES) {
            if (m.category == c) out.add(m);
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    public static <T extends Module> T get(Class<T> cls) {
        for (Module m : MODULES) {
            if (m.getClass() == cls) return (T) m;
        }
        return null;
    }

    public static Module find(String name) {
        String n = name.replace(" ", "").replace("_", "").toLowerCase();
        for (Module m : MODULES) {
            if (m.name.replace(" ", "").toLowerCase().equals(n)) return m;
        }
        return null;
    }

    public static boolean needsBlockEntities() {
        for (Module m : MODULES) {
            if (!m.isEnabled()) continue;
            if (m instanceof ChestEsp || m instanceof ShulkerEsp || m instanceof SpawnerEsp
                    || m instanceof ChunkFinder || m instanceof DistanceDisplay) {
                return true;
            }
        }
        return false;
    }

    /** Called when a module throws: disable it so one bug can never crash the game loop. */
    public static void fail(Module m, Throwable t) {
        if (FAILED_LOGGED.add(m)) {
            NexusClient.LOG.error("Module {} failed and was disabled", m.name, t);
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (m.isEnabled()) m.setEnabled(false);
        if (mc.player != null) {
            mc.player.sendMessage(Text.literal("[Nexus] " + m.name + " crashed and was disabled (see log)."), false);
        }
    }

    public static void tick() {
        for (Module m : new ArrayList<>(MODULES)) {
            if (!m.isEnabled()) continue;
            try {
                m.onTick();
            } catch (Throwable t) {
                fail(m, t);
            }
        }
    }

    public static void render3D() {
        for (Module m : MODULES) {
            if (!m.isEnabled()) continue;
            try {
                m.onRender3D();
            } catch (Throwable t) {
                fail(m, t);
            }
        }
    }

    public static void renderHud(DrawContext ctx) {
        for (Module m : MODULES) {
            if (!m.isEnabled()) continue;
            try {
                m.onHud(ctx);
            } catch (Throwable t) {
                fail(m, t);
            }
        }
    }

    public static void disconnect() {
        for (Module m : MODULES) {
            try {
                m.onDisconnect();
            } catch (Throwable t) {
                NexusClient.LOG.error("onDisconnect failed for {}", m.name, t);
            }
        }
    }

    public static void shutdown() {
        for (Module m : MODULES) {
            try {
                m.onShutdown();
            } catch (Throwable t) {
                NexusClient.LOG.error("onShutdown failed for {}", m.name, t);
            }
        }
    }

    /** Polls module keybinds (edge triggered). Ignored while a screen is open. */
    public static void pollKeybinds(MinecraftClient mc) {
        long handle = mc.getWindow().getHandle();
        for (Module m : MODULES) {
            int key = m.key();
            if (key < 0) {
                m.keyDown = false;
                continue;
            }
            boolean down = InputUtil.isKeyPressed(handle, key);
            if (down && !m.keyDown && mc.currentScreen == null) {
                m.toggle();
                mc.inGameHud.setOverlayMessage(Text.literal(m.name + ": " + (m.isEnabled() ? "ON" : "OFF")), false);
            }
            m.keyDown = down;
        }
    }
}
