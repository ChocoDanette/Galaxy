package io.github.chocodanette.galaxy.gravity;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.PortalShape;

import io.github.chocodanette.galaxy.gravity.mixin.PortalShapeAccess;

/**
 * Nether portals in any direction on a planet. Vanilla only finds obsidian frames standing
 * upright in the world. Here a frame is also looked for through a {@link TurnedView}: standing
 * up from the planet's side first, then in every other direction (lying flat, upside down).
 * The portal blocks are ordinary vanilla portal blocks that keep the turn ({@link BlockFacings}),
 * so they are drawn, shaped and checked turned, and break like vanilla ones when the frame does.
 */
public final class TurnedPortals {
    private TurnedPortals() {
    }

    /** A frame found around a spot: the turn it stands in, and the shape seen in that turn. */
    public record Found(Direction down, TurnedView view, PortalShape shape) {
    }

    /** The empty frame around this spot in some turned direction, or null. Vanilla upright frames are not looked for here. */
    public static @Nullable Found find(Level level, BlockPos pos) {
        GravityWorld world = PlanetFluids.worldOf(level);
        if (world == null) {
            return null;
        }
        Direction planetDown = PlanetFluids.downAt(world, pos);
        List<Direction> downs = new ArrayList<>();
        downs.add(planetDown);
        for (Direction down : Direction.values()) {
            if (!downs.contains(down)) {
                downs.add(down);
            }
        }
        for (Direction down : downs) {
            if (down == Direction.DOWN) {
                continue;
            }
            TurnedView view = new TurnedView(level, pos, down);
            for (Direction.Axis axis : new Direction.Axis[] {Direction.Axis.X, Direction.Axis.Z}) {
                PortalShape shape = new PortalShape(view.asAccessor(), pos, axis);
                if (shape.isValid() && ((PortalShapeAccess) shape).galaxy$numPortalBlocks() == 0) {
                    return new Found(down, view, shape);
                }
            }
        }
        return null;
    }

    /** Fills the frame with portal blocks that keep its turn. */
    public static void build(Level level, Found found) {
        PortalShapeAccess shape = (PortalShapeAccess) found.shape();
        BlockState portal = Blocks.NETHER_PORTAL.defaultBlockState().setValue(NetherPortalBlock.AXIS, shape.galaxy$axis());
        BlockPos bottomLeft = shape.galaxy$bottomLeft();
        for (int up = 0; up < shape.galaxy$height(); up++) {
            for (int right = 0; right < shape.galaxy$width(); right++) {
                BlockPos real = found.view().real(bottomLeft.above(up).relative(shape.galaxy$rightDir(), right));
                BlockFacings.set(level, real, found.down());
                level.setBlock(real, portal, 18);
            }
        }
    }
}
