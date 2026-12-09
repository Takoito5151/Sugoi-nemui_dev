package dev.nemui.sugoi.dream.terrain;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * 1本の縦柱(x,zが固定のY方向の列)に置くブロックを書き込むための作業用バッファ。
 * <p>
 * DreamTerrain#fillColumn は、このバッファに set / fill するだけでよい。
 * 実際のチャンクへの書き込みやハイトマップ更新はジェネレーター側が行うので、地形実装者は気にしなくてよい。
 * 何も書き込まなかったYは空気になる。
 */
public final class DreamColumn {
    private final int minY;
    private final BlockState[] states;

    public DreamColumn(int minY, int height) {
        this.minY = minY;
        this.states = new BlockState[height];
    }

    public int minY() {
        return minY;
    }

    /**
     * 書き込み可能な最大Y(含む)。
     */
    public int maxY() {
        return minY + states.length - 1;
    }

    /**
     * 1ブロック置く。範囲外のYは無視する。
     */
    public void set(int y, BlockState state) {
        int i = y - minY;
        if (i >= 0 && i < states.length) states[i] = state;
    }

    /**
     * fromY〜toY(両端含む)を同じブロックで埋める。from &gt; to なら何もしない。範囲外は切り詰める。
     */
    public void fill(int fromY, int toY, BlockState state) {
        int from = Math.max(fromY, minY);
        int to = Math.min(toY, maxY());
        for (int y = from; y <= to; y++) states[y - minY] = state;
    }

    /**
     * 指定Yのブロックを返す。未設定(=空気)なら null。
     */
    @Nullable
    public BlockState get(int y) {
        int i = y - minY;
        return (i >= 0 && i < states.length) ? states[i] : null;
    }

    /**
     * 再利用のために全部クリアする。
     */
    public void clear() {
        java.util.Arrays.fill(states, null);
    }

    /**
     * NoiseColumn 用に、未設定を空気で埋めた配列を返す。
     */
    public BlockState[] toArray() {
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState[] copy = new BlockState[states.length];
        for (int i = 0; i < copy.length; i++) copy[i] = states[i] != null ? states[i] : air;
        return copy;
    }
}
