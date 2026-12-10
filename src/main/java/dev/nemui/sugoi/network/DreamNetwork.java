package dev.nemui.sugoi.network;

import dev.nemui.sugoi.client.network.DreamSkyClientHandler;
import dev.nemui.sugoi.sugoinemui;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * パケットの登録。サーバー・クライアントの両方で実行される(MODバス)。
 * <p>
 * 新しい同期パケットを足すときは、ここに playToClient を1行足す。
 * ハンドラ(受信側の処理)は client パッケージに置き、このクラス自体はクライアント専用クラスを
 * 直接使わないこと。
 */
@EventBusSubscriber(modid = sugoinemui.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class DreamNetwork {
    /**
     * プロトコルのバージョン。パケット形式を変えたら上げる(古いクライアントの接続を弾ける)。
     */
    public static final String PROTOCOL_VERSION = "1";

    private DreamNetwork() {
    }

    @SubscribeEvent
    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);
        // サーバー → クライアントの一方向。受信処理はメインスレッドで実行される
        registrar.playToClient(DreamSkyPayload.TYPE, DreamSkyPayload.STREAM_CODEC, DreamSkyClientHandler::handle);
    }
}
