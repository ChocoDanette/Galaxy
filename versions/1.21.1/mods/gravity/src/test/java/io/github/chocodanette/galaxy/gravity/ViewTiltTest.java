package io.github.chocodanette.galaxy.gravity;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import org.joml.Quaternionf;
import org.junit.jupiter.api.Test;

import net.minecraft.world.phys.Vec3;

class ViewTiltTest {
    @Test
    void viewRotationStaysFinite() {
        Random random = new Random(1);
        GravityFrame frame = new GravityFrame();
        for (int i = 0; i < 20000; i++) {
            Vec3 trueUp = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
            if (i % 7 == 0) {
                trueUp = new Vec3(0, -1, 0);
            }
            Vec3 step = new Vec3(Math.round(trueUp.x), 0, 0);
            if (step.lengthSqr() == 0) {
                step = new Vec3(0, 1, 0);
            }
            frame.tick(step, new Vec3(0, 0, 1));
            frame.setTrueUp(i % 11 == 0 ? null : trueUp);
            frame.tickViewTilt();
            Quaternionf q = frame.viewRotation(random.nextFloat());
            assertTrue(Float.isFinite(q.x) && Float.isFinite(q.y) && Float.isFinite(q.z) && Float.isFinite(q.w),
                    "step " + i + ": " + q);
        }
    }
}
