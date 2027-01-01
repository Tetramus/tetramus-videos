package dev.netherroofscout;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TripWireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Migawka świata na jedno planowanie drogi; wyniki są zapamiętywane, więc nie trzymać jej dłużej. */
final class LevelTerrain implements Terrain {
    private final ClientLevel level;
    private final Long2ObjectOpenHashMap<Cell> cache = new Long2ObjectOpenHashMap<>();

    LevelTerrain(ClientLevel level) {
        this.level = level;
    }

    @Override
    public Cell at(int x, int y, int z) {
        long key = BlockPos.asLong(x, y, z);
        Cell cell = cache.get(key);
        if (cell == null) cache.put(key, cell = compute(new BlockPos(x, y, z)));
        return cell;
    }

    private Cell compute(BlockPos pos) {
        // ClientLevel.hasChunk zawsze zwraca true, dlatego pytamy źródło chunków.
        if (!level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)
                || !level.getWorldBorder().isWithinBounds(pos)) return Cell.UNKNOWN;
        BlockState s = level.getBlockState(pos);
        if (s.isAir()) return Cell.OPEN;
        if (!s.getFluidState().isEmpty() || s.is(BlockTags.FIRE) || s.is(BlockTags.CAMPFIRES) || s.is(BlockTags.PORTALS)
                || s.is(Blocks.NETHER_PORTAL) || s.is(Blocks.END_PORTAL) || s.is(Blocks.MAGMA_BLOCK)
                || s.is(Blocks.CACTUS) || s.is(Blocks.WITHER_ROSE) || s.is(Blocks.SWEET_BERRY_BUSH)
                || s.is(Blocks.POWDER_SNOW) || s.is(Blocks.COBWEB) || s.is(Blocks.TURTLE_EGG)
                || s.getBlock() instanceof BasePressurePlateBlock || s.getBlock() instanceof TripWireBlock) return Cell.DANGER;
        VoxelShape shape = s.getCollisionShape(level, pos);
        if (shape.isEmpty()) return Cell.OPEN;
        if (s.isCollisionShapeFullBlock(level, pos) || s.is(Blocks.SOUL_SAND)) return Cell.SOLID;
        return shape.max(Direction.Axis.Y) <= 0.6 ? Cell.LOW : Cell.BLOCKED;
    }
}
