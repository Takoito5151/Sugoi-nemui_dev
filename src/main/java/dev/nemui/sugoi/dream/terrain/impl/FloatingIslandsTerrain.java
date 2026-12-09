package dev.nemui.sugoi.dream.terrain.impl;

import dev.nemui.sugoi.dream.terrain.DreamColumn;
import dev.nemui.sugoi.dream.terrain.DreamGenContext;
import dev.nemui.sugoi.dream.terrain.DreamTerrain;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * "floating_islands": 空に浮かぶ島々。3Dノイズで「ここは固体か?」を判定して作る。
 * <p>
 * カオス値が高いほど島が存在する高さの範囲が広がり、形が複雑になる。
 * 原点付近には必ず島が来るように補正しているので、スポーン地点が虚空になることはない。
 */
public final class FloatingIslandsTerrain implements DreamTerrain {
    private static final int MID_Y = 110;

    private static final BlockState STONE = Blocks.STONE.defaultBlockState();
    private static final BlockState DIRT = Blocks.DIRT.defaultBlockState();
    private static final BlockState GRASS = Blocks.GRASS_BLOCK.defaultBlockState();

    /**
     * 島が存在しうる高さの半幅。カオスが高いほど広い。
     */
    private static double halfRange(DreamGenContext ctx) {
        return 35.0 + 30.0 * ctx.chaos01();
    }

    private static int lowY(DreamGenContext ctx) {
        return Math.max(ctx.minY() + 1, (int) (MID_Y - halfRange(ctx)));
    }

    private static int highY(DreamGenContext ctx) {
        return Math.min(ctx.maxY() - 1, (int) (MID_Y + halfRange(ctx)));
    }

    /**
     * (x,y,z) が固体なら true。値が正なら固体、という密度関数。
     */
    private static boolean isSolid(DreamGenContext ctx, int x, int y, int z) {
        double half = halfRange(ctx);
        // 高さ方向の重み: 中心高度で1、上下端で0、範囲外はマイナス → 島が帯状に分布する
        double vertical = 1.0 - Math.abs(y - MID_Y) / half;
        // 3Dノイズ(縦方向を少しつぶして、横に広い島にする)
        double blob = ctx.noise().fbm3(x, y * 1.6, z, 90.0, 3);
        // 横方向のマスク(島が集まる場所/空く場所)
        double mask = ctx.noise().fbm2(x + 500, z + 500, 140.0, 3);
        // 原点付近の島を強制的に太らせる(スポーン保証)
        double originBonus = Math.max(0.0, 1.0 - Math.hypot(x, z) / 28.0) * 1.5 * Math.max(0.0, vertical);
        double density = blob * 0.6 + vertical * 0.9 + mask * 0.4 + originBonus - 0.55;
        return density > 0.0;
    }

    @Override
    public void fillColumn(DreamGenContext ctx, int x, int z, DreamColumn col) {
        int lo = lowY(ctx);
        int hi = highY(ctx);
        boolean[] solid = new boolean[hi - lo + 1];
        for (int y = lo; y <= hi; y++) solid[y - lo] = isSolid(ctx, x, y, z);

        for (int i = 0; i < solid.length; i++) {
            if (!solid[i]) continue;
            // 上に何ブロック連続で固体があるか(最大4)を数えて、表面付近だけ草・土にする
            int k = 1;
            while (k <= 4 && (i + k) < solid.length && solid[i + k]) k++;
            BlockState state = (k == 1) ? GRASS : (k <= 4 ? DIRT : STONE);
            col.set(lo + i, state);
        }
    }

    @Override
    public int surfaceY(DreamGenContext ctx, int x, int z) {
        for (int y = highY(ctx); y >= lowY(ctx); y--) {
            if (isSolid(ctx, x, y, z)) return y;
        }
        return ctx.minY() - 1;
    }

    @Override
    public BlockPos spawnPos(DreamGenContext ctx) {
        int top = surfaceY(ctx, 0, 0);
        return new BlockPos(0, Mth.clamp(top + 1, ctx.minY() + 1, ctx.maxY() - 2), 0);
    }
}
