package dev.nemui.sugoi.dream.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.*;

/**
 * 夢の世界(ディメンション)の「設計図」となるステータスデータ。
 * <p>
 * ベッド側の計算ロジックは、最終的にこのレコードを作って
 * {@code DreamDimensionManager} に渡すだけでよい。
 *
 * <h3>項目を増やしたいとき</h3>
 * <ol>
 *   <li>簡単に済ませたい → {@link #extras()} に文字列で入れる(コード変更不要)。</li>
 *   <li>型付きの項目が欲しい → レコードに引数を足し、{@link #CODEC} に
 *       {@code optionalFieldOf(名前, デフォルト値)} で追加する。
 *       <b>必ず optionalFieldOf を使うこと</b>(既存セーブの夢データが読めなくなるのを防ぐため)。</li>
 * </ol>
 *
 * @param terrainType  地形ベースの種類。DreamTerrainRegistry に登録されたIDを指定する
 * @param chaosLevel   カオス値。高いほど地形が荒れ、特殊な夢ブロックが混ざる(0以上。上限は設けない)
 * @param specialLevel 特殊値。高いほど特殊な建造物・植物が出やすい(0以上。上限は設けない)
 * @param tags         特定の建造物やイベントのトリガーになる文字列(例: "nightmare")
 * @param eventKeys    イベント専用の文字列(例: "dream_blessing")。tags と同様に扱えるが用途を分けるための別枠
 * @param extras       将来拡張用の汎用キー/値。コード変更なしで項目を足したいときに使う
 * @param seed         この夢固有のシード。0 の場合は生成時に夢IDから自動決定される
 */
public record DreamData(String terrainType, int chaosLevel, int specialLevel,
                        Set<String> tags, Set<String> eventKeys,
                        Map<String, String> extras, long seed) {

    /**
     * 未知の地形IDが来たときのフォールバック先。
     */
    public static final String DEFAULT_TERRAIN = "overworld_like";

    /**
     * ワールド保存(NBT)とジェネレーター設定の両方で使う Codec。
     * 新しい項目は optionalFieldOf で足すこと。
     */
    public static final Codec<DreamData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.optionalFieldOf("terrain_type", DEFAULT_TERRAIN).forGetter(DreamData::terrainType),
            Codec.INT.optionalFieldOf("chaos_level", 0).forGetter(DreamData::chaosLevel),
            Codec.INT.optionalFieldOf("special_level", 0).forGetter(DreamData::specialLevel),
            Codec.STRING.listOf().optionalFieldOf("tags", List.of()).forGetter(d -> List.copyOf(d.tags())),
            Codec.STRING.listOf().optionalFieldOf("event_keys", List.of()).forGetter(d -> List.copyOf(d.eventKeys())),
            Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("extras", Map.of()).forGetter(DreamData::extras),
            Codec.LONG.optionalFieldOf("seed", 0L).forGetter(DreamData::seed)
    ).apply(instance, DreamData::fromCodec));

    /**
     * コンパクトコンストラクタ。値の正規化(小文字化・負数の切り上げ・不変化)をここで一括で行う。
     * これにより、どこで作った DreamData でも同じ内容なら equals で一致する。
     */
    public DreamData {
        terrainType = (terrainType == null || terrainType.isBlank())
                ? DEFAULT_TERRAIN : terrainType.trim().toLowerCase(Locale.ROOT);
        chaosLevel = Math.max(0, chaosLevel);
        specialLevel = Math.max(0, specialLevel);
        tags = freeze(tags);
        eventKeys = freeze(eventKeys);
        extras = extras == null ? Map.of() : Collections.unmodifiableMap(new TreeMap<>(extras));
    }

    private static DreamData fromCodec(String terrain, int chaos, int special,
                                       List<String> tags, List<String> eventKeys,
                                       Map<String, String> extras, long seed) {
        return new DreamData(terrain, chaos, special, new TreeSet<>(tags), new TreeSet<>(eventKeys), extras, seed);
    }

    private static Set<String> freeze(Collection<String> source) {
        TreeSet<String> sorted = new TreeSet<>();
        if (source != null) {
            for (String s : source) {
                if (s != null && !s.isBlank()) sorted.add(s.trim().toLowerCase(Locale.ROOT));
            }
        }
        return Collections.unmodifiableSet(sorted);
    }

    /**
     * 簡易生成用ファクトリ。例: DreamData.of("floating_islands", 40, 10, "candy_land")
     */
    public static DreamData of(String terrainType, int chaos, int special, String... tags) {
        return new DreamData(terrainType, chaos, special, Set.of(tags), Set.of(), Map.of(), 0L);
    }

    /**
     * 夢IDから決定的にシードを作る。同じIDなら再起動しても同じ値になる。
     */
    public static long seedFromId(UUID id) {
        long s = id.getMostSignificantBits() ^ Long.rotateLeft(id.getLeastSignificantBits(), 17);
        return s == 0L ? 1L : s;
    }

    // ---- 判定用ヘルパー(ルール側の if 文を読みやすくするため) ----

    public boolean hasTag(String tag) {
        return tags.contains(tag.toLowerCase(Locale.ROOT));
    }

    public boolean hasEventKey(String key) {
        return eventKeys.contains(key.toLowerCase(Locale.ROOT));
    }

    /**
     * カオス値を 0.0〜1.0 に正規化したもの(100で1.0。それ以上は1.0に丸める)。地形の振れ幅計算用。
     */
    public double chaos01() {
        return Math.min(1.0, chaosLevel / 100.0);
    }

    /**
     * 特殊値を 0.0〜1.0 に正規化したもの。
     */
    public double special01() {
        return Math.min(1.0, specialLevel / 100.0);
    }

    public String extra(String key, String defaultValue) {
        return extras.getOrDefault(key, defaultValue);
    }

    // ---- 変更版を返すメソッド(レコードは不変なので新しいインスタンスを返す) ----

    public DreamData withSeed(long newSeed) {
        return new DreamData(terrainType, chaosLevel, specialLevel, tags, eventKeys, extras, newSeed);
    }

    public DreamData withTags(Collection<String> newTags) {
        return new DreamData(terrainType, chaosLevel, specialLevel, new TreeSet<>(newTags), eventKeys, extras, seed);
    }

    public DreamData withEventKeys(Collection<String> newKeys) {
        return new DreamData(terrainType, chaosLevel, specialLevel, tags, new TreeSet<>(newKeys), extras, seed);
    }

    public DreamData withExtra(String key, String value) {
        Map<String, String> copy = new TreeMap<>(extras);
        copy.put(key, value);
        return new DreamData(terrainType, chaosLevel, specialLevel, tags, eventKeys, copy, seed);
    }

    /**
     * ログ・コマンド出力用の人間向け表現。
     */
    public String describe() {
        return "terrain=" + terrainType + ", chaos=" + chaosLevel + ", special=" + specialLevel
                + ", tags=" + tags + ", events=" + eventKeys + ", seed=" + seed;
    }
}
