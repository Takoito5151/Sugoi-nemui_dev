package dev.nemui.sugoi.dream.world;

import dev.nemui.sugoi.dream.data.DreamData;
import dev.nemui.sugoi.dream.data.DreamEntry;
import dev.nemui.sugoi.dream.registry.DreamTerrainRegistry;
import dev.nemui.sugoi.dream.status.DreamStatus;
import dev.nemui.sugoi.dream.terrain.DreamTerrain;
import dev.nemui.sugoi.network.DreamSkySync;
import dev.nemui.sugoi.sugoinemui;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.progress.ChunkProgressListener;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.border.BorderChangeListener;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.WorldData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.apache.commons.io.FileUtils;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;

/**
 * 夢ディメンションの「生成・復元・退避・削除」を一手に引き受けるコアクラス。
 *
 * <h3>設計の要点</h3>
 * <ul>
 *   <li>夢は <b>夢ID(UUID)</b> で識別する。ベッド側ロジックはベッドごとにUUIDを持ち、
 *       {@link #getOrCreate} か {@link #teleportToDream} に渡す。二度寝すれば同じIDで同じ夢に戻れる。</li>
 *   <li>ディメンションIDは {@code sugoinemui:dream_<UUID>}。保存フォルダは
 *       {@code world/dimensions/sugoinemui/dream_<UUID>/}。</li>
 *   <li>夢の設計図(DreamData)は {@link DreamSavedData} に保存され、
 *       起動時に {@link #restoreAll} が全て復元する。</li>
 * </ul>
 *
 * <h3>スレッド・タイミングの注意(重要)</h3>
 * 全メソッドは<b>サーバースレッド</b>から呼ぶこと。さらに、ディメンション一覧は各ワールドの
 * tick 中にループされているため、<b>ワールドの tick 中(ベッドで寝た瞬間の処理など)に直接
 * getOrCreate を呼ぶと ConcurrentModificationException の恐れがある</b>。
 * そのような場所からは {@link #requestTeleportToDream} / {@link #enqueue} を使うこと
 * (サーバー tick の終了後に安全に実行される)。コマンド実行中は直接呼んでよい。
 */
public final class DreamDimensionManager {
    private DreamDimensionManager() {
    }

    /**
     * 夢ディメンション用のディメンションタイプ(data/sugoinemui/dimension_type/dream.json)。
     */
    public static final ResourceKey<DimensionType> DREAM_DIMENSION_TYPE =
            ResourceKey.create(Registries.DIMENSION_TYPE, sugoinemui.id("dream"));

    private static final String LEVEL_PATH_PREFIX = "dream_";

    /**
     * サーバー tick 終了後に実行する待ち行列。
     */
    private static final Queue<Consumer<MinecraftServer>> PENDING = new ConcurrentLinkedQueue<>();
    /**
     * 夢ワールドのボーダー連動リスナー(アンロード時に外すために保持)。
     */
    private static final Map<ResourceKey<Level>, BorderChangeListener> BORDER_LISTENERS = new HashMap<>();

    /**
     * チャンク生成の進捗表示は不要なので何もしないリスナー。
     */
    private static final ChunkProgressListener NO_OP_PROGRESS = new ChunkProgressListener() {
        @Override
        public void updateSpawnPos(ChunkPos center) {
        }

        @Override
        public void onStatusChange(ChunkPos pos, @Nullable ChunkStatus status) {
        }

        @Override
        public void start() {
        }

        @Override
        public void stop() {
        }
    };

    // =====================================================================
    //  ID ユーティリティ
    // =====================================================================

    /**
     * 夢IDからディメンションのキーを作る。
     */
    public static ResourceKey<Level> levelKey(UUID dreamId) {
        return ResourceKey.create(Registries.DIMENSION, sugoinemui.id(LEVEL_PATH_PREFIX + dreamId));
    }

    /**
     * このキーが夢ディメンションなら true。
     */
    public static boolean isDreamDimension(ResourceKey<Level> key) {
        return key.location().getNamespace().equals(sugoinemui.MODID)
                && key.location().getPath().startsWith(LEVEL_PATH_PREFIX);
    }

