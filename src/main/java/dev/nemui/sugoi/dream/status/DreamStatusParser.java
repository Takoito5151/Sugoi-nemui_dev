package dev.nemui.sugoi.dream.status;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * コマンド等で入力された NBT(SNBT)を、正規化した {@link DreamStatus} に変換する。
 * <p>
 * 行うこと:
 * <ol>
 *   <li>キー名の正規化: 日本語の別名(DreamStatusKeys.ALIASES)を正式キーへ、英数字キーは小文字へ。入れ子・リスト内も再帰的に。</li>
 *   <li>既知キーの型チェック: 現状は sky が「文字列で [a-z0-9_]+」であることだけ検査する。</li>
 * </ol>
 * 型チェックを足したい項目が増えたら {@link #validate} に追記する。未知のキーは検査せずそのまま保持する。
 */
public final class DreamStatusParser {
    private static final Pattern SKY_NAME = Pattern.compile("[a-z0-9_]+");

    private DreamStatusParser() {
    }

    /**
     * @throws IllegalArgumentException 型や形式が不正なとき(メッセージは日本語でそのままユーザーに見せられる)
     */
    public static DreamStatus parse(CompoundTag input) {
        CompoundTag normalized = normalize(input);
        validate(normalized);
        return new DreamStatus(normalized);
    }

    /**
     * 既知キー以外のトップレベルキー(コマンドで「保持されますが未使用です」と知らせる用)。
     */
    public static List<String> unknownKeys(DreamStatus status) {
        List<String> unknown = new ArrayList<>();
        for (String key : status.keys()) {
            if (!DreamStatusKeys.KNOWN.contains(key)) unknown.add(key);
        }
        return unknown;
    }

    private static CompoundTag normalize(CompoundTag in) {
        CompoundTag out = new CompoundTag();
        for (String key : in.getAllKeys()) {
            String canonical = DreamStatusKeys.ALIASES.getOrDefault(key, key.toLowerCase(Locale.ROOT));
            out.put(canonical, normalizeValue(in.get(key)));
        }
        return out;
    }

    private static Tag normalizeValue(Tag tag) {
        if (tag instanceof CompoundTag compound) return normalize(compound);
        if (tag instanceof ListTag list) {
            ListTag copy = new ListTag();
            for (Tag element : list) copy.add(normalizeValue(element));
            return copy;
        }
        return tag;
    }

    /**
     * 既知キーの値チェック。★ 型を検査したい新項目はここに足す。
     */
    private static void validate(CompoundTag tag) {
        if (tag.contains(DreamStatusKeys.SKY)) {
            if (!tag.contains(DreamStatusKeys.SKY, Tag.TAG_STRING)) {
                throw new IllegalArgumentException("sky は文字列で指定してください(例: sky:\"cosmic_sky\")");
            }
            String sky = tag.getString(DreamStatusKeys.SKY);
            if (!SKY_NAME.matcher(sky).matches()) {
                throw new IllegalArgumentException("sky は小文字英数字と _ のみ使用できます: " + sky);
            }
        }
        if (tag.contains(DreamStatusKeys.INSTABILITY) && !tag.contains(DreamStatusKeys.INSTABILITY, Tag.TAG_ANY_NUMERIC)) {
            throw new IllegalArgumentException("instability(不安定値)は数値で指定してください(例: 20.0d)");
        }
    }
}
