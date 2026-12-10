package dev.nemui.sugoi.client.sky;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/**
 * 夢の空を実際に描画するクラス。DreamSkyPreset の設定を読んで描くだけで、設定の追加では触らなくてよい。
 *
 * <h3>描画の基礎知識(初心者向け)</h3>
 * <ul>
 *   <li>画面に絵を出すには「頂点(vertex)」を並べて四角形(quad)を作り、そこにテクスチャ(PNG)を貼る。</li>
 *   <li>空は「プレイヤーを中心にした半径100ブロックの巨大な球(または立方体)」で、その内側に画像を貼っている。
 *       プレイヤーが動いても球は常に自分を中心に追従するので、空は無限に遠く見える。</li>
 *   <li>座標は x=東、y=上、z=南。つまり北は -z 方向。</li>
 *   <li>行列(Matrix4f)は「頂点をカメラの向きに合わせて回転させる」ためのもの。
 *       受け取った frustumMatrix にはカメラの向きが入っているので、これを掛ければ首を振った分だけ空が動く。</li>
 * </ul>
 * 描画の順番: ① 基本色の球 → ② 空テクスチャ → ③ 固定天体。後から描いたものが手前に重なる。
 */
final class DreamSkyRenderer {
    /**
     * 空の球・立方体の半径。バニラの空と同じ100(カメラの描画範囲内に収まる値)。
     */
    private static final float R = 100f;
    /**
     * 球の分割数。大きいほど滑らか(経線64×緯線32)。
     */
    private static final int LON = 64;
    private static final int LAT = 32;

    private DreamSkyRenderer() {
    }

    /**
     * 空を描画する。
     *
     * @param preset        描画する設定
     * @param frustumMatrix カメラの向きを表す行列(LevelRenderer から渡される)
     * @param seconds       経過秒数(回転アニメーション用。一時停止しても進まない描画tick基準)
     */
    static void render(DreamSkyPreset preset, Matrix4f frustumMatrix, float seconds) {
        // --- 描画状態の準備 ---
        RenderSystem.disableDepthTest();   // 空は常に一番奥に描くので、奥行き判定は使わない
        RenderSystem.depthMask(false);     // 奥行きバッファに書き込まない(後で描く地形を邪魔しない)
        RenderSystem.disableCull();        // 球の内側から見るので、裏面を消す処理(カリング)を切る
        RenderSystem.enableBlend();        // 画像の透明部分を透過させる
        RenderSystem.defaultBlendFunc();   // 通常の透明合成: 結果 = 画像 × アルファ + 背景 × (1-アルファ)
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);

        // --- ① 基本色の球(単色) ---
        Integer baseColor = preset.skyColor();
        if (baseColor != null || preset.skyTexture() == null) {
            // 色指定があるか、テクスチャが無いときは単色で塗る(どちらも未指定なら黒)
            int argb = 0xFF000000 | (baseColor != null ? baseColor : 0);
            Matrix4f m = new Matrix4f(frustumMatrix);
            drawSphere(m, null, argb);
        }

        // --- ② 空テクスチャ ---
        if (preset.skyTexture() != null) {
            // 空全体を Y軸(縦軸)まわりに回す。回転速度0なら角度は常に0=固定
            float angle = (float) Math.toRadians(preset.skyRotationDegPerSec() * seconds);
            Matrix4f m = new Matrix4f(frustumMatrix).rotateY(angle);
            if (preset.skyShape() == DreamSkyPreset.SkyShape.DOME) {
                drawSphere(m, preset.skyTexture(), 0xFFFFFFFF);
            } else {
                drawCube(m, preset.skyTexture(), 0xFFFFFFFF);
            }
        }

        // --- ③ 固定天体 ---
        if (preset.bodyTexture() != null) {
            drawBody(preset, frustumMatrix, seconds);
        }

