package io.github.chocodanette.galaxy.gravity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import net.minecraft.world.phys.Vec3;

class GravityRangeTest {
    @Test
    void roundedCubeRangeCoversItsCorners() {
        GravityField planet = new GravityField(Vec3.ZERO, 80, 120, 1, GravityField.Shape.ROUNDED_CUBE);
        // Straight above a face: same reach as before.
        assertTrue(planet.contains(new Vec3(0, 119, 0)));
        assertFalse(planet.contains(new Vec3(0, 121, 0)));
        // Just past a corner of the ground (well beyond 120 from the center) is still inside.
        assertTrue(planet.contains(new Vec3(85, 85, 85)));
    }

    @Test
    void ballRangeIsUnchanged() {
        GravityField planet = new GravityField(Vec3.ZERO, 20, 60, 1);
        assertTrue(planet.contains(new Vec3(0, 0, 59.9)));
        assertFalse(planet.contains(new Vec3(35, 35, 35)));
    }

    @Test
    void farOutInABigRangeDownStillPointsAtThePlanet() {
        // 30 blocks above a giant's ground the blend weights are tiny; down must not vanish.
        GravityField giant = new GravityField(Vec3.ZERO, 80, 115, 1, GravityField.Shape.ROUNDED_CUBE);
        GravityWorld world = GravityWorld.of(java.util.List.of(giant));
        for (double height : new double[] {85, 100, 110, 114}) {
            Vec3 down = GravityMath.pull(world, new Vec3(0, height, 0), Double.NaN, null).orElseThrow().down();
            assertEquals(-1.0, down.y, 1.0E-9, "at " + height);
        }
    }
}
