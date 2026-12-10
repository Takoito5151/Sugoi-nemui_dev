package dev.nemui.sugoi.dream.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import dev.nemui.sugoi.dream.data.DreamData;
import dev.nemui.sugoi.dream.data.DreamEntry;
import dev.nemui.sugoi.dream.data.DreamIdentity;
import dev.nemui.sugoi.dream.registry.DreamTerrainRegistry;
import dev.nemui.sugoi.dream.status.DreamStatus;
import dev.nemui.sugoi.dream.status.DreamStatusParser;
import dev.nemui.sugoi.dream.world.DreamDimensionManager;
import dev.nemui.sugoi.dream.world.DreamSavedData;
import dev.nemui.sugoi.sugoinemui;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.CompoundTagArgument;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.List;
import java.util.UUID;

/**
 * デバッグ用コマンド。権限レベル2(OP)以上で使える。
 * <pre>
 * /sugoinemui test_dream &lt;terrainType&gt; &lt;chaos&gt; &lt;special&gt; [tag] [{ステータス}]
 * /sugoinemui set_status &lt;夢ID&gt; {ステータス}
 * /sugoinemui list
 * /sugoinemui remove &lt;夢ID&gt;
 * /sugoinemui return
 * </pre>
 *
 * <h3>ステータス引数 {…}</h3>
 * Minecraft 標準の NBT(SNBT)書式。キー/値・数値の型・リスト・入れ子がそのまま書ける。
 * <pre>
 * /sugoinemui test_dream flat_void 0 0 candy_land {sky:"cosmic_sky"}
 * /sugoinemui test_dream flat_void 0 0 candy_land {sky:"cosmic_sky",structures:{buildings:["A","B"]},decorations:["A","B"],events:["E1","E2"],instability:20.0d}
 * /sugoinemui test_dream flat_void 0 0 candy_land {"空":"cosmic_sky","不安定値":20.0d}   ← 日本語キーは "" で囲む
 * </pre>
 * 項目を増やすときはコマンドの変更は不要(DreamStatusKeys / DreamStatusParser に足すだけ)。
 *
 * <h3>夢の同一性</h3>
 * 夢IDは <b>地形・カオス・特殊値・タグ</b>から決まる({@link DreamIdentity})。ステータス({…})は含まれない。
 * よって「sky だけ変えて同じコマンドをもう一度」実行すると、<b>同じ夢ディメンションのまま sky だけが入れ替わる</b>。
 * ステータスを省略した場合は、その夢に保存済みのステータスがそのまま使われる。
 */
