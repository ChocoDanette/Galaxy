package io.github.chocodanette.galaxy.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

import io.github.chocodanette.galaxy.gravity.PlanetSaplings;

/**
 * Trees grown from saplings planted on a planet's side or underside: the same shapes as the
 * planets' own trees ({@link Trees}), grown along the sapling's up, out of the sapling's wood
 * (an oak sapling grows an oak, a cherry sapling a cherry tree).
 */
final class SaplingTrees {
    private SaplingTrees() {
    }

    static void register() {
        PlanetSaplings.setGrower(SaplingTrees::grow);
    }

    private static boolean grow(ServerLevel level, BlockPos pos, BlockState sapling, Direction up, RandomSource random) {
        Identifier id = BuiltInRegistries.BLOCK.getKey(sapling.getBlock());
        String wood = id.getPath().replace("_sapling", "").replace("_propagule", "");
        Block log = block(id.getNamespace(), wood + "_log", Blocks.OAK_LOG);
        Block leaves = block(id.getNamespace(), wood + "_leaves", Blocks.OAK_LEAVES);
        Trees.Style shape = wood.contains("spruce") ? Trees.Style.SPRUCE
                : wood.contains("birch") ? Trees.Style.BIRCH : Trees.Style.OAK;
        List<Trees.Piece> pieces = new ArrayList<>();
        Trees.shape(shape, new SplittableRandom(random.nextLong()), pieces);
        // The ground block is one step down from the sapling; pieces count height from the ground.
        BlockPos ground = pos.relative(up.getOpposite());
        int[] root = {ground.getX(), ground.getY(), ground.getZ()};
        for (Trees.Piece piece : pieces) {
            if (piece.part() == Trees.Part.TRUNK) {
                BlockPos at = at(root, up, piece);
                if (!at.equals(pos) && !free(level.getBlockState(at))) {
                    return false;
                }
            }
        }
        BlockState trunk = log.defaultBlockState();
        if (trunk.hasProperty(RotatedPillarBlock.AXIS)) {
            trunk = trunk.setValue(RotatedPillarBlock.AXIS, up.getAxis());
        }
        for (Trees.Piece piece : pieces) {
            if (piece.part() == Trees.Part.TRUNK) {
                level.setBlock(at(root, up, piece), trunk, Block.UPDATE_ALL);
            }
        }
        for (Trees.Piece piece : pieces) {
            if (piece.part() == Trees.Part.TRUNK) {
                continue;
            }
            BlockPos at = at(root, up, piece);
            if (free(level.getBlockState(at))) {
                level.setBlock(at, leaves.defaultBlockState(), Block.UPDATE_ALL);
                // Leaves work out how far they are from the trunk on their next tick.
                level.scheduleTick(at, leaves, 1);
            }
        }
        return true;
    }

    private static BlockPos at(int[] root, Direction up, Trees.Piece piece) {
        int[] p = Trees.place(root, up, piece);
        return new BlockPos(p[0], p[1], p[2]);
    }

    private static boolean free(BlockState state) {
        //? if >=26.3 {
        return state.isAir() || state.canBeReplaced() || state.is(BlockTags.SAPLINGS) || state.is(BlockTags.LEAVES);
        //?} else if >=26.2 {
        /*return state.isAir() || state.canBeReplaced() || state.is(net.minecraft.tags.BlockItemTags.SAPLINGS.block()) || state.is(BlockTags.LEAVES);
        *///?} else {
        /*return state.isAir() || state.canBeReplaced() || state.is(BlockTags.SAPLINGS) || state.is(BlockTags.LEAVES);
        *///?}
    }

    private static Block block(String namespace, String path, Block fallback) {
        return BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath(namespace, path))
                .filter(b -> b.defaultBlockState().is(path.endsWith("_log") ? BlockTags.LOGS : BlockTags.LEAVES))
                .orElse(fallback);
    }
}
