package dev.nemui.sugoi.dream.event;

import dev.nemui.sugoi.network.DreamSkySync;
import dev.nemui.sugoi.sugoinemui;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * プレイヤーの状態が変わるタイミングで、夢ステータスの同期を呼び出すだけのイベント処理。
 * <p>
 * 同期の中身は {@link DreamSkySync}。タイミング:
 * ログイン時(夢の中でログアウトした人が戻ったとき) / ディメンション移動時 / リスポーン時。
 */
@EventBusSubscriber(modid = sugoinemui.MODID)
public final class DreamSkySyncEvents {
    private DreamSkySyncEvents() {
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) DreamSkySync.sync(player);
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) DreamSkySync.sync(player);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) DreamSkySync.sync(player);
    }
}
