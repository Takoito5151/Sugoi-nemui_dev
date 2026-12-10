package dev.nemui.sugoi.client.sky;

import dev.nemui.sugoi.sugoinemui;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * 1つの「sky 名」に対応する空の見た目の設定。描画コードを知らなくても、この設定を書くだけで新しい空が作れる。
 * 作るときは {@link #builder(String)} を使い、{@link DreamSkyContent} から登録する。
 * <p>
 * sky 名は、夢のステータスの {@code sky:"cosmic_sky"} と一致させる(ベッド側が決めた sky 名がそのまま引かれる)。
 *
 * <h3>座標・単位のルール</h3>
 * <ul>
 *   <li>角度はすべて「度」。</li>
 *   <li>方位角(azimuth): 0=北、90=東、180=南、270=西(時計回り)。</li>
 *   <li>仰角(elevation): 0=地平線、90=真上(天頂)、マイナスは地平線の下。</li>
 *   <li>回転速度は「1秒あたり何度」。0なら完全固定。</li>
 *   <li>色は 0xRRGGBB の16進数(例: 赤 = 0xFF0000)。</li>
 * </ul>
 */
public final class DreamSkyPreset {

    /**
     * 空テクスチャの貼り方。
     */
    public enum SkyShape {
        /**
         * 全天球ドーム: 1枚の「横長 2:1」画像(正距円筒図法)を空全体に貼る。推奨 2048x1024。
         */
        DOME,
        /**
         * キューブ: 1枚の正方形画像を、前後左右上下の6面すべてに同じ向きで貼る(バニラのエンド空と同じ方式)。推奨 512x512。
         */
        CUBE
    }

    /**
     * 固定天体の重ね方。
     */
    public enum BlendMode {
        /**
         * 通常の透明合成。画像のアルファ(透明度)どおりに表示。歯車・エンブレムなど。
         */
        ALPHA,
        /**
         * 加算合成。明るい部分が光って見える。バニラの太陽と同じ。光球・月光向き。
         */
        ADDITIVE
    }

    private final String name;
    @Nullable
    private final ResourceLocation skyTexture;
    private final SkyShape skyShape;
    private final float skyRotationDegPerSec;
    @Nullable
    private final Integer skyColor;
    @Nullable
    private final ResourceLocation bodyTexture;
    private final float bodySizeDeg;
    private final float bodyElevationDeg;
    private final float bodyAzimuthDeg;
    private final float bodyRollDeg;
    private final float bodySpinDegPerSec;
    private final BlendMode bodyBlend;
    @Nullable
    private final Integer fogColor;
    private final boolean showClouds;

    private DreamSkyPreset(Builder b) {
        this.name = b.name;
        this.skyTexture = b.skyTexture;
        this.skyShape = b.skyShape;
        this.skyRotationDegPerSec = b.skyRotationDegPerSec;
        this.skyColor = b.skyColor;
        this.bodyTexture = b.bodyTexture;
        this.bodySizeDeg = b.bodySizeDeg;
        this.bodyElevationDeg = b.bodyElevationDeg;
        this.bodyAzimuthDeg = b.bodyAzimuthDeg;
        this.bodyRollDeg = b.bodyRollDeg;
        this.bodySpinDegPerSec = b.bodySpinDegPerSec;
        this.bodyBlend = b.bodyBlend;
        this.fogColor = b.fogColor;
        this.showClouds = b.showClouds;
    }

    /**
     * 新しいプリセットを作る。
     *
     * @param skyName sky 名(小文字英数字と _ のみ。例: "cosmic_sky")。ステータスの sky の値と一致させる
     */
    public static Builder builder(String skyName) {
        return new Builder(skyName);
    }

    // ---- 描画側が読むための getter ----
    public String name() {
        return name;
    }

    @Nullable
    public ResourceLocation skyTexture() {
        return skyTexture;
    }

    public SkyShape skyShape() {
        return skyShape;
    }

    public float skyRotationDegPerSec() {
        return skyRotationDegPerSec;
    }

    @Nullable
    public Integer skyColor() {
        return skyColor;
    }

    @Nullable
    public ResourceLocation bodyTexture() {
        return bodyTexture;
    }

    public float bodySizeDeg() {
        return bodySizeDeg;
    }

    public float bodyElevationDeg() {
        return bodyElevationDeg;
    }

    public float bodyAzimuthDeg() {
        return bodyAzimuthDeg;
    }

    public float bodyRollDeg() {
        return bodyRollDeg;
    }

    public float bodySpinDegPerSec() {
        return bodySpinDegPerSec;
    }

    public BlendMode bodyBlend() {
        return bodyBlend;
    }

    @Nullable
    public Integer fogColor() {
        return fogColor;
    }

    public boolean showClouds() {
        return showClouds;
    }

    // =====================================================================

    public static final class Builder {
        private final String name;
        private ResourceLocation skyTexture;
        private SkyShape skyShape = SkyShape.DOME;
        private float skyRotationDegPerSec = 0f;
        private Integer skyColor;
        private ResourceLocation bodyTexture;
        private float bodySizeDeg = 30f;
        private float bodyElevationDeg = 60f;
        private float bodyAzimuthDeg = 0f;
        private float bodyRollDeg = 0f;
        private float bodySpinDegPerSec = 0f;
        private BlendMode bodyBlend = BlendMode.ALPHA;
        private Integer fogColor;
        private boolean showClouds = false;

        private Builder(String name) {
            this.name = name.trim().toLowerCase(java.util.Locale.ROOT);
        }

        // ---------- 空 ----------

        /**
         * 空のテクスチャを名前で指定する。
         * 例: skyTexture("cosmic") → assets/sugoinemui/textures/sky/cosmic.png
         */
        public Builder skyTexture(String textureName) {
            return skyTexture(sugoinemui.id("textures/sky/" + textureName + ".png"));
        }

        /**
         * 空のテクスチャを ResourceLocation で直接指定(他の名前空間のPNGも使える)。
         */
        public Builder skyTexture(ResourceLocation texture) {
            this.skyTexture = texture;
            return this;
        }

        /**
         * 空の貼り方(デフォルト DOME)。
         */
        public Builder skyShape(SkyShape shape) {
            this.skyShape = shape;
            return this;
        }

        /**
         * 空全体をゆっくり回す速度(度/秒)。0(デフォルト)なら完全固定。目安: 0.5〜3。
         */
        public Builder skyRotation(float degPerSec) {
            this.skyRotationDegPerSec = degPerSec;
            return this;
        }

        /**
         * 空の基本色。テクスチャの下に敷かれるので、PNGの透明部分から見える。
         * テクスチャを指定しない場合は、この色だけの単色の空になる(未指定なら黒)。
         */
        public Builder skyColor(int rgb) {
            this.skyColor = rgb;
            return this;
        }

        // ---------- 固定天体(太陽・月のようなシンボル) ----------

        /**
         * 固定天体を設定する。呼ばなければ天体は表示されない(=バニラの太陽・月も出ない)。
         * 例: body("gear", ...) → assets/sugoinemui/textures/sky/body/gear.png
         *
         * @param textureName  PNG名(拡張子なし)
         * @param sizeDeg      見かけの大きさ(度)。バニラの太陽は約33度。小さめ=10〜20、巨大=60〜90
         * @param elevationDeg 仰角(90=真上、0=地平線)
         * @param azimuthDeg   方位角(0=北、90=東、180=南、270=西)
         */
        public Builder body(String textureName, float sizeDeg, float elevationDeg, float azimuthDeg) {
            return body(sugoinemui.id("textures/sky/body/" + textureName + ".png"), sizeDeg, elevationDeg, azimuthDeg);
        }

        public Builder body(ResourceLocation texture, float sizeDeg, float elevationDeg, float azimuthDeg) {
            this.bodyTexture = texture;
            this.bodySizeDeg = sizeDeg;
            this.bodyElevationDeg = elevationDeg;
            this.bodyAzimuthDeg = azimuthDeg;
            return this;
        }

        /**
         * 固定天体の自転速度(度/秒)。0なら完全固定。歯車をゆっくり回す、などに使う。
         */
        public Builder bodySpin(float degPerSec) {
            this.bodySpinDegPerSec = degPerSec;
            return this;
        }

        /**
         * 固定天体の初期の傾き(度)。画像を斜めに置きたいとき。
         */
        public Builder bodyRoll(float degrees) {
            this.bodyRollDeg = degrees;
            return this;
        }

        /**
         * 固定天体の重ね方(デフォルト ALPHA)。光る天体なら ADDITIVE。
         */
        public Builder bodyBlend(BlendMode mode) {
            this.bodyBlend = mode;
            return this;
        }

        // ---------- 霧・雲 ----------

        /**
         * 霧(フォグ)の色。地平線付近や遠景がこの色に溶ける。未指定ならバニラのまま。
         * 水中・溶岩中ではバニラの色が優先される。
         */
        public Builder fogColor(int rgb) {
            this.fogColor = rgb;
            return this;
        }

        /**
         * true にすると雲も描画する(デフォルトは非表示)。
         */
        public Builder showClouds(boolean show) {
            this.showClouds = show;
            return this;
        }

        public DreamSkyPreset build() {
            return new DreamSkyPreset(this);
        }
    }
}
