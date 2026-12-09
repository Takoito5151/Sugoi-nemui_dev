package dev.nemui.sugoi.dream.terrain.impl;

import dev.nemui.sugoi.dream.terrain.DreamColumn;
import dev.nemui.sugoi.dream.terrain.DreamGenContext;
import dev.nemui.sugoi.dream.terrain.DreamTerrain;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * "overworld_like": 通常の地上世界に似た、起伏のある丘と海の地形。
 * <p>
 * カオス値が高いほど丘の高低差と細かい凹凸が大きくなる。
 * バニラの木や花は生成する(useVanillaBiomeFeatures = true)。
 */
public final class OverworldLikeTerrain implements DreamTerrain {
    private static final int BASE_Y = 66;
    private static final int SEA_LEVEL = 62;

    private static final BlockState STONE = Blocks.STONE.defaultBlockState();
    private static final BlockState DIRT = Blocks.DIRT.defaultBlockState();
    private static final BlockState GRASS = Blocks.GRASS_BLOCK.defaultBlockState();
    private static final BlockState SAND = Blocks.SAND.defaultBlockState();
    private static final BlockState WATER = Blocks.WATER.defaultBlockState();
    private static final BlockState BEDROCK = Blocks.BEDROCK.defaultBlockState();

    @Override
    public int surfaceY(DreamGenContext ctx, int x, int z) {
        double chaos = ctx.chaos01();
        // 広い丘 + 細かい凹凸。カオスが高いほど振れ幅(amplitude / roughness)が増える
        double broad = ctx.noise().fbm2(x, z, 160.0, 4);
        double detail = ctx.noise().fbm2(x + 4096, z - 4096, 28.0, 3);
        double amplitude = 8.0 + 56.0 * chaos;
        double roughness = 2.0 + 10.0 * chaos;
        int h = BASE_Y + (int) Math.round(broad * amplitude + detail * roughness);
        return Mth.clamp(h, ctx.minY() + 8, ctx.maxY() - 16);
    }

    @Override
    public void fillColumn(DreamGenContext ctx, int x, int z, DreamColumn col) {
        int h = surfaceY(ctx, x, z);
        int minY = ctx.minY();
        col.set(minY, BEDROCK);
        col.fill(minY + 1, h - 4, STONE);
        col.fill(Math.max(minY + 1, h - 3), h - 1, DIRT);
        if (h < SEA_LEVEL) {
            // 海面より低い場所は砂地 + 水で満たす
            col.set(h, SAND);
            col.fill(h + 1, SEA_LEVEL, WATER);
        } else {
            col.set(h, GRASS);
        }
    }

    @Override
    public boolean useVanillaBiomeFeatures() {
        return true;
    }

    @Override
    public int seaLevel() {
        return SEA_LEVEL;
    }

    @Override
    public BlockPos spawnPos(DreamGenContext ctx) {
        // 原点が海の下なら水面に出す
        return new BlockPos(0, Math.max(surfaceY(ctx, 0, 0), SEA_LEVEL) + 1, 0);
    }
}
