package io.github.chocodanette.galaxy.gravity.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import io.github.chocodanette.galaxy.gravity.GravityFrames;
import io.github.chocodanette.galaxy.gravity.PlanetSpawning;

/** Natural spawning that finds the floors of planets, on every side (see {@link PlanetSpawning}). */
@Mixin(NaturalSpawner.class)
public abstract class NaturalSpawnerMixin {
    private static final String SPAWN_AT = "spawnCategoryForPosition(Lnet/minecraft/world/entity/MobCategory;"
            + "Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/ChunkAccess;"
            + "Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/NaturalSpawner$SpawnPredicate;"
            + "Lnet/minecraft/world/level/NaturalSpawner$AfterSpawnCallback;)V";

    @Inject(method = "getRandomPosWithin", at = @At("HEAD"), cancellable = true)
    private static void galaxy$planetFloor(Level level, LevelChunk chunk, CallbackInfoReturnable<BlockPos> cir) {
        if (level instanceof ServerLevel server) {
            BlockPos spot = PlanetSpawning.randomSpot(server, chunk);
            if (spot != null) {
                cir.setReturnValue(spot);
            }
        }
    }

    @WrapOperation(method = SPAWN_AT, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos$MutableBlockPos;set(III)Lnet/minecraft/core/BlockPos$MutableBlockPos;"))
    private static BlockPos.MutableBlockPos galaxy$groupAlongFloor(BlockPos.MutableBlockPos pos, int x, int y, int z,
            Operation<BlockPos.MutableBlockPos> original,
            @Local(argsOnly = true) ServerLevel level, @Local(argsOnly = true) BlockPos start) {
        BlockPos spot = PlanetSpawning.groupSpot(level, start, x, y, z);
        return original.call(pos, spot.getX(), spot.getY(), spot.getZ());
    }

    @WrapOperation(method = SPAWN_AT, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;snapTo(DDDFF)V"))
    private static void galaxy$feetOnFloor(Mob mob, double x, double y, double z, float yRot, float xRot,
            Operation<Void> original, @Local(argsOnly = true) ServerLevel level, @Local BlockPos.MutableBlockPos pos) {
        Vec3 feet = PlanetSpawning.feet(level, pos);
        original.call(mob, feet.x, feet.y, feet.z, yRot, xRot);
        // Turn it to stand on that floor now, so the "does it fit here" check uses the right hitbox.
        GravityFrames.standOnPlanet(mob);
    }

    @Inject(method = "isValidSpawnPostitionForType", at = @At("HEAD"), cancellable = true)
    private static void galaxy$notCrowded(ServerLevel level, MobCategory category, StructureManager structures,
            ChunkGenerator generator, MobSpawnSettings.SpawnerData data, BlockPos.MutableBlockPos pos, double distance,
            CallbackInfoReturnable<Boolean> cir) {
        if (PlanetSpawning.crowded(level, category, pos)) {
            cir.setReturnValue(false);
        }
    }

    @WrapOperation(method = "isValidSpawnPostitionForType", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/EntityType;getSpawnAABB(DDD)Lnet/minecraft/world/phys/AABB;"))
    private static AABB galaxy$standingRoom(EntityType<?> type, double x, double y, double z, Operation<AABB> original,
            @Local(argsOnly = true) ServerLevel level) {
        BlockPos pos = BlockPos.containing(x, y, z);
        Direction up = PlanetSpawning.upAt(level, pos);
        if (up == Direction.UP) {
            return original.call(type, x, y, z);
        }
        return GravityFrames.orientedBox(up, type.getWidth(), type.getHeight(), PlanetSpawning.feet(level, pos))
                .deflate(1.0E-7);
    }
}
