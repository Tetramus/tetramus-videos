package dev.netherroofscout;

import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.RedstoneWireBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * Szuka śladów graczy na dachu Netheru. Gra generuje tam tylko bedrock (do y=127) i grzyby,
 * więc każdy inny blok powyżej ktoś musiał postawić.
 */
public final class RoofScanner {
    /** Pierwszy poziom nad bedrockiem, czyli ten, po którym się chodzi. */
    public static final int ROOF_Y = 128;

    private RoofScanner() {}

    public static Finding scan(ChunkAccess chunk, int minBlocks) {
        Finding.Counts counts = new Finding.Counts();
        long sumX = 0, sumY = 0, sumZ = 0;
        int firstSection = chunk.getSectionIndex(ROOF_Y);
        for (int i = firstSection; i < chunk.getSectionsCount(); i++) {
            LevelChunkSection section = chunk.getSection(i);
            if (section.hasOnlyAir() || !section.maybeHas(RoofScanner::isPlayerMade)) continue;
            int baseY = chunk.getSectionYFromSectionIndex(i) << 4;
            for (int y = 0; y < 16; y++)
                for (int z = 0; z < 16; z++)
                    for (int x = 0; x < 16; x++) {
                        BlockState state = section.getBlockState(x, y, z);
                        if (!isPlayerMade(state)) continue;
                        count(counts, state);
                        sumX += x;
                        sumY += baseY + y;
                        sumZ += z;
                    }
        }

        // Najwyższa warstwa bedrocku jest zawsze pełna: brak bloku to przebite wejście.
        int holeX = 0, holeZ = 0;
        LevelChunkSection bedrock = chunk.getSection(firstSection - 1);
        for (int z = 0; z < 16; z++)
            for (int x = 0; x < 16; x++)
                if (!bedrock.getBlockState(x, 15, z).is(Blocks.BEDROCK)) {
                    counts.hole++;
                    holeX = x;
                    holeZ = z;
                }

        Finding.Type type = counts.classify(minBlocks);
        if (type == null) return null;
        int minX = chunk.getPos().getMinBlockX(), minZ = chunk.getPos().getMinBlockZ();
        if (type == Finding.Type.HOLE) return new Finding(type, minX + holeX, ROOF_Y - 1, minZ + holeZ, counts.hole);
        int n = counts.total;
        return new Finding(type, minX + (int) (sumX / n), (int) (sumY / n), minZ + (int) (sumZ / n), n);
    }

    private static boolean isPlayerMade(BlockState s) {
        return !s.isAir() && !s.is(Blocks.BEDROCK) && !s.is(Blocks.BROWN_MUSHROOM) && !s.is(Blocks.RED_MUSHROOM);
    }

    private static void count(Finding.Counts c, BlockState s) {
        c.total++;
        Block b = s.getBlock();
        // Po klasach, nie po tagach Forge: tych drugich nie przysyła zwykły serwer bez Forge.
        if (b == Blocks.NETHER_PORTAL) c.portal++;
        else if (b == Blocks.MAGMA_BLOCK) c.magma++;
        else if (b == Blocks.TURTLE_EGG) c.turtleEgg++;
        else if (b instanceof HopperBlock) c.hopper++;
        else if (b instanceof ChestBlock || b instanceof BarrelBlock || b instanceof ShulkerBoxBlock
                || b instanceof EnderChestBlock) c.storage++;
        else if (b instanceof RedstoneWireBlock || b instanceof DiodeBlock || b instanceof ObserverBlock
                || b instanceof PistonBaseBlock || b instanceof DispenserBlock) c.redstone++;
        else if (b == Blocks.OBSIDIAN || b == Blocks.NETHERRACK || b == Blocks.COBBLESTONE
                || s.is(BlockTags.ICE) || s.is(BlockTags.RAILS)) c.road++;
    }
}
