package dev.nemui.sugoi.dream.status;

import com.mojang.serialization.Codec;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 夢に「今適用されている」構造化ステータス(キー/値の入れ物)。
 * <p>
 * DreamData(=夢ディメンションの「同一性」を決める地形・数値・タグ)とは別物で、
 * <b>同じ夢ディメンションのまま、入るたびに入れ替わってよい値</b>を持つ(例: 毎回ランダムな sky)。
 * 中身は NBT の複合タグなので、文字列・数値・リスト・入れ子を自由に持てる。
 * 未知のキーも捨てずに保存・同期されるため、項目を増やしても既存データは壊れない。
 *
 * <h3>使い方</h3>
 * <pre>{@code
 * String sky = status.sky().orElse(null);
 * double instability = status.getDouble(DreamStatusKeys.INSTABILITY, 0.0);
 * List<String> events = status.getStringList(DreamStatusKeys.EVENTS);
 * }</pre>
 * 不変オブジェクトで、内部の NBT は出し入れのたびにコピーされる。
 */
public final class DreamStatus {
    public static final DreamStatus EMPTY = new DreamStatus(new CompoundTag());

    /**
     * ワールド保存(SavedData)とネットワーク同期の両方で使う Codec。
     */
    public static final Codec<DreamStatus> CODEC = CompoundTag.CODEC.xmap(DreamStatus::new, DreamStatus::toTag);

    private final CompoundTag values;

    /**
     * 通常は {@link DreamStatusParser} 経由で作る(キー名の正規化をするため)。
     */
    public DreamStatus(CompoundTag values) {
        this.values = values.copy();
    }

    /**
     * 空プリセット名だけを持つステータス(ベッド側から手軽に作る用)。
     */
    public static DreamStatus ofSky(String sky) {
        CompoundTag tag = new CompoundTag();
        tag.putString(DreamStatusKeys.SKY, sky);
        return new DreamStatus(tag);
    }

    // ---- 読み取り ----

    /**
     * 空プリセット名。未指定なら empty(= バニラの空)。
     */
    public Optional<String> sky() {
        return getString(DreamStatusKeys.SKY);
    }

    public boolean isEmpty() {
        return values.isEmpty();
    }

    public boolean has(String key) {
        return values.contains(key);
    }

    public Set<String> keys() {
        return values.getAllKeys();
    }

    public Optional<String> getString(String key) {
        if (!values.contains(key, Tag.TAG_STRING)) return Optional.empty();
        String s = values.getString(key);
        return s.isBlank() ? Optional.empty() : Optional.of(s);
    }

    /**
     * 文字列のリスト。値が単独の文字列でもリスト扱いにする(書き方の揺れに強くするため)。
     */
    public List<String> getStringList(String key) {
        List<String> result = new ArrayList<>();
        if (values.contains(key, Tag.TAG_STRING)) {
            result.add(values.getString(key));
        } else if (values.contains(key, Tag.TAG_LIST)) {
            ListTag list = values.getList(key, Tag.TAG_STRING);
            for (int i = 0; i < list.size(); i++) result.add(list.getString(i));
        }
        return result;
    }

    /**
     * 数値(int/float/double など何でも可)。無ければ default。
     */
    public double getDouble(String key, double defaultValue) {
        return values.contains(key, Tag.TAG_ANY_NUMERIC) ? values.getDouble(key) : defaultValue;
    }

    public int getInt(String key, int defaultValue) {
        return values.contains(key, Tag.TAG_ANY_NUMERIC) ? values.getInt(key) : defaultValue;
    }

    /**
     * 入れ子の複合タグ(コピー)。無ければ empty。
     */
    public Optional<CompoundTag> getCompound(String key) {
        return values.contains(key, Tag.TAG_COMPOUND) ? Optional.of(values.getCompound(key).copy()) : Optional.empty();
    }

    // ---- 変更版を返す ----

    public DreamStatus with(String key, Tag value) {
        CompoundTag copy = values.copy();
        copy.put(key, value);
        return new DreamStatus(copy);
    }

    public DreamStatus withString(String key, String value) {
        return with(key, StringTag.valueOf(value));
    }

    public DreamStatus without(String key) {
        CompoundTag copy = values.copy();
        copy.remove(key);
        return new DreamStatus(copy);
    }

    /**
     * 中身の NBT(コピー)。
     */
    public CompoundTag toTag() {
        return values.copy();
    }

    /**
     * ログ・コマンド表示用(SNBT形式の文字列)。
     */
    public String describe() {
        return values.toString();
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof DreamStatus other && values.equals(other.values);
    }

    @Override
    public int hashCode() {
        return values.hashCode();
    }

    @Override
    public String toString() {
        return "DreamStatus" + values;
    }
}
