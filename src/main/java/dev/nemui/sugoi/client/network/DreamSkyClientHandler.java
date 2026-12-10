package dev.nemui.sugoi.client.network;

import dev.nemui.sugoi.client.sky.ClientDreamSkyState;
import dev.nemui.sugoi.network.DreamSkyPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 夢ステータスのパケットを受け取ったクライアント側の処理。
 * 受け取った内容を ClientDreamSkyState に保存するだけ(描画は毎フレーム、保存された状態を参照する)。
 * Minecraft の描画クラスは使っていないので、万一サーバー側でクラスが読み込まれても安全。
 */
public final class DreamSkyClientHandler {
    private DreamSkyClientHandler() {
    }

    public static void handle(DreamSkyPayload payload, IPayloadContext context) {
        ClientDreamSkyState.set(payload.dimension(), payload.status());
    }
}
