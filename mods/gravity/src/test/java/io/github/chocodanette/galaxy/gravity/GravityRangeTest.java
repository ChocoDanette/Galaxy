package io.github.chocodanette.galaxy.gravity;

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
}
