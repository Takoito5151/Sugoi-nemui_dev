package dev.nemui.sugoi.dream.rule;

import dev.nemui.sugoi.dream.data.DreamData;
import dev.nemui.sugoi.dream.rule.DreamModifier.DecorateContext;
import dev.nemui.sugoi.dream.rule.DreamModifier.EnterContext;

import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * DreamModifier を「条件 → 処理」の形で手軽に作るためのビルダー集。
 * <pre>{@code
 * DreamRuleRegistry.register(DreamModifiers.builder("my_rule")
 *         .chaosAtLeast(30)              // カオス値が30以上 かつ
 *         .hasTag("candy_land")          // タグ candy_land がある夢だけ
 *         .decorate(ctx -> { ... })      // チャンク生成時の処理
 *         .onPlayerEnter(ctx -> { ... }) // 入場時の処理(省略可)
 *         .build());
 * }</pre>
 * 条件メソッドは<b>すべて AND で結合</b>される。OR や複雑な条件は
 * {@link Builder#condition(Predicate)} にラムダで書く。
 */
public final class DreamModifiers {
    private DreamModifiers() {
    }

    public static Builder builder(String id) {
        return new Builder(id);
    }

    public static final class Builder {
        private final String id;
        private int priority = 1000;
        private Predicate<DreamData> condition = d -> true;
        private Consumer<DecorateContext> decorate;
        private Consumer<EnterContext> enter;

        private Builder(String id) {
            this.id = id;
        }

        /**
         * 適用順(小さいほど先)。
         */
        public Builder priority(int priority) {
            this.priority = priority;
            return this;
        }

        /**
         * 任意の条件を追加(これまでの条件との AND)。OR 条件はここにラムダで書く。
         */
        public Builder condition(Predicate<DreamData> extra) {
            this.condition = this.condition.and(extra);
            return this;
        }

        public Builder chaosAtLeast(int value) {
            return condition(d -> d.chaosLevel() >= value);
        }

        public Builder specialAtLeast(int value) {
            return condition(d -> d.specialLevel() >= value);
        }

        public Builder hasTag(String tag) {
            return condition(d -> d.hasTag(tag));
        }

        public Builder hasEventKey(String key) {
            return condition(d -> d.hasEventKey(key));
        }

        public Builder terrain(String terrainType) {
            return condition(d -> d.terrainType().equals(terrainType));
        }

        /**
         * チャンク生成時の飾り付け処理。
         */
        public Builder decorate(Consumer<DecorateContext> action) {
            this.decorate = action;
            return this;
        }

        /**
         * プレイヤーが夢に入ったときの処理。
         */
        public Builder onPlayerEnter(Consumer<EnterContext> action) {
            this.enter = action;
            return this;
        }

        public DreamModifier build() {
            return new Simple(id, priority, condition, decorate, enter);
        }
    }

    /**
     * ビルダーが作る標準実装。
     */
    private record Simple(String id, int priority, Predicate<DreamData> condition,
                          Consumer<DecorateContext> decorateAction,
                          Consumer<EnterContext> enterAction) implements DreamModifier {
        @Override
        public boolean appliesTo(DreamData data) {
            return condition.test(data);
        }

        @Override
        public void decorate(DecorateContext ctx) {
            if (decorateAction != null) decorateAction.accept(ctx);
        }

        @Override
        public void onPlayerEnter(EnterContext ctx) {
            if (enterAction != null) enterAction.accept(ctx);
        }
    }
}
