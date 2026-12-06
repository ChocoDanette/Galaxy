package io.github.chocodanette.galaxy.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import io.github.chocodanette.galaxy.gravity.GravityField;

class NewShapesTest {
    private static final Vec3 CENTER = new Vec3(0.5, 100.5, 0.5);

    @Test
    void donutIsARingWithAHole() {
        // Radius 20.5, tube 7: solid within 7 blocks of a circle 13.5 blocks out.
        Planet donut = new Planet(8L, CENTER, 20.5, GravityField.Shape.DONUT, PlanetTheme.VERDANT, 0.0, 1.0);
        assertEquals(Material.CENTER, donut.materialAt(0, 100, 0), "the bedrock marking the middle");
        assertNull(donut.materialAt(1, 100, 0), "the hole");
        assertNull(donut.materialAt(4, 100, 0), "the hole");
        assertNotNull(donut.materialAt(14, 100, 0));
        assertNotNull(donut.materialAt(0, 100, -14));
        assertNotNull(donut.materialAt(14, 106, 0));
        assertNull(donut.materialAt(14, 108, 0));
        assertEquals(Direction.UP, donut.upAt(14, 107, 0));
        assertEquals(Direction.WEST, donut.upAt(6, 100, 0), "inside the hole, down points out to the ring");
        Vec3 spot = donut.landingSpot();
        assertNull(donut.materialAt((int) Math.floor(spot.x), (int) Math.floor(spot.y), (int) Math.floor(spot.z)));
        assertNotNull(donut.materialAt((int) Math.floor(spot.x), (int) Math.floor(spot.y) - 1, (int) Math.floor(spot.z)));
    }

    @Test
    void plateIsFlatWithARoundRim() {
        // Radius 16.5, 3 blocks thick on each side of its middle.
        Planet plate = new Planet(9L, CENTER, 16.5, GravityField.Shape.PLATE, PlanetTheme.VERDANT, 0.0, 1.0);
        assertNotNull(plate.materialAt(5, 103, 0));
        assertNull(plate.materialAt(5, 104, 0));
        assertNotNull(plate.materialAt(5, 97, 0));
        assertEquals(Direction.UP, plate.upAt(5, 104, 0));
        assertEquals(Direction.DOWN, plate.upAt(5, 96, 0));
        assertNotNull(plate.materialAt(16, 100, 0));
        assertNull(plate.materialAt(17, 100, 0));
        assertEquals(Direction.EAST, plate.upAt(17, 100, 0));
    }

    @Test
    void hollowCubeIsABoxShellWithHoles() {
        // Half size 20.5, shell 5 thick: open inside up to 15.5 from the middle.
        Planet box = new Planet(10L, CENTER, 20.5, GravityField.Shape.HOLLOW_CUBE, PlanetTheme.VERDANT, 0.0, 1.0);
        assertEquals(Material.CENTER, box.materialAt(0, 100, 0), "bedrock in the middle of the sun");
        assertEquals(Material.GLOW, box.materialAt(1, 100, 0), "the little sun");
        assertNull(box.materialAt(10, 100, 0));
        assertNotNull(box.materialAt(0, 100, 19));
        assertNull(box.materialAt(0, 100, 21));
        assertNull(box.materialAt(0, 118, 0), "the hole through the top");
        assertNotNull(box.materialAt(8, 118, 0));
        Material ground = box.materialAt(0, 100, -16);
        assertTrue(ground == Material.TOP || ground == Material.SIDE || ground == Material.GLOW, "inner ground is " + ground);
        assertEquals(Direction.SOUTH, box.upAt(0, 100, -15), "inside, down points out onto the wall");
        Vec3 spot = box.landingSpot();
        assertNotNull(box.materialAt((int) Math.floor(spot.x), (int) Math.floor(spot.y) - 1, (int) Math.floor(spot.z)));
    }

    @Test
    void roundShapesTurnGently() {
        for (GravityField.Shape shape : GravityField.Shape.values()) {
            boolean round = new GravityField(CENTER, 20, 40, 1.0, shape).isRound();
            boolean cubeLike = shape == GravityField.Shape.CUBE || shape == GravityField.Shape.ROUNDED_CUBE
                    || shape == GravityField.Shape.HOLLOW_CUBE;
            assertEquals(!cubeLike, round, shape.toString());
        }
        assertFalse(new GravityField(CENTER, 20, 40, 1.0, GravityField.Shape.CUBE).isRound());
    }
}
