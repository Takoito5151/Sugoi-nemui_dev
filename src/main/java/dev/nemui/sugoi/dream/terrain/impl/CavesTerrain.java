package dev.nemui.sugoi.dream.terrain.impl;

import dev.nemui.sugoi.dream.terrain.DreamColumn;
import dev.nemui.sugoi.dream.terrain.DreamGenContext;
import dev.nemui.sugoi.dream.terrain.DreamTerrain;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * "caves": 地下が洞窟だらけの世界。地表はなだらかな丘で、その下に細い洞窟と大空洞が走る。
 * <p>
 * カオス値が高いほど洞窟が太く、大空洞が増える。
 * 地表から4ブロックより浅い部分は掘らないので、地表が崩れて穴だらけになることはない。
 * (スポーンは地表。洞窟内スポーンにしたい場合は spawnPos を上書きする。)
 */
public final class CavesTerrain implements DreamTerrain {
    private static final int BASE_Y = 70;

    private static final BlockState STONE = Blocks.STONE.defaultBlockState();
    private static final BlockState DEEPSLATE = Blocks.DEEPSLATE.defaultBlockState();
    private static final BlockState DIRT = Blocks.DIRT.defaultBlockState();
    private static final BlockState GRASS = Blocks.GRASS_BLOCK.defaultBlockState();
    private static final BlockState LAVA = Blocks.LAVA.defaultBlockState();
    private static final BlockState BEDROCK = Blocks.BEDROCK.defaultBlockState();

    @Override
    public int surfaceY(DreamGenContext ctx, int x, int z) {
        double n = ctx.noise().fbm2(x, z, 96.0, 4);
        int h = BASE_Y + (int) Math.round(n * (6.0 + 30.0 * ctx.chaos01()));
        return Mth.clamp(h, ctx.minY() + 16, ctx.maxY() - 16);
    }

    /**
     * (x,y,z) が洞窟(くり抜く場所)なら true。
     */
    private static boolean isCave(DreamGenContext ctx, int x, int y, int z) {
        double chaos = ctx.chaos01();
        // 2つのノイズがどちらも0付近の場所 = 細長いトンネル状になる
        double a = ctx.noise().fbm3(x, y * 1.4, z, 38.0, 2);
        double b = ctx.noise().fbm3(x + 1234, y * 1.4, z - 1234, 38.0, 2);
        double thickness = 0.03 + 0.07 * chaos;
        if (a * a + b * b < thickness) return true;
        // 大空洞
        double cavern = ctx.noise().fbm3(x, y * 2.0, z, 110.0, 2);
        return cavern > 0.62 - 0.2 * chaos;
    }

    @Override
    public void fillColumn(DreamGenContext ctx, int x, int z, DreamColumn col) {
        int h = surfaceY(ctx, x, z);
        int minY = ctx.minY();
        col.set(minY, BEDROCK);
        for (int y = minY + 1; y <= h; y++) {
            BlockState state;
            if (y == h) state = GRASS;
            else if (y >= h - 3) state = DIRT;
            else state = (y < 0) ? DEEPSLATE : STONE;

            if (y < h - 4 && isCave(ctx, x, y, z)) {
                // 最深部の空洞は溶岩で満たす
                state = (y <= minY + 8) ? LAVA : null;
            }
            if (state != null) col.set(y, state);
        }
    }
}
