package io.github.chocodanette.galaxy.worldgen;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** Lakes keep their water: no lake block can flow anywhere but into ground or more water. */
class LakesTest {
    @Test
    void lakesHoldTheirWater() {
        Galaxy g = new Galaxy(-1605061076045144362L, Realm.OVERWORLD);
        for (Vec3 at : new Vec3[] {new Vec3(-27, 29, 73), new Vec3(-58, -317, 55)}) {
            for (Planet p : GalaxyLayout.planetsNear(g, at, 0)) {
                int water = 0;
                int leaks = 0;
                int r = (int) Math.ceil(p.extent()) + 1;
                for (int x = (int) p.center().x - r; x <= p.center().x + r; x++)
                    for (int y = (int) p.center().y - r; y <= p.center().y + r; y++)
                        for (int z = (int) p.center().z - r; z <= p.center().z + r; z++) {
                            if (!p.liquidAt(x, y, z)) continue;
                            water++;
                            Direction up = p.upAt(x, y, z);
                            for (Direction d : Direction.values()) {
                                if (d == up) continue;
                                int nx = x + d.getStepX(), ny = y + d.getStepY(), nz = z + d.getStepZ();
                                if (!p.liquidAt(nx, ny, nz) && p.materialAt(nx, ny, nz) == null) leaks++;
                            }
                        }
                assertTrue(leaks == 0, leaks + " leaks on " + p);
            }
        }
    }
}
