package dev.nemui.sugoi.network;

import dev.nemui.sugoi.dream.data.DreamEntry;
import dev.nemui.sugoi.dream.status.DreamStatus;
import dev.nemui.sugoi.dream.world.DreamDimensionManager;
import dev.nemui.sugoi.dream.world.DreamSavedData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Optional;

/**
 * 夢ステータス(sky など)をクライアントへ送る処理(サーバー側)。
 * <p>
 * 呼ばれる場面:
 * <ul>
 *   <li>プレイヤーのログイン・ディメンション移動・リスポーン(DreamSkySyncEvents から)</li>
 *   <li>夢のステータスが更新されたとき(DreamDimensionManager#applyStatus から)</li>
 * </ul>
 * クライアント専用クラスは使っていないので、専用サーバーでも安全。
 */
public final class DreamSkySync {
    private DreamSkySync() {
    }

    /**
     * プレイヤー1人に、今いるディメンションのステータスを送る。夢の外なら empty を送ってクライアントの状態を消す。
     */
    public static void sync(ServerPlayer player) {
        ResourceKey<Level> dimension = player.level().dimension();
        Optional<DreamStatus> status = DreamDimensionManager.idOf(dimension)
                .flatMap(id -> DreamSavedData.get(player.server).find(id))
                .map(DreamEntry::status);
        PacketDistributor.sendToPlayer(player, new DreamSkyPayload(dimension, status));
    }

    /**
     * そのワールドの中にいる全プレイヤーへ送る(sky の更新時に使う)。
     */
    public static void syncLevel(ServerLevel level) {
        for (ServerPlayer player : List.copyOf(level.players())) {
            sync(player);
        }
    }
}
