package com.tetramus.easyafk;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.PropertyMap;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Everything needed to put a fake player back after a restart. */
class AfkEntry {
    static final Codec<AfkEntry> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("name").forGetter(e -> e.name),
            UUIDUtil.CODEC.fieldOf("owner").forGetter(e -> e.owner),
            Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(e -> e.dimension),
            Vec3.CODEC.fieldOf("pos").forGetter(e -> e.pos),
            Codec.FLOAT.fieldOf("yaw").forGetter(e -> e.yaw),
            Codec.FLOAT.fieldOf("pitch").forGetter(e -> e.pitch),
            ExtraCodecs.PROPERTY_MAP.optionalFieldOf("skin", PropertyMap.EMPTY).forGetter(e -> e.skin),
            Codec.BOOL.fieldOf("attacking").forGetter(e -> e.attacking)
    ).apply(i, AfkEntry::new));

    final String name;
    final UUID owner;
    final ResourceKey<Level> dimension;
    final Vec3 pos;
    final float yaw;
    final float pitch;
    /** The owner's profile properties, so that the fake player looks like them. */
    final PropertyMap skin;
    boolean attacking;

    AfkEntry(String name, UUID owner, ResourceKey<Level> dimension, Vec3 pos, float yaw, float pitch,
            PropertyMap skin, boolean attacking) {
        this.name = name;
        this.owner = owner;
        this.dimension = dimension;
        this.pos = pos;
        this.yaw = yaw;
        this.pitch = pitch;
        this.skin = skin;
        this.attacking = attacking;
    }

    GameProfile createProfile() {
        // Never a real account's UUID, and different per owner: the UUID decides whose saved inventory is loaded.
        UUID id = UUID.nameUUIDFromBytes(("easyAFK:" + owner + ":" + name.toLowerCase(Locale.ROOT))
                .getBytes(StandardCharsets.UTF_8));
        return new GameProfile(id, name, skin);
    }
}
