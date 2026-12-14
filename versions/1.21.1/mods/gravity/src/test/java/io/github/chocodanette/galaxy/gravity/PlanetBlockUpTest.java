package io.github.chocodanette.galaxy.gravity;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

class PlanetBlockUpTest {
    @Test
    void uprightUpBecomesTheWayAwayFromThePlanet() {
        for (Direction down : Direction.values()) {
            assertEquals(down, PlanetBlockUp.turn(down, Direction.DOWN));
            assertEquals(down.getOpposite(), PlanetBlockUp.turn(down, Direction.UP));
            for (Direction d : Direction.values()) {
                assertEquals(d, PlanetBlockUp.unturn(down, PlanetBlockUp.turn(down, d)));
            }
            assertEquals(BlockPos.ZERO.relative(down.getOpposite(), 1),
                    PlanetBlockUp.offset(BlockPos.ZERO, down, 0, 1, 0));
        }
    }

    @Test
    void farmlandShapeIsShortOnItsTilledSide() {
        VoxelShape farmland = Block.box(0.0, 0.0, 0.0, 16.0, 15.0, 16.0);
        AABB east = PlanetBlockUp.turnShape(farmland, Direction.WEST).bounds();
        // Hanging toward the west, the tilled top faces east and is 1/16 short there.
        assertEquals(0.0, east.minX, 1.0E-6);
        assertEquals(15.0 / 16.0, east.maxX, 1.0E-6);
        assertEquals(0.0, east.minY, 1.0E-6);
        assertEquals(1.0, east.maxY, 1.0E-6);
    }
}
