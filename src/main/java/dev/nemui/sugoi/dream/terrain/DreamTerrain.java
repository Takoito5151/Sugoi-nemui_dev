package dev.nemui.sugoi.dream.terrain;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

/**
 * 【拡張ポイント①】地形ベース1種類分の生成ロジック。
 * <p>
 * これを実装して {@code DreamTerrainRegistry.register("好きなID", new XxxTerrain())} すれば、
 * DreamData の terrainType にそのIDを指定したときにこの地形が使われる。
 *
 * <h3>実装時の約束</h3>
 * <ul>
 *   <li><b>状態を持たない</b>: ワールド生成は複数スレッドで並列に呼ばれる。フィールドは final の定数だけにする。</li>
 *   <li><b>決定的に作る</b>: 同じ (x, z, DreamData) なら必ず同じ結果にする。乱数は ctx.noise() を使う。</li>
 *   <li>fillColumn と surfaceY の結果が食い違わないようにする(同じ高さ計算を共有するとよい)。</li>
 * </ul>
 * カオス値・特殊値による変化は ctx.chaos01() / ctx.special01() を参照して実装する。
 */
public interface DreamTerrain {

    /**
     * ワールド座標 (x, z) の縦1列分のブロックを column に書き込む。
     * 書き込まなかったYは空気になる。
     */
    void fillColumn(DreamGenContext ctx, int x, int z, DreamColumn column);

    /**
     * (x, z) の最上部の固体ブロックのYを返す。地面が全く無ければ ctx.minY() - 1。
     * ハイトマップ・スポーン位置・構造物の設置判断に使われる。
     */
    int surfaceY(DreamGenContext ctx, int x, int z);

    /**
     * この地形のバイオーム(空の色・水の色・草の色・モブ湧きなどが決まる)。
     * ディメンション全体で1つの固定バイオームになる。
     */
    default ResourceKey<Biome> biome() {
        return Biomes.PLAINS;
    }

    /**
     * true にすると、バイオームのバニラ地物(木・花・鉱石など)も生成する。
     * 夢らしい独自の見た目にしたい地形は false(デフォルト)のままにして、DreamModifier で飾る。
     */
    default boolean useVanillaBiomeFeatures() {
        return false;
    }

    /**
     * 海面の高さ。ジェネレーターの getSeaLevel に使われる。
     */
    default int seaLevel() {
        return 63;
    }

    /**
     * 夢に入ったプレイヤーの出現位置。デフォルトは原点の地表の1つ上。
     */
    default BlockPos spawnPos(DreamGenContext ctx) {
        return new BlockPos(0, Math.max(surfaceY(ctx, 0, 0), ctx.minY()) + 1, 0);
    }
}
