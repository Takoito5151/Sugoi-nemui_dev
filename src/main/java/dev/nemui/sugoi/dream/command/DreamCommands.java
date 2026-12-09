package dev.nemui.sugoi.dream.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import dev.nemui.sugoi.dream.data.DreamData;
import dev.nemui.sugoi.dream.data.DreamEntry;
import dev.nemui.sugoi.dream.registry.DreamTerrainRegistry;
import dev.nemui.sugoi.dream.world.DreamDimensionManager;
import dev.nemui.sugoi.dream.world.DreamSavedData;
import dev.nemui.sugoi.sugoinemui;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * デバッグ用コマンド。権限レベル2(OP)以上で使える。
 * <pre>
 * /sugoinemui test_dream &lt;terrainType&gt; &lt;chaos&gt; &lt;special&gt; [tag]   指定ステータスの夢を生成して移動
 * /sugoinemui list                                                   生成済みの夢の一覧
 * /sugoinemui remove &lt;夢ID&gt;                                         夢を完全削除(クリーンアップのテスト用)
 * /sugoinemui return                                                 夢からリスポーン地点へ戻る
 * </pre>
 * test_dream は「同じ引数なら同じ夢ID」になるよう決定的に夢IDを作る。
 * そのため、同じコマンドを再実行すると同じ夢に戻れる(永続化・再起動復元のテストに使える)。
 * tag に "none" を指定する、または省略するとタグなしになる。
 */
@EventBusSubscriber(modid = sugoinemui.MOD_ID)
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
                                                .executes(c -> testDream(c, "none"))
                                                .then(Commands.argument("tag", StringArgumentType.word())
                                                        .executes(c -> testDream(c, StringArgumentType.getString(c, "tag"))))))))
                .then(Commands.literal("list").executes(DreamCommands::list))
                .then(Commands.literal("remove")
                        .then(Commands.argument("dreamId", UuidArgument.uuid())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(
                                        DreamSavedData.get(c.getSource().getServer()).ids().stream().map(UUID::toString), b))
                                .executes(DreamCommands::remove)))
                .then(Commands.literal("return").executes(DreamCommands::returnHome)));
    }

    private static int testDream(CommandContext<CommandSourceStack> ctx, String tag) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        String terrain = StringArgumentType.getString(ctx, "terrainType");
        int chaos = IntegerArgumentType.getInteger(ctx, "chaos");
        int special = IntegerArgumentType.getInteger(ctx, "special");

        if (!DreamTerrainRegistry.contains(terrain)) {
            throw new SimpleCommandExceptionType(Component.literal(
                    "未登録の terrainType です: " + terrain + " / 登録済み: " + DreamTerrainRegistry.ids())).create();
        }
        DreamData data = "none".equalsIgnoreCase(tag)
                ? DreamData.of(terrain, chaos, special)
                : DreamData.of(terrain, chaos, special, tag);

        // 同じ引数 → 同じ夢ID。これで「同じ夢に戻れる」ことと「再起動後の復元」をテストできる
        String key = "test_dream:" + data.terrainType() + ":" + data.chaosLevel() + ":" + data.specialLevel() + ":" + data.tags();
        UUID dreamId = UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));

        DreamDimensionManager.teleportToDream(player, dreamId, data);
        ctx.getSource().sendSuccess(() -> Component.literal("夢へ移動しました: " + dreamId + " (" + data.describe() + ")"), true);
        return 1;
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
                    "- " + e.id() + (loaded ? " [ロード中] " : " [未ロード] ") + e.data().describe()), false);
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
