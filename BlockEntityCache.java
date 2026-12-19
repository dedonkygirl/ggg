package dev.nexus.util;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.DispenserBlockEntity;
import net.minecraft.block.entity.EnderChestBlockEntity;
import net.minecraft.block.entity.HopperBlockEntity;
import net.minecraft.block.entity.MobSpawnerBlockEntity;
import net.minecraft.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.block.entity.TrappedChestBlockEntity;
import net.minecraft.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.util.DyeColor;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.List;

/** Periodically classifies every loaded block entity so several modules can share one scan. */
public final class BlockEntityCache {
    public enum Kind {
        CHEST("Chest"), TRAPPED_CHEST("Trapped Chest"), ENDER_CHEST("Ender Chest"), BARREL("Barrel"),
        SHULKER_BOX("Shulker Box"), SPAWNER("Spawner"), TRIAL_SPAWNER("Trial Spawner"),
        HOPPER("Hopper"), FURNACE("Furnace"), DISPENSER("Dispenser");

        public final String label;

        Kind(String label) {
            this.label = label;
        }
    }

    public static final class Entry {
        public final BlockPos pos;
        public final Kind kind;
        public final Box box;
        /** Dye colour RGB for shulker boxes, or -1. */
        public final int dyeRgb;
        /** Extra text (e.g. spawner mob name). */
        public final String info;

        Entry(BlockPos pos, Kind kind, Box box, int dyeRgb, String info) {
            this.pos = pos;
            this.kind = kind;
            this.box = box;
            this.dyeRgb = dyeRgb;
            this.info = info;
        }
    }

    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static List<Entry> entries = List.of();
    private static int counter;

    private BlockEntityCache() {
    }

    public static List<Entry> entries() {
        return entries;
    }

    public static void clear() {
        entries = List.of();
    }

    public static void tick(boolean needed) {
        if (!needed || mc.world == null || mc.player == null) {
            if (!needed) entries = List.of();
            return;
        }
        if (counter++ % 10 != 0) return;
        ClientWorld world = mc.world;
        List<Entry> out = new ArrayList<>();
        for (WorldChunk chunk : ChunkUtil.loadedChunks(ChunkUtil.viewDistance() + 1)) {
            for (BlockEntity be : chunk.getBlockEntities().values()) {
                Kind kind = classify(be);
                if (kind == null) continue;
                BlockPos pos = be.getPos();
                Box box = boxFor(world, pos);
                int dye = -1;
                String info = "";
                if (be instanceof ShulkerBoxBlockEntity sb) {
                    DyeColor c = sb.getColor();
                    if (c != null) dye = c.getFireworkColor() & 0xFFFFFF;
                } else if (be instanceof MobSpawnerBlockEntity sp) {
                    info = spawnerMob(world, sp);
                } else if (be instanceof TrialSpawnerBlockEntity) {
                    info = "Trial";
                }
                out.add(new Entry(pos.toImmutable(), kind, box, dye, info));
            }
        }
        entries = out;
    }

    private static Kind classify(BlockEntity be) {
        if (be instanceof TrappedChestBlockEntity) return Kind.TRAPPED_CHEST;
        if (be instanceof ChestBlockEntity) return Kind.CHEST;
        if (be instanceof EnderChestBlockEntity) return Kind.ENDER_CHEST;
        if (be instanceof BarrelBlockEntity) return Kind.BARREL;
        if (be instanceof ShulkerBoxBlockEntity) return Kind.SHULKER_BOX;
        if (be instanceof MobSpawnerBlockEntity) return Kind.SPAWNER;
        if (be instanceof TrialSpawnerBlockEntity) return Kind.TRIAL_SPAWNER;
        if (be instanceof HopperBlockEntity) return Kind.HOPPER;
        if (be instanceof AbstractFurnaceBlockEntity) return Kind.FURNACE;
        if (be instanceof DispenserBlockEntity) return Kind.DISPENSER;
        return null;
    }

    private static Box boxFor(ClientWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        VoxelShape shape = state.getOutlineShape(world, pos);
        if (shape.isEmpty()) return new Box(pos);
        return shape.getBoundingBox().offset(pos);
    }

    private static String spawnerMob(ClientWorld world, MobSpawnerBlockEntity sp) {
        try {
            NbtCompound nbt = sp.createNbt(world.getRegistryManager());
            String id = nbt.getCompound("SpawnData").getCompound("entity").getString("id");
            if (id.isEmpty()) return "Unknown";
            Identifier ident = Identifier.tryParse(id);
            if (ident == null) return id;
            return Registries.ENTITY_TYPE.get(ident).getName().getString();
        } catch (Throwable t) {
            return "Unknown";
        }
    }
}
