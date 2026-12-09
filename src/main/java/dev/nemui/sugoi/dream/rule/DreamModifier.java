package dev.nemui.sugoi.dream.rule;

import dev.nemui.sugoi.dream.data.DreamData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;

/**
 * 【拡張ポイント②】生成ルール・建造物・イベントの「if文1つ分」。
 * <p>
 * 条件({@link #appliesTo})が true の夢に対してだけ、以下のフックが呼ばれる。
 * <ul>
 *   <li>{@link #decorate}: チャンク生成時の飾り付け(ブロック混入・建造物・植物など)</li>
 *   <li>{@link #onPlayerEnter}: プレイヤーが夢に入ったときのイベント</li>
 * </ul>
 * 自作クラスで実装してもよいが、ほとんどの場合は {@link DreamModifiers#builder(String)} で足りる。
 */
public interface DreamModifier {

    /**
     * ルールの一意なID(重複不可)。ログ表示にも使う。
     */
    String id();

    /**
     * 適用順。小さいほど先。デフォルト1000。地形に近い処理ほど小さい値にする。
     */
    default int priority() {
        return 1000;
    }

    /**
     * この夢にルールを適用するか。DreamData の値・タグなどで判定する。
     */
    boolean appliesTo(DreamData data);

    /**
     * チャンクの飾り付け。デフォルトは何もしない。
     */
    default void decorate(DecorateContext ctx) {
    }

    /**
     * プレイヤーが夢に入った直後のイベント。デフォルトは何もしない。
     */
    default void onPlayerEnter(EnterContext ctx) {
    }

    /**
     * 飾り付け時に渡される情報。
     * <p>
     * <b>書き込み範囲の注意</b>: chunkOrigin を基準に X/Z とも 0〜15 の範囲を中心にし、
     * はみ出しは最大8ブロック程度に収めること。遠すぎる位置への setBlock は無視される。
     * 乱数は必ず {@link #random()} を使うこと(再生成しても同じ結果になる)。
     *
     * @param level       書き込み先のワールド
     * @param data        この夢のステータス
     * @param random      このチャンク・このルール専用の決定的な乱数
     * @param chunkOrigin 対象チャンクの南西下端(Yはワールド最下端)
     */
    record DecorateContext(WorldGenLevel level, DreamData data, RandomSource random, BlockPos chunkOrigin) {

        /**
         * 確率 p(0.0〜1.0)で true。
         */
        public boolean chance(double p) {
            return random.nextDouble() < p;
        }

        /**
         * チャンク内のランダムな縦列の「地表のすぐ上の空気ブロック」の座標を返す。
         * 地面が無い(虚空)場合は null。呼び出し側で null チェックすること。
         */
        @Nullable
        public BlockPos randomSurfacePos() {
            int x = chunkOrigin.getX() + random.nextInt(16);
            int z = chunkOrigin.getZ() + random.nextInt(16);
            int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
            if (y <= level.getMinBuildHeight() + 1) return null;
            return new BlockPos(x, y, z);
        }

        /**
         * クライアントへ通知する通常のブロック設置。
         */
        public void setBlock(BlockPos pos, BlockState state) {
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }
    }

    /**
     * プレイヤー入場イベントで渡される情報。
     *
     * @param player 入ってきたプレイヤー
     * @param level  夢のワールド
     * @param data   この夢のステータス
     */
    record EnterContext(ServerPlayer player, ServerLevel level, DreamData data) {
    }
}
