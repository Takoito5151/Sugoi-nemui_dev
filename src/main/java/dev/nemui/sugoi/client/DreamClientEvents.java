package dev.nemui.sugoi.client;

import dev.nemui.sugoi.client.sky.ClientDreamSkyState;
import dev.nemui.sugoi.client.sky.DreamSkyContent;
import dev.nemui.sugoi.client.sky.DreamSkyPreset;
import dev.nemui.sugoi.client.sky.DreamSpecialEffects;
import dev.nemui.sugoi.sugoinemui;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * クライアント専用のイベント登録。
 * <p>
 * {@code value = Dist.CLIENT} を付けているため、専用サーバーではこのクラスは読み込まれない
 * (クライアント専用クラスを参照してもクラッシュしない)。
 * 内側の2つのクラスは、イベントバスの種類(MOD用/ゲーム用)が違うので分けている。
 */
public final class DreamClientEvents {
    private DreamClientEvents() {
    }

    /**
     * MODバス: 起動時の登録処理。
     */
    @EventBusSubscriber(modid = sugoinemui.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBus {
        private ModBus() {
        }

        /**
         * "sugoinemui:dream" という名前で、夢専用の空描画設定を登録する(dream.json の effects と対応)。
         */
        @SubscribeEvent
        public static void onRegisterEffects(RegisterDimensionSpecialEffectsEvent event) {
            event.register(sugoinemui.id("dream"), new DreamSpecialEffects());
        }

        /**
         * クライアント初期化: 空プリセット(DreamSkyContent)を登録する。
         */
        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            event.enqueueWork(DreamSkyContent::bootstrap);
        }
    }

    /**
     * ゲームバス: 実行中のイベント。
     */
    @EventBusSubscriber(modid = sugoinemui.MODID, value = Dist.CLIENT)
    public static final class GameBus {
        private GameBus() {
        }

        /**
         * ワールドから抜けたら夢の空状態を消す(次のワールドに前の空が残らないように)。
         */
        @SubscribeEvent
        public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
            ClientDreamSkyState.clear();
        }

        /**
         * 霧の色をプリセットの fogColor で上書きする。
         * このイベントはバニラの霧色の計算が全て終わった後に呼ばれるので、確実に反映される。
         * 水中・溶岩中は、その場所らしい色(青・赤)を保つためバニラのままにする。
         * 設定が無い(sky 未指定・未登録)場合は何もしない = バニラの霧。
         */
        @SubscribeEvent
        public static void onComputeFogColor(ViewportEvent.ComputeFogColor event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) return;
            DreamSkyPreset preset = ClientDreamSkyState.presetFor(mc.level.dimension());
            if (preset == null || preset.fogColor() == null) return;
            if (event.getCamera().getFluidInCamera() != FogType.NONE) return;
            int rgb = preset.fogColor();
            event.setRed(((rgb >> 16) & 0xFF) / 255.0f);
            event.setGreen(((rgb >> 8) & 0xFF) / 255.0f);
            event.setBlue((rgb & 0xFF) / 255.0f);
        }
    }
}
