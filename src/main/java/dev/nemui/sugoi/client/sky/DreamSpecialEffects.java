package dev.nemui.sugoi.client.sky;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * 夢ディメンション専用の空の描画設定(クライアント専用)。
 * <p>
 * dimension_type/dream.json の "effects": "sugoinemui:dream" によって、全ての夢ディメンションがこのクラスを使う。
 * どの空を出すかは ClientDreamSkyState(サーバーから同期された夢ステータス)で決まる。
 * <ul>
 *   <li>該当するプリセットが無い → false/バニラ相当を返し、<b>バニラの空・太陽・月・雲がそのまま描画される</b></li>
 *   <li>該当するプリセットがある → 自前で空を描いて true を返す(バニラの空描画は丸ごとスキップされる)</li>
 * </ul>
 * 引数の初期値(雲の高さ192・地面あり・通常の空)はバニラのオーバーワールドと同じ。
 */
public class DreamSpecialEffects extends DimensionSpecialEffects {

    public DreamSpecialEffects() {
        super(192.0F, true, SkyType.NORMAL, false, false);
    }

    /**
     * 空の描画。true を返すと、バニラの空(太陽・月・星・空の色)の描画が全て置き換わる。
     */
    @Override
    public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f frustumMatrix,
                             Camera camera, Matrix4f projectionMatrix, boolean isFoggy, Runnable setupFog) {
        DreamSkyPreset preset = ClientDreamSkyState.presetFor(level.dimension());
        if (preset == null) return false; // 設定なし → バニラに任せる

        setupFog.run();
        // 溶岩・粉雪の中、濃霧の場所ではバニラも空を描かないので、それに合わせて何も描かない
        FogType fluid = camera.getFluidInCamera();
        if (isFoggy || fluid == FogType.LAVA || fluid == FogType.POWDER_SNOW) return true;

        DreamSkyRenderer.render(preset, frustumMatrix, (ticks + partialTick) / 20.0f);
        return true;
    }

    /**
     * 雲。プリセットが「雲を見せない」設定のときだけ true(= バニラの雲描画をキャンセル)を返す。
     */
    @Override
    public boolean renderClouds(ClientLevel level, int ticks, float partialTick, PoseStack poseStack,
                                double camX, double camY, double camZ,
                                Matrix4f modelViewMatrix, Matrix4f projectionMatrix) {
        DreamSkyPreset preset = ClientDreamSkyState.presetFor(level.dimension());
        return preset != null && !preset.showClouds();
    }

    /**
     * 霧の明るさ補正はバニラのオーバーワールドと同じ。
     * (プリセットの霧の色の上書きは、確実に最後に適用される ViewportEvent.ComputeFogColor で行っている。
     * → DreamClientEvents を参照)
     */
    @Override
    public Vec3 getBrightnessDependentFogColor(Vec3 fogColor, float brightness) {
        return fogColor.multiply(brightness * 0.94F + 0.06F, brightness * 0.94F + 0.06F, brightness * 0.91F + 0.09F);
    }

    @Override
    public boolean isFoggyAt(int x, int y) {
        return false;
    }
}
