package dev.nemui.sugoi.dream.content;

import dev.nemui.sugoi.dream.registry.DreamRuleRegistry;
import dev.nemui.sugoi.dream.registry.DreamTerrainRegistry;
import dev.nemui.sugoi.dream.rule.DreamModifiers;
import dev.nemui.sugoi.dream.terrain.impl.CavesTerrain;
import dev.nemui.sugoi.dream.terrain.impl.FlatVoidTerrain;
import dev.nemui.sugoi.dream.terrain.impl.FloatingIslandsTerrain;
import dev.nemui.sugoi.dream.terrain.impl.OverworldLikeTerrain;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * ★★★ チームメンバーが「地形」と「ルール」を足すときに編集する場所はここだけ ★★★
 * <p>
 * <ul>
 *   <li>新しい地形 → {@link #registerTerrains()} に1行足す(地形クラスは terrain/impl に作る)</li>
 *   <li>新しい生成ルール/建造物/イベント → {@link #registerRules()} に1ブロック足す</li>
 * </ul>
 * ディメンションの生成・永続化(dream/world 以下)は触る必要がない。
 * 詳しい手順は README.md を参照。
 */
public final class DreamContent {
    private static boolean bootstrapped = false;

    private DreamContent() {
    }

    /**
     * FMLCommonSetupEvent から1回だけ呼ばれる。二重呼び出しは無視する。
     */
    public static synchronized void bootstrap() {
        if (bootstrapped) return;
        bootstrapped = true;
        registerTerrains();
        registerRules();
    }

    // =====================================================================
    //  地形ベース(terrainType)の登録 ← 新しい地形はここに足す
    // =====================================================================
    private static void registerTerrains() {
        DreamTerrainRegistry.register("overworld_like", new OverworldLikeTerrain());
        DreamTerrainRegistry.register("floating_islands", new FloatingIslandsTerrain());
        DreamTerrainRegistry.register("flat_void", new FlatVoidTerrain());
        DreamTerrainRegistry.register("caves", new CavesTerrain());
        // 例: DreamTerrainRegistry.register("candy_hills", new CandyHillsTerrain());
    }

    // =====================================================================
    //  生成ルール・建造物・イベントの登録 ← 新しいルールはここに足す
    //  ※ 下のブロックは書き方の見本。ブロックは仮にバニラのものを使っている。
    //    夢専用ブロックができたら差し替えること。
    // =====================================================================
    private static void registerRules() {

        // ---- ルール1: カオス値が高いと、地表に「夢ブロック」が混ざる -------------
        BlockState[] chaosPalette = {
                Blocks.AMETHYST_BLOCK.defaultBlockState(),
                Blocks.CRYING_OBSIDIAN.defaultBlockState(),
                Blocks.GLOWSTONE.defaultBlockState(),
                Blocks.MAGENTA_GLAZED_TERRACOTTA.defaultBlockState()
        };
        DreamRuleRegistry.register(DreamModifiers.builder("chaos_block_scatter")
                .priority(100)
                .chaosAtLeast(20) // カオス値20以上で発動
                .decorate(ctx -> {
                    int attempts = ctx.data().chaosLevel() / 10; // カオス100で1チャンクあたり10回
                    for (int i = 0; i < attempts; i++) {
                        BlockPos top = ctx.randomSurfacePos();
                        if (top == null) continue; // 虚空
                        ctx.setBlock(top.below(), chaosPalette[ctx.random().nextInt(chaosPalette.length)]);
                    }
                })
                .build());

        // ---- ルール2: 特殊値が高いと、珍しい花が咲く -------------------------------
        BlockState[] flowers = {
                Blocks.ALLIUM.defaultBlockState(),
                Blocks.BLUE_ORCHID.defaultBlockState(),
                Blocks.CORNFLOWER.defaultBlockState(),
                Blocks.LILY_OF_THE_VALLEY.defaultBlockState()
        };
        DreamRuleRegistry.register(DreamModifiers.builder("special_flora")
                .priority(200)
                .specialAtLeast(10)
                .decorate(ctx -> {
                    int attempts = ctx.data().specialLevel() / 10;
                    for (int i = 0; i < attempts; i++) {
                        BlockPos pos = ctx.randomSurfacePos();
                        if (pos == null) continue;
                        BlockState flower = flowers[ctx.random().nextInt(flowers.length)];
                        // 空気で、かつその場所に植えられる(下が土や草)ときだけ置く
                        if (ctx.level().isEmptyBlock(pos) && flower.canSurvive(ctx.level(), pos)) {
                            ctx.setBlock(pos, flower);
                        }
                    }
                })
                .build());

        // ---- ルール3: タグ "candy_land" があると、お菓子の塔が建つ ------------------
        DreamRuleRegistry.register(DreamModifiers.builder("candy_land_tower")
                .priority(300)
                .hasTag("candy_land")
                .decorate(ctx -> {
                    if (!ctx.chance(0.25)) return; // 4チャンクに1本くらい
                    BlockPos base = ctx.randomSurfacePos();
                    if (base == null) return;

                    BlockState pink = Blocks.PINK_CONCRETE.defaultBlockState();
                    BlockState white = Blocks.WHITE_CONCRETE.defaultBlockState();

                    // 下から上（y=0..7）へのパターン定義
                    // 各文字列は左(-2)から右(+2)までの5文字
                    String[] rowsFromBottom = {
                            "#....", // y = 0 (下端：接地する杖の軸)
                            "#....", // y = 1
                            "#....", // y = 2
                            "#....", // y = 3
                            "#....", // y = 4
                            "#...#", // y = 5
                            "##.##", // y = 6
                            ".###."  // y = 7 (上端：杖のカーブ部分)
                    };

                    // 0: +Z向き, 1: -X向き, 2: -Z向き, 3: +X向き
                    int facing = ctx.random().nextInt(4);
                    int maxExtendDown = 4; // 段差・斜面の浮き防止として下に伸ばす最大ブロック数

                    for (int y = 0; y < rowsFromBottom.length; y++) {
                        String row = rowsFromBottom[y];
                        for (int col = 0; col < row.length(); col++) {
                            if (row.charAt(col) != '#') continue;

                            // col (0..4) -> 横幅 u (-2..2)
                            int u = col - 2;
                            // カーブの張り出し方向を v (0..2) として与える
                            int v = 0;

                            int[] xz = rotateXZ(u, v, facing);
                            BlockPos targetPos = base.offset(xz[0], y, xz[1]);

                            // キャンディケイン風の白・ピンク縞模様（先端はアクセントに赤も可）
                            BlockState state = (y % 2 == 0) ? white : pink;
                            ctx.setBlock(targetPos, state);

                            // y == 0（軸の足元）のときだけ下へ延長する
                            if (y == 0) {
                                for (int down = 1; down <= maxExtendDown; down++) {
                                    BlockPos belowPos = base.offset(xz[0], -down, xz[1]);
                                    if (!ctx.level().getBlockState(belowPos).canBeReplaced()) {
                                        break;
                                    }
                                    BlockState belowState = ((-down) % 2 == 0) ? white : pink;
                                    ctx.setBlock(belowPos, belowState);
                                }
                            }
                        }
                    }
                })
                .build());

        // ---- ルール4: 特殊値50以上 または タグ "ancient_ruins" で、遺跡が現れる ------
        //     (AND ではなく OR にしたいので condition にラムダで書く例)
        DreamRuleRegistry.register(DreamModifiers.builder("ancient_ruins")
                .priority(300)
                .condition(d -> d.specialLevel() >= 50 || d.hasTag("ancient_ruins"))
                .decorate(ctx -> {
                    if (!ctx.chance(0.12)) return;
                    BlockPos center = ctx.randomSurfacePos();
                    if (center == null) return;
                    for (int dx = -2; dx <= 2; dx++) {
                        for (int dz = -2; dz <= 2; dz++) {
                            boolean wall = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                            ctx.setBlock(center.offset(dx, -1, dz), Blocks.STONE_BRICKS.defaultBlockState()); // 床
                            if (!wall) continue;
                            int wallHeight = 1 + ctx.random().nextInt(3);
                            for (int y = 0; y < wallHeight; y++) {
                                if (ctx.chance(0.3)) continue; // 崩れて欠けている
                                BlockState brick = ctx.chance(0.5)
                                        ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState()
                                        : Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
                                ctx.setBlock(center.offset(dx, y, dz), brick);
                            }
                        }
                    }
                })
                .build());

        // ---- ルール5: タグ "nightmare" で、地面が荒れ、入った瞬間に暗闇になる -------
        DreamRuleRegistry.register(DreamModifiers.builder("nightmare")
                .priority(400)
                .hasTag("nightmare")
                .decorate(ctx -> {
                    for (int i = 0; i < 4; i++) {
                        BlockPos top = ctx.randomSurfacePos();
                        if (top != null) ctx.setBlock(top.below(), Blocks.SOUL_SAND.defaultBlockState());
                    }
                })
                .onPlayerEnter(ctx -> { // ← 「イベント」の見本
                    ctx.player().addEffect(new MobEffectInstance(MobEffects.DARKNESS, 200, 0));
                    ctx.player().displayClientMessage(Component.literal("悪夢の世界に迷い込んだ…"), true);
                })
                .build());

        // ---- ルール6: eventKey "dream_blessing" で、入場時に回復の祝福 --------------
        DreamRuleRegistry.register(DreamModifiers.builder("dream_blessing")
                .priority(500)
                .hasEventKey("dream_blessing")
                .onPlayerEnter(ctx -> {
                    ctx.player().addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0));
                    ctx.player().displayClientMessage(Component.literal("穏やかな夢の祝福を受けた"), true);
                })
                .build());
    }

    /**
     * 2Dのローカル座標 (u, v) を、指定した水平方向の向き (facing) に応じて
     * ワールド座標の水平オフセット (dx, dz) へ回転変換するヘルパーメソッド。
     * <p>
     * - u: 構造物の横幅方向のオフセット（左が負、右が正）
     * - v: 構造物の奥行き／張り出し方向のオフセット
     * - facing: 0〜3 の値で水平4方向を指定（下位2ビットのみ使用）
     *
     * @return int[]{dx, dz} 変換後の X・Z 座標オフセット
     */
    private static int[] rotateXZ(int u, int v, int facing) {
        return switch (facing & 3) {
            case 0 -> new int[]{u, v}; // +Z 方向へカーブ
            case 1 -> new int[]{-v, u}; // -X 方向へカーブ
            case 2 -> new int[]{-u, -v}; // -Z 方向へカーブ
            default -> new int[]{v, -u}; // +X 方向へカーブ
        };
    }
}
