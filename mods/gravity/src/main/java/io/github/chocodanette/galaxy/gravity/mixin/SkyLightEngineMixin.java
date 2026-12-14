package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LightChunk;
import net.minecraft.world.level.lighting.LayerLightSectionStorage;
import net.minecraft.world.level.lighting.LightEngine;
import net.minecraft.world.level.lighting.SkyLightEngine;

import io.github.chocodanette.galaxy.gravity.light.PlanetSky;

/**
 * Space light from every side of a planet (see {@link PlanetSky}).
 *
 * Vanilla's own sky light (straight down from the top of the world) still runs first. On top
 * of it, every see-through block outside a planet's ground becomes a full-light source, both
 * when a chunk is first lit and whenever a block changes. Vanilla's spreading then carries
 * the light into caves and holes from those sources.
 */
@Mixin(SkyLightEngine.class)
public abstract class SkyLightEngineMixin {
    private static final int FULL = 15;

    @Inject(method = "propagateLightSources", at = @At("TAIL"))
    private void galaxy$spaceSources(ChunkPos pos, CallbackInfo ci) {
        LightEngine<?, ?> self = (LightEngine<?, ?>) (Object) this;
        PlanetSky.Shade shade = PlanetSky.shadeFor(self.chunkSource.getLevel(), pos.x, pos.z);
        if (shade == null) {
            return;
        }
        LightChunk chunk = self.chunkSource.getChunkForLighting(pos.x, pos.z);
        if (chunk == null) {
            return;
        }
        LayerLightSectionStorage<?> storage = self.storage;
        int minX = SectionPos.sectionToBlockCoord(pos.x);
        int minZ = SectionPos.sectionToBlockCoord(pos.z);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        boolean[] open = new boolean[16 * 16 * 16];
        boolean[] empty = new boolean[16 * 16 * 16];
        // One section past the planets on each side, so space right next to them is lit too.
        int fromSection = SectionPos.blockToSectionCoord(shade.minY()) - 1;
        int toSection = SectionPos.blockToSectionCoord(shade.maxY()) + 1;
        for (int sectionY = fromSection; sectionY <= toSection; sectionY++) {
            long sectionNode = SectionPos.asLong(pos.x, sectionY, pos.z);
            if (!storage.storingLightForSection(sectionNode)) {
                continue;
            }
            int minY = SectionPos.sectionToBlockCoord(sectionY);
            boolean any = false;
            for (int ly = 0; ly < 16; ly++) {
                for (int lz = 0; lz < 16; lz++) {
                    for (int lx = 0; lx < 16; lx++) {
                        int i = (ly << 8) | (lz << 4) | lx;
                        int x = minX + lx;
                        int y = minY + ly;
                        int z = minZ + lz;
                        BlockState state = chunk.getBlockState(cursor.set(x, y, z));
                        boolean source = state.getLightBlock(self.chunkSource.getLevel(), cursor) == 0 && !shade.covered(x, y, z);
                        open[i] = source;
                        empty[i] = source && LightEngine.isEmptyShape(state);
                        any |= source;
                    }
                }
            }
            if (!any) {
                continue;
            }
            DataLayer layer = storage.getDataLayerToWrite(sectionNode);
            if (layer == null) {
                continue;
            }
            for (int ly = 0; ly < 16; ly++) {
                for (int lz = 0; lz < 16; lz++) {
                    for (int lx = 0; lx < 16; lx++) {
                        int i = (ly << 8) | (lz << 4) | lx;
                        if (!open[i]) {
                            continue;
                        }
                        boolean wasFull = layer.get(lx, ly, lz) == FULL;
                        if (!wasFull) {
                            layer.set(lx, ly, lz, FULL);
                        }
                        // Light only needs to spread from sources that touch something darker:
                        // a block that isn't a source, or the next section or chunk.
                        boolean edge = lx == 0 || lx == 15 || ly == 0 || ly == 15 || lz == 0 || lz == 15
                                || !open[i - 1] || !open[i + 1] || !open[i - 16] || !open[i + 16]
                                || !open[i - 256] || !open[i + 256];
                        if (edge) {
                            self.enqueueIncrease(BlockPos.asLong(minX + lx, minY + ly, minZ + lz),
                                    LightEngine.QueueEntry.increaseLightFromEmission(FULL, empty[i]));
                        }
                    }
                }
            }
        }
    }

    @Inject(method = "checkNode", at = @At("TAIL"))
    private void galaxy$spaceSourceChanged(long blockNode, CallbackInfo ci) {
        LightEngine<?, ?> self = (LightEngine<?, ?>) (Object) this;
        if (!self.storage.storingLightForSection(SectionPos.blockToSection(blockNode))) {
            return;
        }
        int x = BlockPos.getX(blockNode);
        int y = BlockPos.getY(blockNode);
        int z = BlockPos.getZ(blockNode);
        PlanetSky.Shade shade = PlanetSky.shadeFor(self.chunkSource.getLevel(),
                SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
        if (shade == null) {
            return;
        }
        BlockState state = self.getState(BlockPos.of(blockNode));
        if (state.getLightBlock(self.chunkSource.getLevel(), BlockPos.of(blockNode)) != 0 || shade.covered(x, y, z)) {
            return;
        }
        // Vanilla just treated this block as shaded (or as a plain sky source); it is open
        // space, so it shines at full light again, and spreads that once vanilla's dimming is done.
        self.enqueueIncrease(blockNode, LightEngine.QueueEntry.increaseLightFromEmission(FULL, LightEngine.isEmptyShape(state)));
    }
}
