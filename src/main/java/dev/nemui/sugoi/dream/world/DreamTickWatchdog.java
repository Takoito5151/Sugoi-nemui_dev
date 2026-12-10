package dev.nemui.sugoi.dream.world;

import dev.nemui.sugoi.sugoinemui;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 実行中に追加した夢ワールドが「本当に tick されているか」を監視する見張り役。
 * <p>
 * ワールドが tick されないと、ブロックの破壊・設置の結果がクライアントへ送られず、
 * 「壊したのにすぐ元に戻る」ように見える(サーバー内部では壊れている)。ログに何も出ないため原因に気づきにくい。
 * <ol>
 *   <li>ワールド登録時に {@link #track} で監視を始める。</li>
 *   <li>そのワールドの LevelTickEvent が来たら {@link #onLevelTicked} で監視を終える(正常)。</li>
 *   <li>20 tick 経っても tick されなければ ERROR ログを出し、もう一度 markWorldsDirty を試す。</li>
 * </ol>
 * プレイヤーがいなくてもワールドは tick されるので、誰も入っていなくても判定できる。
 */
public final class DreamTickWatchdog {
    private static final int GRACE_TICKS = 20;
    private static final Map<ResourceKey<Level>, Long> WAITING = new ConcurrentHashMap<>();

    private DreamTickWatchdog() {
    }

    static void track(MinecraftServer server, ResourceKey<Level> key, boolean markWorldsDirtyCalled) {
        WAITING.put(key, (long) server.getTickCount());
        sugoinemui.LOGGER.info("[Dream] ワールド {} を登録しました(markWorldsDirty 呼び出し: {})",
                key.location(), markWorldsDirtyCalled ? "あり" : "このバージョンには存在しない");
    }

    /**
     * そのワールドの tick が確認できた。
     */
    public static void onLevelTicked(ResourceKey<Level> key) {
        if (WAITING.remove(key) != null) {
            sugoinemui.LOGGER.info("[Dream] ワールド {} の tick を確認しました", key.location());
        }
    }

    /**
     * 毎サーバー tick に呼ぶ。猶予を過ぎても tick されていないワールドを報告して、再度更新を試みる。
     */
    public static void check(MinecraftServer server) {
        if (WAITING.isEmpty()) return;
        WAITING.entrySet().removeIf(entry -> {
            if (server.getTickCount() - entry.getValue() < GRACE_TICKS) return false;
            sugoinemui.LOGGER.error("[Dream] ワールド {} が {} tick 経っても tick されていません。"
                            + "ブロック破壊・設置がクライアントへ同期されない原因になります。markWorldsDirty を再実行します",
                    entry.getKey().location(), GRACE_TICKS);
            MinecraftServerAccess.markWorldsDirty(server);
            return true; // 1回報告したら監視終了
        });
    }

    static void clear() {
        WAITING.clear();
    }
}
