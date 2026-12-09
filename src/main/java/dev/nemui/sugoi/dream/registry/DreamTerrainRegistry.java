package dev.nemui.sugoi.dream.registry;

import dev.nemui.sugoi.dream.data.DreamData;
import dev.nemui.sugoi.dream.terrain.DreamTerrain;
import dev.nemui.sugoi.sugoinemui;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * 【拡張ポイント①】地形ベース(terrainType)の登録所。
 * <p>
 * 「文字列ID → 地形生成ロジック」の対応表。新しい地形を追加するときは
 * {@code DreamContent#registerTerrains()} から {@link #register} を呼ぶだけでよく、
 * コアの生成・永続化コードは一切触らなくてよい。
 * <p>
 * 注意: 登録された DreamTerrain はワールド生成スレッドから並列に呼ばれる。
 * 実装クラスは「状態を持たない(フィールドを書き換えない)」ように作ること。
 */
public final class DreamTerrainRegistry {
    private static final Pattern ID_PATTERN = Pattern.compile("[a-z0-9_]+");
    private static final Map<String, DreamTerrain> TERRAINS = new LinkedHashMap<>();
    /**
     * 同じ警告を何度もログに出さないための記録。
     */
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    private DreamTerrainRegistry() {
    }

    /**
     * 地形を登録する。
     *
     * @param id      小文字英数字とアンダースコアのみ(例: "candy_hills")
     * @param terrain 地形ロジック
     * @throws IllegalArgumentException ID形式が不正、または既に同じIDが登録済みの場合
     */
    public static synchronized void register(String id, DreamTerrain terrain) {
        if (!ID_PATTERN.matcher(id).matches()) {
            throw new IllegalArgumentException("terrainType は小文字英数字と _ のみ使用できます: " + id);
        }
        if (TERRAINS.putIfAbsent(id, terrain) != null) {
            throw new IllegalArgumentException("terrainType が重複しています: " + id);
        }
        sugoinemui.LOGGER.info("[Dream] 地形を登録しました: {}", id);
    }

    public static synchronized boolean contains(String id) {
        return TERRAINS.containsKey(id);
    }

    public static synchronized Optional<DreamTerrain> get(String id) {
        return Optional.ofNullable(TERRAINS.get(id));
    }

    /**
     * 地形を取得する。未登録IDなら警告を出してデフォルト地形で代用する
     * (アドオンが外されたワールドでもクラッシュさせないため)。
     */
    public static DreamTerrain getOrDefault(String id) {
        return get(id).orElseGet(() -> {
            if (WARNED.add(id)) {
                sugoinemui.LOGGER.warn("[Dream] 未登録の terrainType '{}' のため '{}' で代用します", id, DreamData.DEFAULT_TERRAIN);
            }
            return get(DreamData.DEFAULT_TERRAIN).orElseThrow(
                    () -> new IllegalStateException("デフォルト地形が未登録です。DreamContent.bootstrap() が実行されていません"));
        });
    }

    /**
     * 登録済みID一覧(コマンドの補完用)。
     */
    public static synchronized List<String> ids() {
        return List.copyOf(TERRAINS.keySet());
    }
}
