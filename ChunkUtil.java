package dev.nexus.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.List;

public final class ChunkUtil {
    private static final MinecraftClient mc = MinecraftClient.getInstance();

    private ChunkUtil() {
    }

    public static int viewDistance() {
        return mc.options.getClampedViewDistance();
    }

    public static int playerChunkX() {
        return mc.player.getBlockX() >> 4;
    }

    public static int playerChunkZ() {
        return mc.player.getBlockZ() >> 4;
    }

    public static boolean isLoaded(int cx, int cz) {
        ClientWorld w = mc.world;
        return w != null && w.getChunkManager().getWorldChunk(cx, cz) != null;
    }

    public static WorldChunk chunk(int cx, int cz) {
        ClientWorld w = mc.world;
        return w == null ? null : w.getChunkManager().getWorldChunk(cx, cz);
    }

    /** All loaded chunks within a square radius (in chunks) around the player. */
    public static List<WorldChunk> loadedChunks(int radius) {
        List<WorldChunk> out = new ArrayList<>();
        if (mc.world == null || mc.player == null) return out;
        int pcx = playerChunkX();
        int pcz = playerChunkZ();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                WorldChunk c = chunk(pcx + dx, pcz + dz);
                if (c != null) out.add(c);
            }
        }
        return out;
    }

    public static long key(int cx, int cz) {
        return ((long) cx & 0xFFFFFFFFL) | (((long) cz & 0xFFFFFFFFL) << 32);
    }

    public static int keyX(long key) {
        return (int) (key & 0xFFFFFFFFL);
    }

    public static int keyZ(long key) {
        return (int) ((key >>> 32) & 0xFFFFFFFFL);
    }

    public static String dimension() {
        return mc.world == null ? "none" : mc.world.getRegistryKey().getValue().toString();
    }
}
