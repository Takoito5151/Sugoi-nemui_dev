package dev.nemui.sugoi.dream.world;

import dev.nemui.sugoi.dream.data.DreamData;
import dev.nemui.sugoi.dream.data.DreamEntry;
import dev.nemui.sugoi.dream.status.DreamStatus;
import dev.nemui.sugoi.sugoinemui;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.*;

/**
 * 生成済みの夢ディメンション一覧(夢ID → DreamData)をワールドに保存するクラス。
 * <p>
 * オーバーワールドのデータストレージ(world/data/sugoinemui_dreams.dat)に保存される。
 * ワールド再読み込み・サーバー再起動後は、この一覧をもとに
 * {@link DreamDimensionManager#restoreAll} がディメンションを復元する。
 * <p>
 * 1件ずつ個別に読み込むので、一部のデータが壊れていても残りは復元できる。
 */
public class DreamSavedData extends SavedData {
    /**
     * 保存ファイル名(拡張子なし)。変更すると既存データが読めなくなる。
     */
    public static final String NAME = "sugoinemui_dreams";
    private static final int FORMAT_VERSION = 1;

    public static final SavedData.Factory<DreamSavedData> FACTORY =
            // 第3引数(DataFixTypes)はMod独自データなので null
            new SavedData.Factory<>(DreamSavedData::new, DreamSavedData::load, null);

    /**
     * 登録順を保つため LinkedHashMap。
     */
    private final Map<UUID, DreamEntry> entries = new LinkedHashMap<>();

    /**
     * オーバーワールドのストレージから取得する(無ければ新規作成)。サーバースレッドから呼ぶこと。
     */
    public static DreamSavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    // ---- 参照・更新 API(変更したら必ず setDirty() して保存対象にする) ----

    public Optional<DreamEntry> find(UUID id) {
        return Optional.ofNullable(entries.get(id));
    }

    public DreamEntry put(UUID id, DreamData data, long gameTime) {
        return put(id, data, gameTime, DreamStatus.EMPTY);
    }

    public DreamEntry put(UUID id, DreamData data, long gameTime, DreamStatus status) {
        DreamEntry entry = new DreamEntry(id, data, gameTime, status);
        entries.put(id, entry);
        setDirty();
        return entry;
    }

    /**
     * 現在適用中のステータス(sky など)を差し替える。DreamData(夢の同一性)は変えない。
     * 変更があれば保存対象にする。
     *
     * @return 更新後のエントリ(夢が存在しなければ empty)
     */
    public Optional<DreamEntry> updateStatus(UUID id, DreamStatus status) {
        DreamEntry old = entries.get(id);
        if (old == null) return Optional.empty();
        if (old.status().equals(status)) return Optional.of(old); // 変化なしなら保存しない
        DreamEntry updated = old.withStatus(status);
        entries.put(id, updated);
        setDirty();
        return Optional.of(updated);
    }

    /**
     * 記録を消す。消えたら true。※ディメンション本体の削除は DreamDimensionManager#remove を使うこと。
     */
    public boolean remove(UUID id) {
        boolean removed = entries.remove(id) != null;
        if (removed) setDirty();
        return removed;
    }

    public List<DreamEntry> entries() {
        return List.copyOf(entries.values());
    }

    public Set<UUID> ids() {
        return Set.copyOf(entries.keySet());
    }

    // ---- NBT 入出力 ----

    public static DreamSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        DreamSavedData data = new DreamSavedData();
        ListTag list = tag.getList("dreams", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            // 1件が壊れていても他は読む(resultOrPartial で握りつぶさずログに出す)
            DreamEntry.CODEC.parse(NbtOps.INSTANCE, list.getCompound(i))
                    .resultOrPartial(err -> sugoinemui.LOGGER.error("[Dream] 夢データの読み込みに失敗しました: {}", err))
                    .ifPresent(e -> data.entries.put(e.id(), e));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("format_version", FORMAT_VERSION);
        ListTag list = new ListTag();
        for (DreamEntry entry : entries.values()) {
            DreamEntry.CODEC.encodeStart(NbtOps.INSTANCE, entry)
                    .resultOrPartial(err -> sugoinemui.LOGGER.error("[Dream] 夢データの保存に失敗しました: {}", err))
                    .ifPresent(list::add);
        }
        tag.put("dreams", list);
        return tag;
    }
}
