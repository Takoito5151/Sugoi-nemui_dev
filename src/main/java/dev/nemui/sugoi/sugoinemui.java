package dev.nemui.sugoi;

import com.mojang.logging.LogUtils;
import dev.nemui.sugoi.dream.content.DreamContent;
import dev.nemui.sugoi.dream.world.DreamRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import org.slf4j.Logger;

/**
 * Sugoi:nemui のエントリポイント。
 * <p>
 * ここでは「レジストリの登録」と「夢コンテンツ(地形・ルール)の初期登録」だけを行う。
 * 新しい地形やルールを足したいときは、このクラスではなく
 * {@link DreamContent} を編集すること。
 */
@Mod(sugoinemui.MOD_ID)
public class sugoinemui {
    /**
     * MOD_ID。リソースの名前空間やディメンションIDにも使う。
     */
    public static final String MOD_ID = "sugoinemui";
    public static final Logger LOGGER = LogUtils.getLogger();

    public sugoinemui(IEventBus modEventBus) {
        // ChunkGenerator の MapCodec をバニラのレジストリへ登録する
        DreamRegistries.register(modEventBus);
        modEventBus.addListener(this::onCommonSetup);
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        // 地形・ルールの登録はサーバー起動前(=ディメンション生成前)に必ず終わらせる必要がある
        event.enqueueWork(DreamContent::bootstrap);
    }

    /**
     * sugoinemui:xxx 形式の ResourceLocation を作るショートカット。
     */
    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
