package dev.nemui.sugoi.dream.terrain.impl;

import dev.nemui.sugoi.dream.terrain.DreamColumn;
import dev.nemui.sugoi.dream.terrain.DreamGenContext;
import dev.nemui.sugoi.dream.terrain.DreamTerrain;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * "flat_void": 何もない虚無。原点にだけ小さな足場がある。
 * <p>
 * 「建造物だけを浮かべる」ような夢のベースにも使える。
 */
public final class FlatVoidTerrain implements DreamTerrain {
    private static final int PLATFORM_Y = 64;
    private static final int RADIUS = 7;

    private static final BlockState GRASS = Blocks.GRASS_BLOCK.defaultBlockState();
    private static final BlockState DIRT = Blocks.DIRT.defaultBlockState();

    private static boolean onPlatform(int x, int z) {
        return Math.abs(x) <= RADIUS && Math.abs(z) <= RADIUS;
    }

    @Override
    public void fillColumn(DreamGenContext ctx, int x, int z, DreamColumn col) {
        if (!onPlatform(x, z)) return;
        col.fill(PLATFORM_Y - 2, PLATFORM_Y - 1, DIRT);
        col.set(PLATFORM_Y, GRASS);
    }

    @Override
    public int surfaceY(DreamGenContext ctx, int x, int z) {
        return onPlatform(x, z) ? PLATFORM_Y : ctx.minY() - 1;
    }

    @Override
    public ResourceKey<Biome> biome() {
        return Biomes.THE_VOID;
    }

    @Override
    public BlockPos spawnPos(DreamGenContext ctx) {
        return new BlockPos(0, PLATFORM_Y + 1, 0);
    }
}
