package dev.nemui.sugoi.dream.world;

import dev.nemui.sugoi.sugoinemui;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.neoforged.fml.util.ObfuscationReflectionHelper;

import java.lang.reflect.Method;
import java.util.Map;

/**
 * MinecraftServer の private フィールドへアクセスするための小さなリフレクション窓口。
 * <p>
 * 動的ディメンション生成では「ディメンション一覧(levels)」と「セーブフォルダ(storageSource)」が必要だが、
 * これらは公開されていない。Mixin や Access Transformer を使わない方針なので、
 * NeoForge 標準の ObfuscationReflectionHelper で取得している。
 * <p>
 * <b>リフレクションに頼るのは、プロジェクト全体でここだけ。</b>
 * Minecraft / NeoForge のバージョンを上げて動かなくなったら、まずこのクラスのフィールド名を疑うこと。
 */
final class MinecraftServerAccess {
    private MinecraftServerAccess() {
    }

    /**
     * 稼働中のディメンション一覧(書き換え可能な実体)。
     */
    static Map<ResourceKey<Level>, ServerLevel> levels(MinecraftServer server) {
        return ObfuscationReflectionHelper.getPrivateValue(MinecraftServer.class, server, "levels");
    }

    /**
     * ワールドのセーブフォルダへのアクセス。ServerLevel 作成とディメンションフォルダ削除に使う。
     */
    static LevelStorageSource.LevelStorageAccess storage(MinecraftServer server) {
        return ObfuscationReflectionHelper.getPrivateValue(MinecraftServer.class, server, "storageSource");
    }

    /**
     * MinecraftServer#markWorldsDirty() を呼ぶ(存在するバージョンのみ)。
     * <p>
     * Forge系のサーバーは「tick するワールドの一覧」をキャッシュしており、実行中にワールドを足したあと
     * これを呼ばないと<b>新しいワールドが tick されない</b>ことが知られている(過去バージョンの動的ディメンション実装の注記)。
     * NeoForge 21.1.268 でこのメソッドが残っているか確認できていないため、コンパイル時に依存しないよう
     * リフレクションで「あれば呼ぶ」にしている。
     *
     * @return 呼び出せたら true(メソッドが無ければ false)
     */
    static boolean markWorldsDirty(MinecraftServer server) {
        try {
            Method method = MinecraftServer.class.getMethod("markWorldsDirty");
            method.invoke(server);
            return true;
        } catch (NoSuchMethodException e) {
            return false;
        } catch (ReflectiveOperationException e) {
            sugoinemui.LOGGER.error("[Dream] markWorldsDirty の呼び出しに失敗しました", e);
            return false;
        }
    }
}
