package dev.nemui.sugoi.network;

import dev.nemui.sugoi.dream.status.DreamStatus;
import dev.nemui.sugoi.sugoinemui;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.Optional;

/**
 * 「今いるディメンションに適用中のステータス(sky など)」をサーバー → クライアントへ送るパケット。
 * <p>
 * 送るのは DreamData ではなく <b>DreamStatus</b>(同一性に関係しない、入れ替わる値)だけ。
 * 空の描画に必要なのはこちらで、sky 以外のキーも丸ごと運ぶので、将来クライアント演出に使う項目が増えても
 * パケット形式を変える必要がない。
 * <ul>
 *   <li>dimension: どのディメンションの情報か(切り替え直後の古い情報を誤って使わないための照合用)</li>
 *   <li>status: 夢の中なら現在のステータス。夢の外なら empty → クライアントは空の上書きをやめる</li>
 * </ul>
 * このクラスはクライアント専用クラスを一切参照しない(専用サーバーでも安全に読み込める)。
 */
public record DreamSkyPayload(ResourceKey<Level> dimension,
                              Optional<DreamStatus> status) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<DreamSkyPayload> TYPE =
            new CustomPacketPayload.Type<>(sugoinemui.id("dream_sky"));

    public static final StreamCodec<ByteBuf, DreamSkyPayload> STREAM_CODEC = StreamCodec.composite(
            ResourceKey.streamCodec(Registries.DIMENSION), DreamSkyPayload::dimension,
            ByteBufCodecs.optional(ByteBufCodecs.fromCodec(DreamStatus.CODEC)), DreamSkyPayload::status,
            DreamSkyPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
