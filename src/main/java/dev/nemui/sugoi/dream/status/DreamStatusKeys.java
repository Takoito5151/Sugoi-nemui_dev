package dev.nemui.sugoi.dream.status;

import java.util.Map;
import java.util.Set;

/**
 * 構造化ステータス(DreamStatus)で使うキー名の一覧と、日本語キーの別名表。
 * <p>
 * ★ 新しいステータス項目を足すときは、ここに定数を1つ足すだけでよい
 * (コマンド・保存・同期のコードは「未知のキーも丸ごと保持する」作りなので変更不要)。
 * 日本語で入力したいキーは {@link #ALIASES} に別名を足す。
 * <p>
 * 現時点でコードが実際に使っているのは {@link #SKY} だけ。それ以外は「予約済み」で、
 * 値は保存・同期されるが、まだ何も起こさない(ベッド側・生成側が後から読む想定)。
 */
public final class DreamStatusKeys {
    private DreamStatusKeys() {
    }

    /**
     * 空プリセット名(文字列)。例: "cosmic_sky"。クライアントの DreamSkyRegistry で解決される。
     */
    public static final String SKY = "sky";
    /**
     * 予約: 生成物。例: {buildings:["A","B"]}
     */
    public static final String STRUCTURES = "structures";
    /**
     * 予約: 装飾。例: ["装飾A","装飾B"]
     */
    public static final String DECORATIONS = "decorations";
    /**
     * 予約: イベント。例: ["イベントA","イベントB"]
     */
    public static final String EVENTS = "events";
    /**
     * 予約: 不安定値(数値)。例: 20.0d
     */
    public static final String INSTABILITY = "instability";

    /**
     * 既知のトップレベルキー(これ以外は「未知のキー」として警告表示されるが、捨てずに保持する)。
     */
    public static final Set<String> KNOWN = Set.of(SKY, STRUCTURES, DECORATIONS, EVENTS, INSTABILITY);

    /**
     * 日本語などの別名 → 正式キー。ネストしたキーにも適用される。
     * SNBT では日本語キーは "ダブルクォート" で囲む必要がある(例: {"空":"cosmic_sky"})。
     */
    static final Map<String, String> ALIASES = Map.ofEntries(
            Map.entry("空", SKY),
            Map.entry("生成物", STRUCTURES),
            Map.entry("建物", "buildings"),
            Map.entry("装飾", DECORATIONS),
            Map.entry("イベント", EVENTS),
            Map.entry("不安定値", INSTABILITY)
    );
}
