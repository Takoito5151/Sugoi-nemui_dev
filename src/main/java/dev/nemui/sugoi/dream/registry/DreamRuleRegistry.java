package dev.nemui.sugoi.dream.registry;

import dev.nemui.sugoi.dream.data.DreamData;
import dev.nemui.sugoi.dream.rule.DreamModifier;
import dev.nemui.sugoi.sugoinemui;

import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 【拡張ポイント②】生成ルール・建造物・イベント条件(DreamModifier)の登録所。
 * <p>
 * 「カオス値が◯◯以上ならこのブロックを混ぜる」「特定タグがあれば建造物を生成する」
 * といったルールを登録する。登録は {@code DreamContent#registerRules()} から行う。
 * <p>
 * 適用順は {@link DreamModifier#priority()} の昇順(小さいほど先)。同じ値なら登録順。
 */
public final class DreamRuleRegistry {
    private static final List<DreamModifier> MODIFIERS = new CopyOnWriteArrayList<>();

    private DreamRuleRegistry() {
    }

    /**
     * ルールを登録する。同じIDが既にあれば例外(うっかり二重登録の検出用)。
     */
    public static synchronized void register(DreamModifier modifier) {
        for (DreamModifier existing : MODIFIERS) {
            if (existing.id().equals(modifier.id())) {
                throw new IllegalArgumentException("DreamModifier の id が重複しています: " + modifier.id());
            }
        }
        MODIFIERS.add(modifier);
        MODIFIERS.sort(Comparator.comparingInt(DreamModifier::priority));
        sugoinemui.LOGGER.info("[Dream] ルールを登録しました: {} (priority={})", modifier.id(), modifier.priority());
    }

    /**
     * 全ルール(優先度順)。
     */
    public static List<DreamModifier> all() {
        return List.copyOf(MODIFIERS);
    }

    /**
     * 指定の DreamData に適用されるルールだけを優先度順で返す。
     */
    public static List<DreamModifier> activeFor(DreamData data) {
        return MODIFIERS.stream().filter(m -> m.appliesTo(data)).toList();
    }
}
