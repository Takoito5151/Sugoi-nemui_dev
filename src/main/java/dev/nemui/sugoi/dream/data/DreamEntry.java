package dev.nemui.sugoi.dream.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.nemui.sugoi.dream.status.DreamStatus;
import net.minecraft.core.UUIDUtil;

import java.util.UUID;

/**
 * 永続化される「夢ディメンション1件分」の記録。
 * <p>
 * data は夢の同一性・地形を決めるもの(作成後は変わらない)、
 * status は「現在適用中の構造化ステータス(sky など)」で、入るたびに更新されうる。
 *
 * @param id              夢ID(ディメンション名 sugoinemui:dream_&lt;id&gt; の元になる)
 * @param data            この夢の設計図(不変)
 * @param createdGameTime 作成時のゲーム内時間
 * @param status          現在適用中のステータス。旧データには無いので optionalFieldOf で空として読む
 */
public record DreamEntry(UUID id, DreamData data, long createdGameTime, DreamStatus status) {

    public static final Codec<DreamEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.STRING_CODEC.fieldOf("id").forGetter(DreamEntry::id),
            DreamData.CODEC.fieldOf("data").forGetter(DreamEntry::data),
            Codec.LONG.optionalFieldOf("created_game_time", 0L).forGetter(DreamEntry::createdGameTime),
            DreamStatus.CODEC.optionalFieldOf("status", DreamStatus.EMPTY).forGetter(DreamEntry::status)
    ).apply(instance, DreamEntry::new));

    public DreamEntry withStatus(DreamStatus newStatus) {
        return new DreamEntry(id, data, createdGameTime, newStatus);
    }
}
