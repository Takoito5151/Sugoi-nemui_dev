package dev.nemui.sugoi.dream.terrain;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/**
 * 地形生成用のノイズ道具箱。夢のシードから作られるので、同じ夢なら常に同じ地形になる。
 * <p>
 * 生成後は読み取り専用なので、複数のワールド生成スレッドから同時に呼んでも安全。
 * 戻り値はおおよそ -1.0〜1.0。
 */
public final class DreamNoise {
    private static final int LAYERS = 8;
    private final SimplexNoise[] layers = new SimplexNoise[LAYERS];

    public DreamNoise(long seed) {
        RandomSource random = new XoroshiroRandomSource(seed);
        for (int i = 0; i < LAYERS; i++) {
            layers[i] = new SimplexNoise(random);
        }
    }

    /**
     * 2Dのフラクタルノイズ(オクターブを重ねたもの)。
     *
     * @param scale   大きいほどなだらか(単位はブロック。目安: 丘=100前後、細かい凹凸=20前後)
     * @param octaves 重ねる回数(1〜8)。増やすほど細かい凹凸が足される
     */
    public double fbm2(double x, double z, double scale, int octaves) {
        double sum = 0, amp = 1, norm = 0, freq = 1.0 / scale;
        for (int i = 0; i < octaves; i++) {
            sum += amp * layers[i % LAYERS].getValue(x * freq, z * freq);
            norm += amp;
            amp *= 0.5;
            freq *= 2.0;
        }
        return sum / norm;
    }

    /**
     * 3Dのフラクタルノイズ。浮島や洞窟など、高さ方向にも形が変わる地形用。
     */
    public double fbm3(double x, double y, double z, double scale, int octaves) {
        double sum = 0, amp = 1, norm = 0, freq = 1.0 / scale;
        for (int i = 0; i < octaves; i++) {
            sum += amp * layers[i % LAYERS].getValue(x * freq, y * freq, z * freq);
            norm += amp;
            amp *= 0.5;
            freq *= 2.0;
        }
        return sum / norm;
    }
}
