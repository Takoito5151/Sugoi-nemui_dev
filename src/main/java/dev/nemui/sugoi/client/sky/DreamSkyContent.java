package dev.nemui.sugoi.client.sky;

import dev.nemui.sugoi.client.sky.DreamSkyPreset.BlendMode;
import dev.nemui.sugoi.client.sky.DreamSkyPreset.SkyShape;

/**
 * ★★★ 新しい空(sky)を追加するときに編集する場所はここだけ(Javaの描画コードは触らない) ★★★
 * <p>
 * 手順:
 * <ol>
 *   <li>PNGを assets/sugoinemui/textures/sky/ (空) や textures/sky/body/ (固定天体) に置く</li>
 *   <li>下の {@link #registerSkies()} に、見本をコピーして1ブロック足す(builder の引数が sky 名)</li>
 * </ol>
 * 動作確認: {@code /sugoinemui test_dream flat_void 0 0 candy_land {sky:"cosmic_sky"}}
 */
public final class DreamSkyContent {
    private static boolean bootstrapped = false;

    private DreamSkyContent() {
    }

    /**
     * クライアント初期化時に1回だけ呼ばれる。
     */
    public static synchronized void bootstrap() {
        if (bootstrapped) return;
        bootstrapped = true;
        registerSkies();
    }

    private static void registerSkies() {

        // ---- 見本1: 紫の宇宙の空 + 巨大な歯車がゆっくり回る ----------------------
        DreamSkyRegistry.register(DreamSkyPreset.builder("cosmic_sky")   // ← sky 名(ステータスの sky と一致させる)
                .skyTexture("cosmic")                 // textures/sky/cosmic.png (2:1の横長画像)
                .skyShape(SkyShape.DOME)
                .skyRotation(0.8f)                    // 空全体が1秒に0.8度ゆっくり回る(0なら固定)
                .body("gear", 45f, 55f, 120f)         // textures/sky/body/gear.png / 大きさ45度 / 仰角55度 / 方位120度(南東)
                .bodySpin(6f)                         // 歯車が1秒に6度回る
                .bodyBlend(BlendMode.ALPHA)
                .fogColor(0x1B0F3B)                   // 霧の色(濃い紫)
                .build());

        // ---- 見本2: 赤い霧の空(天体なし・固定) --------------------------------
        DreamSkyRegistry.register(DreamSkyPreset.builder("red_mist")
                .skyTexture("red_mist")
                .skyColor(0x300000)                   // 画像の透明部分から見える基本色
                .fogColor(0x7A1010)
                .build());

        // ---- 見本3: パステルの空 + 光るお菓子の月(キューブ方式) ----------------
        DreamSkyRegistry.register(DreamSkyPreset.builder("pastel_dream")
                .skyTexture("pastel")                 // 正方形画像を6面に貼る
                .skyShape(SkyShape.CUBE)
                .body("candy_moon", 25f, 40f, 250f)
                .bodyBlend(BlendMode.ADDITIVE)        // 加算合成 = 明るい部分が光る
                .fogColor(0xF7C6E8)
                .showClouds(true)                     // この空では雲も見せる
                .build());

        // ---- 見本4: 黒い空(天体なし・固定) --------------------------------
        DreamSkyRegistry.register(DreamSkyPreset.builder("black")
                .skyTexture("black")
                .skyColor(0x000000)
                .fogColor(0x000000)
                .build());
    }
}
