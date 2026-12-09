package dev.nemui.sugoi.dream.terrain;

import dev.nemui.sugoi.dream.data.DreamData;

/**
 * 地形生成に必要な情報(夢のステータス・ノイズ・高さ範囲)をひとまとめにしたもの。
 * <p>
 * DreamChunkGenerator が1つ作り、DreamTerrain の各メソッドに渡す。
 * 読み取り専用なのでスレッドセーフ。
 */
public final class DreamGenContext {
    private final DreamData data;
    private final int minY;
    private final int height;
    private final DreamNoise noise;

    public DreamGenContext(DreamData data, int minY, int height) {
        this.data = data;
        this.minY = minY;
        this.height = height;
        this.noise = new DreamNoise(data.seed());
    }

    public DreamData data() {
        return data;
    }

    /**
     * このディメンションの最低Y(ディメンションタイプ JSON の min_y と一致させること)。
     */
    public int minY() {
        return minY;
    }

    /**
     * 最大Y(含む)。
     */
    public int maxY() {
        return minY + height - 1;
    }

    public DreamNoise noise() {
        return noise;
    }

    /**
     * カオス値(0.0〜1.0)。地形の荒れ具合の計算に使う。
     */
    public double chaos01() {
        return data.chaos01();
    }

    /**
     * 特殊値(0.0〜1.0)。
     */
    public double special01() {
        return data.special01();
    }
}