    /**
     * ディメンションキーから夢IDを取り出す。夢ディメンションでなければ empty。
     */
    public static Optional<UUID> idOf(ResourceKey<Level> key) {
        if (!isDreamDimension(key)) return Optional.empty();
        try {
            return Optional.of(UUID.fromString(key.location().getPath().substring(LEVEL_PATH_PREFIX.length())));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    // =====================================================================
    //  生成・取得
    // =====================================================================

    /**
     * 夢ディメンションを取得する。無ければ生成して永続化する。
     * <p>
     * 既に同じ夢IDが保存されている場合、<b>保存済みの DreamData が優先され、requested は無視される</b>
     * (「同じベッドなら同じ夢」を保証するため)。
     *
     * @param dreamId   夢ID(ベッド1台に1つ割り当てるUUID)
     * @param requested 新規作成時に使う設計図
     */
    public static ServerLevel getOrCreate(MinecraftServer server, UUID dreamId, DreamData requested) {
        return getOrCreate(server, dreamId, requested, null);
    }

    /**
     * {@link #getOrCreate(MinecraftServer, UUID, DreamData)} に「現在適用するステータス(sky など)」を加えた版。
     * <p>
     * <b>ステータスは夢の同一性に含まれない</b>。ディメンションが既にあっても、status が null でなければ
     * 現在のステータスを status で置き換える(中にいるプレイヤーのクライアントにも自動で同期される)。
     * status が null なら、保存済みのステータスをそのまま維持する。
     *
     * @param status 適用するステータス。null なら変更しない(空にしたいときは DreamStatus.EMPTY)
     */
    public static ServerLevel getOrCreate(MinecraftServer server, UUID dreamId, DreamData requested,
                                          @Nullable DreamStatus status) {
        requireServerThread(server);
        DreamSavedData saved = DreamSavedData.get(server);
        DreamEntry entry = saved.find(dreamId).orElseGet(() -> {
            // シード未指定なら夢IDから決める(夢ごとに地形が変わり、かつ再起動しても不変)
            DreamData data = requested.seed() != 0L ? requested : requested.withSeed(DreamData.seedFromId(dreamId));
            return saved.put(dreamId, data, server.overworld().getGameTime());
        });
        ServerLevel loaded = server.getLevel(levelKey(dreamId));
        ServerLevel level = loaded != null ? loaded : loadLevel(server, entry);
        if (status != null) applyStatus(server, dreamId, status);
        return level;
    }

    /**
     * 夢の「現在適用中ステータス」(sky など)を更新し、その夢の中にいる全プレイヤーへ同期する。
     * 夢ディメンション自体(地形・保存データ)は変わらない。ベッド側が sky を再抽選したときなどに呼ぶ。
     *
     * @return 更新できたら true(その夢が存在しなければ false)
     */
    public static boolean applyStatus(MinecraftServer server, UUID dreamId, DreamStatus status) {
        requireServerThread(server);
        boolean exists = DreamSavedData.get(server).updateStatus(dreamId, status).isPresent();
        if (exists) {
            ServerLevel level = server.getLevel(levelKey(dreamId));
            if (level != null) DreamSkySync.syncLevel(level); // 既に中にいる人に新しい sky を送る
        }
        return exists;
    }

    /**
     * 現在ロード済みの夢ワールドを返す(未ロードなら empty。生成はしない)。
     */
    public static Optional<ServerLevel> find(MinecraftServer server, UUID dreamId) {
        return Optional.ofNullable(server.getLevel(levelKey(dreamId)));
    }

    /**
     * 保存済みの DreamData から ServerLevel を実際に組み立てて、サーバーに登録する。
     * <p>
     * 流れ: LevelStem(ディメンションタイプ+ジェネレーター) → ServerLevel 生成
     * → ワールドボーダー連動 → サーバーの稼働ワールド一覧へ追加 → LevelEvent.Load 通知。
     * 稼働ワールド一覧に入れておけば、バニラの定期保存・終了時保存・tick が自動で面倒を見てくれる。
     */
    private static ServerLevel loadLevel(MinecraftServer server, DreamEntry entry) {
        ResourceKey<Level> key = levelKey(entry.id());
        DreamData data = entry.data();
        RegistryAccess registries = server.registryAccess();

        Holder<DimensionType> type = registries.registryOrThrow(Registries.DIMENSION_TYPE)
                .getHolderOrThrow(DREAM_DIMENSION_TYPE);
        DreamTerrain terrain = DreamTerrainRegistry.getOrDefault(data.terrainType());
        Holder<Biome> biome = registries.registryOrThrow(Registries.BIOME).getHolderOrThrow(terrain.biome());
        ChunkGenerator generator = new DreamChunkGenerator(new FixedBiomeSource(biome), data);
        LevelStem stem = new LevelStem(type, generator);

        WorldData worldData = server.getWorldData();
        // 時間・天候などはオーバーワールドと共有(夢ごとの独自時間にしたい場合はここを差し替える)
        DerivedLevelData levelData = new DerivedLevelData(worldData, worldData.overworldData());
        long worldSeed = worldData.worldGenOptions().seed();

        ServerLevel level = new ServerLevel(
                server,
                Util.backgroundExecutor(),
                MinecraftServerAccess.storage(server),
                levelData,
                key,
                stem,
                NO_OP_PROGRESS,
                worldData.isDebugWorld(),
                BiomeManager.obfuscateSeed(worldSeed),
                List.of(),   // 夢ごとのカスタムスポナー(夜の幻影・行商人など)は未使用
                false,       // 昼夜は進めない(オーバーワールドが進める)
                server.overworld().getRandomSequences());

        // ワールドボーダーをオーバーワールドと連動させる(バニラの他ディメンションと同じ扱い)
        BorderChangeListener borderListener = new BorderChangeListener.DelegateBorderChangeListener(level.getWorldBorder());
        server.overworld().getWorldBorder().addListener(borderListener);
        BORDER_LISTENERS.put(key, borderListener);

        MinecraftServerAccess.levels(server).put(key, level);
        // サーバーが持つ「tick対象ワールド一覧のキャッシュ」を更新する(無いバージョンなら何もしない)。
        // これを忘れると新ワールドが tick されず、ブロック変更がクライアントへ送られなくなる恐れがある
        boolean marked = MinecraftServerAccess.markWorldsDirty(server);
        // 他のMod(ワールドロード時に何かを仕込むもの)へ通知
        NeoForge.EVENT_BUS.post(new LevelEvent.Load(level));
        // 実際に tick が回り始めたかを監視する(回らなければ ERROR ログで知らせる)
        DreamTickWatchdog.track(server, key, marked);

        sugoinemui.LOGGER.info("[Dream] 夢ディメンションを読み込みました: {} ({})", key.location(), data.describe());
        return level;
    }

    // =====================================================================
    //  再起動時の復元
    // =====================================================================

    /**
     * 保存されている全ての夢ディメンションを復元する。ServerStartingEvent で呼ばれる。
     * <p>
     * ★ 性能メモ: 夢の数だけワールドを起動時に全てロードするので、数が数百を超えると
     * 起動が重くなる(ワールドごとにIOスレッドを持つため)。その場合は復元を遅延化し、
     * getOrCreate(= 必要になった時点でロード)に任せる運用へ切り替えること。
     *
     * @return 復元できた件数
     */
    public static int restoreAll(MinecraftServer server) {
        int restored = 0;
        for (DreamEntry entry : DreamSavedData.get(server).entries()) {
            if (server.getLevel(levelKey(entry.id())) != null) continue;
            try {
                loadLevel(server, entry);
                restored++;
            } catch (RuntimeException e) {
                // 1件の失敗で他の復元を止めない。データは消さないので、原因を直せば次回復元できる
                sugoinemui.LOGGER.error("[Dream] 夢ディメンション {} の復元に失敗しました", entry.id(), e);
            }
        }
        sugoinemui.LOGGER.info("[Dream] 夢ディメンションを {} 件復元しました", restored);
        return restored;
    }

    // =====================================================================
    //  アンロード・削除(将来のベッド破壊・リセット用)
    // =====================================================================

    /**
     * ワールドをメモリから降ろす(保存データは残す)。中にいるプレイヤーは先に退避させる。
     * 再び必要になったら getOrCreate でロードし直せる。
     *
     * @return アンロードした場合 true(元々ロードされていなければ false)
     */
    public static boolean unload(MinecraftServer server, UUID dreamId) {
        requireServerThread(server);
        ResourceKey<Level> key = levelKey(dreamId);
        ServerLevel level = server.getLevel(key);
        if (level == null) return false;

        // 1. 中のプレイヤーをリスポーン地点などへ逃がす
        for (ServerPlayer player : List.copyOf(level.players())) {
            evacuate(player);
        }
        // 2. 未保存のチャンク・エンティティをディスクへ書き出す
        level.save(null, true, false);
        // 3. 他Modへ通知してから稼働一覧から外す
        NeoForge.EVENT_BUS.post(new LevelEvent.Unload(level));
        MinecraftServerAccess.levels(server).remove(key);
        BorderChangeListener listener = BORDER_LISTENERS.remove(key);
        if (listener != null) server.overworld().getWorldBorder().removeListener(listener);
        // 4. ファイルハンドル・IOスレッドを閉じる
        try {
            level.close();
        } catch (IOException e) {
            sugoinemui.LOGGER.error("[Dream] ワールドのクローズに失敗しました: {}", key.location(), e);
        }
        sugoinemui.LOGGER.info("[Dream] 夢ディメンションをアンロードしました: {}", key.location());
        return true;
    }

    /**
     * 夢を完全に削除する: プレイヤー退避 → アンロード → 保存記録の削除 → ディスク上のフォルダ削除。
     * <b>元に戻せない</b>ので、ベッド破壊時などに呼ぶ場合は呼び出し側で慎重に判断すること。
     *
     * @return 何かを削除した場合 true
     */
    public static boolean remove(MinecraftServer server, UUID dreamId) {
        boolean unloaded = unload(server, dreamId);
        boolean hadRecord = DreamSavedData.get(server).remove(dreamId);
        deleteLevelFolder(server, dreamId);
        return unloaded || hadRecord;
    }

    private static void deleteLevelFolder(MinecraftServer server, UUID dreamId) {
        Path root = MinecraftServerAccess.storage(server).getLevelPath(LevelResource.ROOT);
        Path dir = DimensionType.getStorageFolder(levelKey(dreamId), root).normalize();
        // 安全確認: 必ず world/dimensions/sugoinemui/ の配下だけを消す(誤って別のデータを消さないため)
        Path allowed = root.resolve("dimensions").resolve(sugoinemui.MODID).normalize();
        if (!dir.startsWith(allowed) || dir.equals(allowed)) {
            sugoinemui.LOGGER.error("[Dream] 想定外のパスのため削除を中止しました: {}", dir);
            return;
        }
        try {
            if (Files.exists(dir)) FileUtils.deleteDirectory(dir.toFile());
        } catch (IOException e) {
            sugoinemui.LOGGER.error("[Dream] 夢ワールドのフォルダ削除に失敗しました: {}", dir, e);
        }
    }

    // =====================================================================
    //  プレイヤーの移動
    // =====================================================================

    /**
     * プレイヤーを夢へ移動させる(必要なら夢を生成)。
     * 地形が決めたスポーン位置へ移動し、埋まっていれば上へずらす。
     * 夢に入ったときのイベント(DreamModifier#onPlayerEnter)は、移動完了後に
     * DreamServerEvents が自動で呼ぶ。
     */
    public static void teleportToDream(ServerPlayer player, UUID dreamId, DreamData data) {
        teleportToDream(player, dreamId, data, null);
    }

    /**
     * 同上。status が null でなければ、移動の前に夢の現在ステータス(sky など)を置き換える。
     * 移動後に PlayerChangedDimensionEvent で最新のステータスがそのプレイヤーへ同期される。
     */
    public static void teleportToDream(ServerPlayer player, UUID dreamId, DreamData data, @Nullable DreamStatus status) {
        MinecraftServer server = player.server;
        ServerLevel level = getOrCreate(server, dreamId, data, status);

        BlockPos spawn = ((DreamChunkGenerator) level.getChunkSource().getGenerator()).findSpawnPos();
        level.getChunk(spawn); // 移動前にチャンクを生成・読み込み(足元が無いまま落ちるのを防ぐ)

        // 木などが生成されて埋まっている場合に備え、体が入る空間まで上へずらす
        BlockPos.MutableBlockPos pos = spawn.mutable();
        while (pos.getY() < level.getMaxBuildHeight() - 2
                && (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                || !level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty())) {
            pos.move(0, 1, 0);
        }

        player.changeDimension(new DimensionTransition(level,
                new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5),
                Vec3.ZERO, player.getYRot(), player.getXRot(), DimensionTransition.DO_NOTHING));
    }

    /**
     * {@link #teleportToDream} の安全版。サーバー tick の終了後に実行される。
     * ワールド tick 中(ベッドで寝る処理など)から呼ぶ場合はこちらを使うこと。
     */
    public static void requestTeleportToDream(ServerPlayer player, UUID dreamId, DreamData data) {
        requestTeleportToDream(player, dreamId, data, null);
    }

    /**
     * 上と同じで、ステータス(sky など)も一緒に適用する版。
     */
    public static void requestTeleportToDream(ServerPlayer player, UUID dreamId, DreamData data, @Nullable DreamStatus status) {
        enqueue(server -> {
            if (!player.isRemoved()) teleportToDream(player, dreamId, data, status);
        });
    }

    /**
     * プレイヤーをリスポーン地点(無ければオーバーワールドのスポーン)へ戻す。
     * 夢の中で死んだ時と同じ仕組みで移動するので、ベッド・リスポーンアンカーも考慮される。
     */
    public static void evacuate(ServerPlayer player) {
        DimensionTransition transition = player.findRespawnPositionAndUseSpawnBlock(true, DimensionTransition.DO_NOTHING);
        if (isDreamDimension(transition.newLevel().dimension())) {
            // リスポーン先自体が夢の中という異常ケースの保険: オーバーワールドの共有スポーンへ
            ServerLevel overworld = player.server.overworld();
            BlockPos top = overworld.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    overworld.getSharedSpawnPos());
            transition = new DimensionTransition(overworld, Vec3.atBottomCenterOf(top), Vec3.ZERO,
                    player.getYRot(), player.getXRot(), DimensionTransition.DO_NOTHING);
        }
        player.changeDimension(transition);
    }

