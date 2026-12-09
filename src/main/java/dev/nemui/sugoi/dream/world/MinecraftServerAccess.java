package dev.nemui.sugoi.dream.world;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.neoforged.fml.util.ObfuscationReflectionHelper;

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
}
