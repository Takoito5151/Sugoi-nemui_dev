package dev.nemui.sugoi.dream.event;

import dev.nemui.sugoi.dream.registry.DreamRuleRegistry;
import dev.nemui.sugoi.dream.rule.DreamModifier;
import dev.nemui.sugoi.dream.world.DreamDimensionManager;
import dev.nemui.sugoi.dream.world.DreamSavedData;
import dev.nemui.sugoi.dream.world.DreamTickWatchdog;
import dev.nemui.sugoi.sugoinemui;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * サーバーのライフサイクルに夢ディメンションを結びつけるイベント処理。
 * ここは基本的に編集不要。
 */
@EventBusSubscriber(modid = sugoinemui.MODID)
public final class DreamServerEvents {
    private DreamServerEvents() {
    }

    /**
     * 起動時に、保存済みの夢ディメンションを全て復元する。
     * <p>
     * ServerStartingEvent の時点ではバニラのワールド(オーバーワールド等)が構築済みなので、
     * SavedData を読める。プレイヤーがログインする前なので、夢の中でログアウトしたプレイヤーも
     * 正しく元の夢へ戻れる。
     */
    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        DreamDimensionManager.restoreAll(event.getServer());
    }

    /**
     * 毎 tick の最後に、予約された処理(ワールド tick 中に実行できない作業)を実行する。
     */
    @SubscribeEvent
    public static void onServerTickPost(ServerTickEvent.Post event) {
        DreamDimensionManager.runPending(event.getServer());
        DreamTickWatchdog.check(event.getServer());
    }

    /**
     * 夢ワールドの tick が実際に回っていることの確認用(DreamTickWatchdog に通知する)。
     */
    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && DreamDimensionManager.isDreamDimension(level.dimension())) {
            DreamTickWatchdog.onLevelTicked(level.dimension());
        }
    }

    /**
     * サーバー停止時の掃除。バニラ側が全ワールド(夢含む)の保存とクローズを行うので、ここは状態のリセットのみ。
     */
    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        DreamDimensionManager.clearState();
    }

    /**
     * プレイヤーが夢に入ったら、該当する DreamModifier#onPlayerEnter を呼ぶ。
     * コマンド・ベッド・その他どんな経路で入っても共通で発火する。
     */
    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        DreamDimensionManager.idOf(event.getTo())
                .flatMap(id -> DreamSavedData.get(player.server).find(id))
                .ifPresent(entry -> {
                    for (DreamModifier modifier : DreamRuleRegistry.activeFor(entry.data())) {
                        try {
                            modifier.onPlayerEnter(new DreamModifier.EnterContext(player, player.serverLevel(), entry.data()));
                        } catch (RuntimeException e) {
                            sugoinemui.LOGGER.error("[Dream] ルール '{}' の onPlayerEnter で例外が発生しました", modifier.id(), e);
                        }
                    }
                });
    }
}
