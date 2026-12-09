package dev.nemui.sugoi.dream.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.nemui.sugoi.dream.data.DreamData;
import dev.nemui.sugoi.dream.registry.DreamRuleRegistry;
import dev.nemui.sugoi.dream.registry.DreamTerrainRegistry;
import dev.nemui.sugoi.dream.rule.DreamModifier;
import dev.nemui.sugoi.dream.terrain.DreamColumn;
import dev.nemui.sugoi.dream.terrain.DreamGenContext;
import dev.nemui.sugoi.dream.terrain.DreamTerrain;
import dev.nemui.sugoi.sugoinemui;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * 夢ディメンション専用のチャンクジェネレーター。
 * <p>
 * DreamData を保持し、次の流れでチャンクを作る。
 * <ol>
 *   <li>{@link #fillFromNoise}: DreamTerrain(terrainType で選ばれる)が縦1列ずつブロックを決める</li>
 *   <li>{@link #applyBiomeDecoration}: 登録済みの DreamModifier のうち、この夢に該当するものが飾り付ける</li>
 * </ol>
 * 地形やルールの中身はレジストリ経由で差し替わるので、<b>このクラスは通常いじる必要がない</b>。
 * <p>
 * DreamData は {@link #CODEC} でジェネレーター設定の一部として保存されるため、
 * チャンクの再読み込みやサーバー再起動をしても設定は失われない。
 * (地形アルゴリズム自体を後から変更した場合、既に生成済みのチャンクは変わらない点に注意。)
 */
public class DreamChunkGenerator extends ChunkGenerator {

    /**
     * 1.21.1 の MapCodec。バイオーム源と DreamData を保存する。
     * 項目を増やす場合は DreamData 側の CODEC を直すだけでよい。
     */
    public static final MapCodec<DreamChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(DreamChunkGenerator::getBiomeSource),
            DreamData.CODEC.fieldOf("dream_data").forGetter(DreamChunkGenerator::getDreamData)
    ).apply(instance, DreamChunkGenerator::new));

    /**
     * 最低Y。data/sugoinemui/dimension_type/dream.json の min_y と必ず一致させること。
     */
    public static final int MIN_Y = -64;
    /**
     * 高さ。dream.json の height と必ず一致させること。
     */
    public static final int HEIGHT = 384;

    private final DreamData dreamData;
    private final DreamTerrain terrain;
    private final DreamGenContext context;
    private final List<DreamModifier> modifiers;

    public DreamChunkGenerator(BiomeSource biomeSource, DreamData dreamData) {
        super(biomeSource);
        this.dreamData = dreamData;
        // terrainType の文字列から地形ロジックを引く(未登録ならデフォルトで代用)
        this.terrain = DreamTerrainRegistry.getOrDefault(dreamData.terrainType());
        this.context = new DreamGenContext(dreamData, MIN_Y, HEIGHT);
        // この夢に該当するルールだけを、生成開始時に確定させておく
        this.modifiers = DreamRuleRegistry.activeFor(dreamData);
    }

    public DreamData getDreamData() {
        return dreamData;
    }

    /**
     * プレイヤーを夢に送るときの出現位置(地形が決める)。
     */
    public BlockPos findSpawnPos() {
        return terrain.spawnPos(context);
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    // ------------------------------------------------------------------
    //  地形の生成
    // ------------------------------------------------------------------

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState randomState,
                                                        StructureManager structureManager, ChunkAccess chunk) {
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        DreamColumn column = new DreamColumn(MIN_Y, HEIGHT);
        // ハイトマップは自前で更新する(これをしないと地表判定がずれて、木や飾り付けが埋まる)
        Heightmap oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        Heightmap worldSurface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                column.clear();
                terrain.fillColumn(context, minX + lx, minZ + lz, column);
                for (int y = column.minY(); y <= column.maxY(); y++) {
                    BlockState state = column.get(y);
                    if (state == null) continue; // 未設定 = 空気
                    chunk.setBlockState(pos.set(minX + lx, y, minZ + lz), state, false);
                    oceanFloor.update(lx, y, lz, state);
                    worldSurface.update(lx, y, lz, state);
                }
            }
        }
        return CompletableFuture.completedFuture(chunk);
    }

    /**
     * 洞窟彫りは使わない(洞窟が欲しい地形は DreamTerrain 側で掘る)。
     */
    @Override
    public void applyCarvers(WorldGenRegion region, long seed, RandomState randomState, BiomeManager biomeManager,
                             StructureManager structureManager, ChunkAccess chunk, GenerationStep.Carving step) {
    }

    /**
     * 表面の草・土などの塗り分けも DreamTerrain#fillColumn の中で済ませるので何もしない。
     */
    @Override
    public void buildSurface(WorldGenRegion region, StructureManager structureManager,
                             RandomState randomState, ChunkAccess chunk) {
    }

    /**
     * 生成時の初期モブは出さない。夢のモブ配置を足したくなったらここ。
     */
    @Override
    public void spawnOriginalMobs(WorldGenRegion region) {
    }

    /**
     * バニラ構造物(村・要塞など)は夢には出さない。
     * 夢専用の建造物は DreamModifier で作る方針。
     * バニラ構造物を解禁したい場合は、この override を削除する。
     */
    @Override
    public void createStructures(RegistryAccess registryAccess, ChunkGeneratorStructureState structureState,
                                 StructureManager structureManager, ChunkAccess chunk,
                                 StructureTemplateManager templateManager) {
    }

    // ------------------------------------------------------------------
    //  飾り付け(DreamModifier の実行)
    // ------------------------------------------------------------------

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structureManager) {
        // 地形がバニラ地物(木・花など)を求めるなら先に生成する
        if (terrain.useVanillaBiomeFeatures()) {
            super.applyBiomeDecoration(level, chunk, structureManager);
        }
        if (modifiers.isEmpty()) return;

        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        // 夢のシード + チャンク座標から乱数を作る → 同じ夢・同じチャンクなら常に同じ飾り付けになる
        WorldgenRandom random = new WorldgenRandom(new XoroshiroRandomSource(0L));
        long decorationSeed = random.setDecorationSeed(dreamData.seed(), minX, minZ);
        BlockPos origin = new BlockPos(minX, level.getMinBuildHeight(), minZ);

        int index = 0;
        for (DreamModifier modifier : modifiers) {
            // ルールごとに別の乱数列にして、ルールの追加・削除が他のルールの結果に影響しにくくする
            random.setFeatureSeed(decorationSeed, index++, 0);
            try {
                modifier.decorate(new DreamModifier.DecorateContext(level, dreamData, random, origin));
            } catch (RuntimeException e) {
                // 1つのルールのバグでワールド生成全体を止めないようにする
                sugoinemui.LOGGER.error("[Dream] ルール '{}' の decorate で例外が発生しました", modifier.id(), e);
            }
        }
    }

    // ------------------------------------------------------------------
    //  高さ情報(スポーン探索やモブ湧き判定に使われる)
    // ------------------------------------------------------------------

    @Override
    public int getGenDepth() {
        return HEIGHT;
    }

    @Override
    public int getSeaLevel() {
        return terrain.seaLevel();
    }

    @Override
    public int getMinY() {
        return MIN_Y;
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        // surfaceY は「最上部の固体のY」。ここでは「その1つ上(最初の空きY)」を返す仕様
        return Math.max(terrain.surfaceY(context, x, z) + 1, MIN_Y);
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        DreamColumn column = new DreamColumn(MIN_Y, HEIGHT);
        terrain.fillColumn(context, x, z, column);
        return new NoiseColumn(MIN_Y, column.toArray());
    }

    @Override
    public void addDebugScreenInfo(List<String> info, RandomState random, BlockPos pos) {
        info.add("Dream: " + dreamData.describe());
    }
}