        // --- 描画状態を元に戻す(戻さないと後続の地形描画が壊れる) ---
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }

    // =====================================================================
    //  全天球ドーム(DOME): 横長2:1の画像を球の内側に貼る
    // =====================================================================

    /**
     * 球を描く。texture が null なら単色(argb)、あれば画像を貼る。
     * <p>
     * 球の表面を「経度(横、0〜360度)」と「緯度(縦、+90度=真上〜-90度=真下)」で細かい四角形に分け、
     * 画像の横方向(u)を経度、縦方向(v)を緯度に対応させて貼っている。
     * 経度0度が北、経度が増える向きが東(時計回り)なので、画像は内側から見て左右反転せずに見える。
     * (注意: 毎フレーム頂点を作り直している。1152枚程度なので十分軽いが、気になる場合はキャッシュ化できる。)
     */
    private static void drawSphere(Matrix4f m, ResourceLocation texture, int argb) {
        boolean textured = texture != null;
        beginShader(texture);
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,
                textured ? DefaultVertexFormat.POSITION_TEX_COLOR : DefaultVertexFormat.POSITION_COLOR);

        for (int i = 0; i < LAT; i++) {
            double lat0 = Math.PI / 2 - Math.PI * i / LAT;        // この帯の上端の緯度
            double lat1 = Math.PI / 2 - Math.PI * (i + 1) / LAT;  // 下端の緯度
            float v0 = (float) i / LAT;
            float v1 = (float) (i + 1) / LAT;
            for (int j = 0; j < LON; j++) {
                double lon0 = 2 * Math.PI * j / LON;              // この区画の左端の経度
                double lon1 = 2 * Math.PI * (j + 1) / LON;        // 右端の経度
                float u0 = (float) j / LON;
                float u1 = (float) (j + 1) / LON;
                // 四角形の4頂点(左上 → 右上 → 右下 → 左下)
                sphereVertex(buf, m, lon0, lat0, u0, v0, textured, argb);
                sphereVertex(buf, m, lon1, lat0, u1, v0, textured, argb);
                sphereVertex(buf, m, lon1, lat1, u1, v1, textured, argb);
                sphereVertex(buf, m, lon0, lat1, u0, v1, textured, argb);
            }
        }
        BufferUploader.drawWithShader(buf.buildOrThrow()); // ここで実際にGPUへ送って描画される
    }

    /**
     * 経度・緯度から3D座標を計算して頂点を1つ追加する。
     */
    private static void sphereVertex(BufferBuilder buf, Matrix4f m, double lon, double lat,
                                     float u, float v, boolean textured, int argb) {
        float cosLat = (float) Math.cos(lat);
        float x = R * cosLat * (float) Math.sin(lon);   // 経度90度で東(+x)
        float y = R * (float) Math.sin(lat);            // 緯度90度で真上(+y)
        float z = -R * cosLat * (float) Math.cos(lon);  // 経度0度で北(-z)
        VertexConsumer c = buf.addVertex(m, x, y, z);
        if (textured) c.setUv(u, v);
        c.setColor(argb);
    }

    // =====================================================================
    //  キューブ(CUBE): 1枚の正方形画像を6面すべてに貼る
    // =====================================================================

    /**
     * 立方体の内側の6面に同じ画像を貼る。各面は「左上→右上→右下→左下」の順に頂点を指定し、
     * 画像の四隅(0,0)(1,0)(1,1)(0,1)を対応させている。d は立方体の半分の大きさ。
     */
    private static void drawCube(Matrix4f m, ResourceLocation texture, int argb) {
        beginShader(texture);
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        float d = R;
        // 北面(z=-d)
        face(buf, m, argb, -d, d, -d, d, d, -d, d, -d, -d, -d, -d, -d);
        // 東面(x=+d)
        face(buf, m, argb, d, d, -d, d, d, d, d, -d, d, d, -d, -d);
        // 南面(z=+d)
        face(buf, m, argb, d, d, d, -d, d, d, -d, -d, d, d, -d, d);
        // 西面(x=-d)
        face(buf, m, argb, -d, d, d, -d, d, -d, -d, -d, -d, -d, -d, d);
        // 天井(y=+d): 画像の上辺が北
        face(buf, m, argb, -d, d, -d, d, d, -d, d, d, d, -d, d, d);
        // 床(y=-d): 画像の上辺が北
        face(buf, m, argb, -d, -d, -d, d, -d, -d, d, -d, d, -d, -d, d);
        BufferUploader.drawWithShader(buf.buildOrThrow());
    }

    private static void face(BufferBuilder buf, Matrix4f m, int argb,
                             float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3) {
        buf.addVertex(m, x0, y0, z0).setUv(0f, 0f).setColor(argb); // 左上
        buf.addVertex(m, x1, y1, z1).setUv(1f, 0f).setColor(argb); // 右上
        buf.addVertex(m, x2, y2, z2).setUv(1f, 1f).setColor(argb); // 右下
        buf.addVertex(m, x3, y3, z3).setUv(0f, 1f).setColor(argb); // 左下
    }

    // =====================================================================
    //  固定天体(太陽・月のようなシンボル)
    // =====================================================================

    /**
     * 空の1点に、正方形の画像を1枚貼る。
     * <ol>
     *   <li>まず「真北の地平線の高さ(z=-100)」にある正方形を用意する。</li>
     *   <li>それを仰角ぶん持ち上げ(X軸回転)、方位角ぶん横に回す(Y軸回転)ことで、指定した方向へ移動させる。</li>
     *   <li>自転(Z軸回転)は正方形自身の中心を軸に回る(視線方向がZ軸なので、画像がくるくる回って見える)。</li>
     * </ol>
     * 行列は「後ろに書いたものから先に」頂点へ適用される点に注意(自転 → 仰角 → 方位角の順)。
     */
    private static void drawBody(DreamSkyPreset p, Matrix4f frustumMatrix, float seconds) {
        // 見かけの大きさ(度) → 距離100での正方形の半分の長さ
        float half = (float) (R * Math.tan(Math.toRadians(p.bodySizeDeg() / 2.0)));
        float spin = p.bodyRollDeg() + p.bodySpinDegPerSec() * seconds;

        Matrix4f m = new Matrix4f(frustumMatrix)
                .rotateY((float) Math.toRadians(-p.bodyAzimuthDeg()))   // 方位角: 北から東へ回す
                .rotateX((float) Math.toRadians(p.bodyElevationDeg()))  // 仰角: 地平線から持ち上げる
                .rotateZ((float) Math.toRadians(spin));                 // 自転・傾き

        if (p.bodyBlend() == DreamSkyPreset.BlendMode.ADDITIVE) {
            // 加算合成: 結果 = 背景 + 画像×アルファ。明るい部分が光って見える(バニラの太陽と同じ)
            RenderSystem.blendFuncSeparate(
                    GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        } else {
            RenderSystem.defaultBlendFunc();
        }

        beginShader(p.bodyTexture());
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        buf.addVertex(m, -half, half, -R).setUv(0f, 0f).setColor(0xFFFFFFFF);  // 左上
        buf.addVertex(m, half, half, -R).setUv(1f, 0f).setColor(0xFFFFFFFF);   // 右上
        buf.addVertex(m, half, -half, -R).setUv(1f, 1f).setColor(0xFFFFFFFF);  // 右下
        buf.addVertex(m, -half, -half, -R).setUv(0f, 1f).setColor(0xFFFFFFFF); // 左下
        BufferUploader.drawWithShader(buf.buildOrThrow());

        RenderSystem.defaultBlendFunc(); // 他の描画に影響しないよう通常の合成へ戻す
    }

    /**
     * 使うシェーダー(描画プログラム)とテクスチャを選ぶ。texture が null なら単色用。
     */
    private static void beginShader(ResourceLocation texture) {
        if (texture != null) {
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0, texture);
        } else {
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
        }
    }
}
