package dev.nemui.sugoi.dream.registry;

import com.mojang.serialization.MapCodec;
import dev.nemui.sugoi.dream.world.DreamChunkGenerator;
import dev.nemui.sugoi.sugoinemui;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * バニラのレジストリへ登録するものをまとめたクラス。
 * <p>
 * DreamChunkGenerator の MapCodec を「sugoinemui:dream」として登録する。
 * これによりジェネレーター設定をJSON/NBTで保存・読込できる(1.21.1の仕様)。
 */
public final class DreamRegistries {
    public static final DeferredRegister<MapCodec<? extends ChunkGenerator>> CHUNK_GENERATORS =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, sugoinemui.MODID);

    public static final DeferredHolder<MapCodec<? extends ChunkGenerator>, MapCodec<DreamChunkGenerator>> DREAM_GENERATOR =
            CHUNK_GENERATORS.register("dream", () -> DreamChunkGenerator.CODEC);

    private DreamRegistries() {
    }

    public static void register(IEventBus modEventBus) {
        CHUNK_GENERATORS.register(modEventBus);
    }
}
