package com.tetramus.easyafk;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** The fake players of this world, saved with it. */
class AfkData extends SavedData {
    private static final Codec<AfkData> CODEC = AfkEntry.CODEC.listOf().fieldOf("players")
            .xmap(AfkData::new, AfkData::entries).codec();
    // Forge allows a null data fixer for mods' own formats.
    private static final SavedDataType<AfkData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath("easyafk", "players"), () -> new AfkData(List.of()), CODEC, null);

    private final List<AfkEntry> entries;

    private AfkData(List<AfkEntry> entries) {
        this.entries = new ArrayList<>(entries);
    }

    static AfkData get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    List<AfkEntry> entries() {
        return List.copyOf(entries);
    }

    void add(AfkEntry entry) {
        entries.add(entry);
        setDirty();
    }

    void remove(AfkEntry entry) {
        entries.remove(entry);
        setDirty();
    }
}
