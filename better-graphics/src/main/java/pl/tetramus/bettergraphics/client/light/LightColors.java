package pl.tetramus.bettergraphics.client.light;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Colours of glowing things. Matching by name also covers most blocks of other mods. */
final class LightColors {
    /** First match wins. */
    private static final Object[][] NAMES = {
            {"soul", 0x35C8FF}, {"copper_torch", 0x5CFF7A}, {"copper_lantern", 0x5CFF7A}, {"redstone_lamp", 0xFFC07C}, {"redstone", 0xFF2A18},
            {"nether_portal", 0xA040FF}, {"end_portal", 0x40C0A0}, {"end_gateway", 0x8060FF}, {"end_rod", 0xFFC8F0}, {"ender_chest", 0x50E0B0},
            {"dragon", 0xB040FF}, {"crying_obsidian", 0x8A30FF}, {"respawn_anchor", 0x9A48FF}, {"amethyst", 0xB060FF}, {"enchanting", 0xC060FF},
            {"ochre_froglight", 0xFFD860}, {"verdant_froglight", 0x80FF90}, {"pearlescent_froglight", 0xFF90E0}, {"sea_lantern", 0x80E8FF},
            {"sea_pickle", 0x90FF80}, {"conduit", 0x60D8FF}, {"beacon", 0xA0F0FF}, {"glow_lichen", 0x80E8B0}, {"sculk", 0x20C8D8},
            {"shroomlight", 0xFF9838}, {"glowstone", 0xFFD080}, {"lava", 0xFF7418}, {"magma", 0xFF5A18}, {"fire", 0xFFA050}, {"jack_o", 0xFFA030},
            {"trial_spawner", 0xFF9030}, {"vault", 0xFF9030}, {"cave_vines", 0xFFB040}, {"glow_berries", 0xFFB040}, {"firefly", 0xE0FF60},
            {"torch", 0xFFC886}, {"lantern", 0xFFC47C}, {"candle", 0xFFCC8C}, {"furnace", 0xFFAA60}, {"smoker", 0xFFAA60}, {"brewing", 0xFFB060}};
    private static final int PLAIN = 0xFFE0B0;
    private static final Map<Block, Integer> BLOCKS = new ConcurrentHashMap<>(), GLASS = new ConcurrentHashMap<>();

    private LightColors() {}

    private static String dye(String id) {
        String best = "";
        for (DyeColor d : DyeColor.values()) if (id.startsWith(d.getSerializedName() + "_") && d.getSerializedName().length() > best.length()) best = d.getSerializedName();
        return best;
    }

    /** Full-strength version of a dye, or 0 when the name has none. */
    private static int dyeColor(String id, double paleness) {
        String name = dye(id);
        for (DyeColor d : DyeColor.values()) {
            if (!d.getSerializedName().equals(name)) continue;
            int c = d.getTextureDiffuseColor(), r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
            double k = 255.0 / Math.max(1, Math.max(r, Math.max(g, b)));
            return (int) (255 * paleness + r * k * (1 - paleness)) << 16 | (int) (255 * paleness + g * k * (1 - paleness)) << 8
                    | (int) (255 * paleness + b * k * (1 - paleness));
        }
        return 0;
    }

    private static int named(String id) {
        if (id.endsWith("candle") || id.endsWith("candle_cake")) {
            int dyed = dyeColor(id, 0.1);
            if (dyed != 0) return dyed;
        }
        for (Object[] entry : NAMES) if (id.contains((String) entry[0])) return (int) entry[1];
        return PLAIN;
    }

    static int of(BlockState state) {
        return BLOCKS.computeIfAbsent(state.getBlock(), b -> named(BuiltInRegistries.BLOCK.getKey(b).getPath()));
    }

    /** Colour of stained glass, 0 for anything else. */
    static int glass(BlockState state) {
        return GLASS.computeIfAbsent(state.getBlock(), b -> {
            String id = BuiltInRegistries.BLOCK.getKey(b).getPath();
            return id.contains("stained_glass") ? dyeColor(id, 0) : 0;
        });
    }

    /** Colour and level (in the top byte) of a held or dropped item, 0 when it does not glow. */
    static int of(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        if (stack.getItem() instanceof BlockItem item) {
            int level = item.getBlock().defaultBlockState().getLightEmission();
            if (level > 0) return level << 24 | of(item.getBlock().defaultBlockState());
        }
        return switch (id) {
            case "lava_bucket" -> 15 << 24 | 0xFF6A10;
            case "blaze_rod", "blaze_powder", "fire_charge" -> 10 << 24 | 0xFF8C20;
            case "glowstone_dust" -> 8 << 24 | 0xFFC860;
            case "glow_berries" -> 9 << 24 | 0xFFB040;
            case "nether_star" -> 12 << 24 | 0xD0E8FF;
            case "magma_cream" -> 7 << 24 | 0xFF7020;
            case "glow_ink_sac", "glow_item_frame" -> 7 << 24 | 0x50F0D0;
            case "amethyst_shard", "echo_shard" -> 5 << 24 | 0xA060FF;
            default -> 0;
        };
    }

    static int of(Entity entity) {
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath();
        switch (id) {
            case "blaze": return 13 << 24 | 0xFF9A28;
            case "magma_cube": return 9 << 24 | 0xFF6018;
            case "glow_squid": return 11 << 24 | 0x40F0D0;
            case "allay": return 9 << 24 | 0x50C8FF;
            case "fireball", "small_fireball": return 13 << 24 | 0xFF8020;
            case "dragon_fireball": return 12 << 24 | 0xC040FF;
            case "wither_skull": return 7 << 24 | 0x6080FF;
            case "spectral_arrow": return 8 << 24 | 0xFFE060;
            case "experience_orb": return 5 << 24 | 0x90FF40;
            case "end_crystal": return 12 << 24 | 0xF070FF;
            default: return entity.isOnFire() ? 12 << 24 | 0xFF8428 : 0;
        }
    }
}
