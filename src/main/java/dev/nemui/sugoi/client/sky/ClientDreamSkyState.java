package dev.nemui.sugoi.client.sky;

import dev.nemui.sugoi.dream.status.DreamStatus;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * クライアントが保持している「今いる夢の空設定」。
 * <p>
 * サーバーから DreamSkyPayload が届くたびに {@link #set} で更新され(sky が差し替わったときも同じ)、
 * 描画側({@link DreamSpecialEffects} など)が毎フレーム {@link #presetFor} で読む。
 * プリセットの決定(sky 名 → DreamSkyPreset)は「受信した時点で1回だけ」行い、毎フレームの検索は避けている。
 * 受信は描画スレッドとは別の場合があるため、フィールドは volatile。
 */
public final class ClientDreamSkyState {
    @Nullable
    private static volatile ResourceKey<Level> dimension;
    @Nullable
    private static volatile DreamSkyPreset preset;

    private ClientDreamSkyState() {
    }

    /**
     * パケット受信時に呼ぶ。status が empty なら「夢の外」、sky が無い/未登録ならバニラの空。
     */
    public static void set(ResourceKey<Level> dim, Optional<DreamStatus> status) {
        dimension = dim;
        preset = status.flatMap(DreamStatus::sky).map(DreamSkyRegistry::find).orElse(null);
    }

    /**
     * サーバーから切断したときに呼ぶ(次のワールドに古い空が残らないように)。
     */
    public static void clear() {
        dimension = null;
        preset = null;
    }

    /**
     * 現在のディメンションに適用するプリセット。
     * 同期されたディメンションと一致しない場合(切り替え直後の古い情報)は null を返す。
     */
    @Nullable
    public static DreamSkyPreset presetFor(ResourceKey<Level> currentDimension) {
        return currentDimension.equals(dimension) ? preset : null;
    }
}