@EventBusSubscriber(modid = sugoinemui.MODID)
public final class DreamCommands {
    private DreamCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("sugoinemui")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("test_dream")
                        .then(Commands.argument("terrainType", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(DreamTerrainRegistry.ids(), b))
                                .then(Commands.argument("chaos", IntegerArgumentType.integer(0))
                                        .then(Commands.argument("special", IntegerArgumentType.integer(0))
                                                .executes(c -> testDream(c, "none", null))
                                                .then(Commands.argument("tag", StringArgumentType.word())
                                                        .executes(c -> testDream(c, StringArgumentType.getString(c, "tag"), null))
                                                        .then(Commands.argument("status", CompoundTagArgument.compoundTag())
                                                                .executes(c -> testDream(c,
                                                                        StringArgumentType.getString(c, "tag"),
                                                                        CompoundTagArgument.getCompoundTag(c, "status")))))))))
                .then(Commands.literal("set_status")
                        .then(Commands.argument("dreamId", UuidArgument.uuid())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(
                                        DreamSavedData.get(c.getSource().getServer()).ids().stream().map(UUID::toString), b))
                                .then(Commands.argument("status", CompoundTagArgument.compoundTag())
                                        .executes(DreamCommands::setStatus))))
                .then(Commands.literal("list").executes(DreamCommands::list))
                .then(Commands.literal("remove")
                        .then(Commands.argument("dreamId", UuidArgument.uuid())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(
                                        DreamSavedData.get(c.getSource().getServer()).ids().stream().map(UUID::toString), b))
                                .executes(DreamCommands::remove)))
                .then(Commands.literal("return").executes(DreamCommands::returnHome)));
    }

    private static int testDream(CommandContext<CommandSourceStack> ctx, String tag,
                                 net.minecraft.nbt.CompoundTag statusTag) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        String terrain = StringArgumentType.getString(ctx, "terrainType");
        int chaos = IntegerArgumentType.getInteger(ctx, "chaos");
        int special = IntegerArgumentType.getInteger(ctx, "special");

        if (!DreamTerrainRegistry.contains(terrain)) {
            throw error("未登録の terrainType です: " + terrain + " / 登録済み: " + DreamTerrainRegistry.ids());
        }
        DreamData data = "none".equalsIgnoreCase(tag)
                ? DreamData.of(terrain, chaos, special)
                : DreamData.of(terrain, chaos, special, tag);

        // ステータス({…})は任意。省略時は null = 「保存済みのステータスを変えない」
        DreamStatus status = statusTag == null ? null : parseStatus(ctx, statusTag);

        // 夢ID = 同一性(地形・数値・タグ)のみから決まる。sky が違っても同じIDになる
        UUID dreamId = DreamIdentity.idOf(data);
        boolean existed = DreamSavedData.get(ctx.getSource().getServer()).find(dreamId).isPresent();

        DreamDimensionManager.teleportToDream(player, dreamId, data, status);

        DreamStatus now = DreamSavedData.get(ctx.getSource().getServer()).find(dreamId)
                .map(DreamEntry::status).orElse(DreamStatus.EMPTY);
        ctx.getSource().sendSuccess(() -> Component.literal(
                (existed ? "既存の夢へ移動しました: " : "夢を新規作成して移動しました: ") + dreamId
                        + " (" + data.describe() + ") 適用中ステータス=" + now.describe()), true);
        return 1;
    }

    private static int setStatus(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        UUID id = UuidArgument.getUuid(ctx, "dreamId");
        DreamStatus status = parseStatus(ctx, CompoundTagArgument.getCompoundTag(ctx, "status"));
        boolean ok = DreamDimensionManager.applyStatus(ctx.getSource().getServer(), id, status);
        if (!ok) throw error("該当する夢がありません: " + id);
        ctx.getSource().sendSuccess(() -> Component.literal("ステータスを更新しました(中にいるプレイヤーへ同期済み): " + status.describe()), true);
        return 1;
    }

    /**
     * SNBT を検証・正規化して DreamStatus にする。未知のキーは保持しつつ、チャットで知らせる。
     */
    private static DreamStatus parseStatus(CommandContext<CommandSourceStack> ctx,
                                           net.minecraft.nbt.CompoundTag tag) throws CommandSyntaxException {
        DreamStatus status;
        try {
            status = DreamStatusParser.parse(tag);
        } catch (IllegalArgumentException e) {
            throw error(e.getMessage());
        }
        List<String> unknown = DreamStatusParser.unknownKeys(status);
        if (!unknown.isEmpty()) {
            ctx.getSource().sendSystemMessage(Component.literal(
                    "※ 未知のキーは保存されますが、現在は何も起こしません: " + unknown));
        }
        return status;
    }

    private static CommandSyntaxException error(String message) {
        return new SimpleCommandExceptionType(Component.literal(message)).create();
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        var server = ctx.getSource().getServer();
        var entries = DreamSavedData.get(server).entries();
        if (entries.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.literal("生成済みの夢はありません"), false);
            return 0;
        }
        for (DreamEntry e : entries) {
            boolean loaded = DreamDimensionManager.find(server, e.id()).isPresent();
            ctx.getSource().sendSuccess(() -> Component.literal(
                    "- " + e.id() + (loaded ? " [ロード中] " : " [未ロード] ") + e.data().describe()
                            + " status=" + e.status().describe()), false);
        }
        return entries.size();
    }

    private static int remove(CommandContext<CommandSourceStack> ctx) {
        UUID id = UuidArgument.getUuid(ctx, "dreamId");
        boolean removed = DreamDimensionManager.remove(ctx.getSource().getServer(), id);
        ctx.getSource().sendSuccess(() -> Component.literal(removed ? "夢を削除しました: " + id : "該当する夢がありません: " + id), true);
        return removed ? 1 : 0;
    }

    private static int returnHome(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        DreamDimensionManager.evacuate(ctx.getSource().getPlayerOrException());
        return 1;
    }
}
