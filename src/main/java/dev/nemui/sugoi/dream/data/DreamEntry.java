package dev.nemui.sugoi.dream.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;

import java.util.UUID;

/**
 * 永続化される「夢ディメンション1件分」の記録。
 * <p>
 * id は「ベッド1台に対応する夢」を識別するUUID。ベッド側ロジックは、
 * ベッドごとにこのUUIDを保持しておけば、二度寝で同じ夢に戻れる。
 *
 * @param id              夢ID(ディメンション名 sugoinemui:dream_&lt;id&gt; の元になる)
 * @param data            この夢の設計図
 * @param createdGameTime 作成時のゲーム内時間(デバッグ・将来の自動掃除用)
 */
public record DreamEntry(UUID id, DreamData data, long createdGameTime) {

    public static final Codec<DreamEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.STRING_CODEC.fieldOf("id").forGetter(DreamEntry::id),
            DreamData.CODEC.fieldOf("data").forGetter(DreamEntry::data),
            Codec.LONG.optionalFieldOf("created_game_time", 0L).forGetter(DreamEntry::createdGameTime)
    ).apply(instance, DreamEntry::new));
}
