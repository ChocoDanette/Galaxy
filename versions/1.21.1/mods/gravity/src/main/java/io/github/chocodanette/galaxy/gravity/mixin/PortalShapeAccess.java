package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.portal.PortalShape;

/** Reads a nether portal frame found by vanilla, to build it turned (see {@code TurnedPortals}). */
@Mixin(PortalShape.class)
public interface PortalShapeAccess {
    @Accessor("axis")
    Direction.Axis galaxy$axis();

    @Accessor("rightDir")
    Direction galaxy$rightDir();

    @Accessor("numPortalBlocks")
    int galaxy$numPortalBlocks();

    @Accessor("bottomLeft")
    BlockPos galaxy$bottomLeft();

    @Accessor("height")
    int galaxy$height();

    @Accessor("width")
    int galaxy$width();
}