    // =====================================================================
    //  tick 後実行キュー
    // =====================================================================

    /**
     * サーバー tick の終了後に実行する処理を予約する。どのスレッドから呼んでもよい。
     */
    public static void enqueue(Consumer<MinecraftServer> task) {
        PENDING.add(task);
    }

    /**
     * DreamServerEvents から毎 tick 呼ばれる。予約済みの処理を実行する。
     */
    public static void runPending(MinecraftServer server) {
        int count = PENDING.size(); // 実行中に追加された分は次 tick に回す(無限ループ防止)
        for (int i = 0; i < count; i++) {
            Consumer<MinecraftServer> task = PENDING.poll();
            if (task == null) return;
            try {
                task.accept(server);
            } catch (RuntimeException e) {
                sugoinemui.LOGGER.error("[Dream] 予約された処理でエラーが発生しました", e);
            }
        }
    }

    /**
     * サーバー停止時に未実行の予約を捨て、サーバー固有の状態を掃除する(シングルプレイで別ワールドを開く場合に重要)。
     */
    public static void clearState() {
        PENDING.clear();
        BORDER_LISTENERS.clear();
        DreamTickWatchdog.clear();
    }

    private static void requireServerThread(MinecraftServer server) {
        if (!server.isSameThread()) {
            throw new IllegalStateException("DreamDimensionManager はサーバースレッドから呼んでください。enqueue() が使えます");
        }
    }
}
