package dev.nemui.sugoi.client.sky;

import dev.nemui.sugoi.sugoinemui;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 【拡張ポイント③】sky 名 → 空プリセットの登録所(クライアント専用)。
 * <p>
 * ステータスの {@code sky:"名前"} と同じ名前のプリセットが使われる。
 * 名前が未指定、または登録されていなければ null を返し、バニラの空・霧・天体がそのまま描画される。
 * 登録は {@link DreamSkyContent} から行う。
 */
public final class DreamSkyRegistry {
    private static final Map<String, DreamSkyPreset> PRESETS = new LinkedHashMap<>();
    /**
     * 未登録の sky 名を何度もログに出さないための記録。
     */
    private static final Set<String> WARNED = new HashSet<>();

    private DreamSkyRegistry() {
    }

    /**
     * プリセットを登録する。同じ名前が既にあれば例外(うっかり二重登録の検出用)。
     */
    public static synchronized void register(DreamSkyPreset preset) {
        if (PRESETS.putIfAbsent(preset.name(), preset) != null) {
            throw new IllegalArgumentException("sky 名が重複しています: " + preset.name());
        }
        sugoinemui.LOGGER.info("[DreamSky] 空プリセットを登録しました: {}", preset.name());
    }

    /**
     * sky 名からプリセットを引く。未登録なら警告を1回だけ出して null(= バニラの空)。
     */
    @Nullable
    public static synchronized DreamSkyPreset find(String skyName) {
        DreamSkyPreset preset = PRESETS.get(skyName);
        if (preset == null && WARNED.add(skyName)) {
            sugoinemui.LOGGER.warn("[DreamSky] 未登録の sky 名 '{}' のため、バニラの空を使います", skyName);
        }
        return preset;
    }
}
