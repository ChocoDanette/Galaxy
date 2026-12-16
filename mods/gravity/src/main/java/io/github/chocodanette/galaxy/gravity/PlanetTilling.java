package io.github.chocodanette.galaxy.gravity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
//? if >=26.3 {
import net.minecraft.tags.BlockTags;
//?}
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Using a hoe on a planet's side. Vanilla tills a block only when the block above it (world
 * up) is empty, which on a planet's side is usually the planet itself. Here a hoe tills grass
 * and dirt when the side facing away from the planet is open, making vanilla farmland that
 * faces the planet ({@link PlanetBlockUp}). On a planet's top, and away from planets,
 * vanilla tilling runs untouched.
 */
public final class PlanetTilling {
    private PlanetTilling() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(PlanetTilling::onUseBlock);
    }

    private static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        Direction side = event.getFace();
        if (side == null || !stack.is(ItemTags.HOES)) {
            return;
        }
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        //? if >=26.3 {
        boolean farmable = state.is(BlockTags.TURNS_INTO_FARMLAND);
        //?} else {
        /*boolean farmable = state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT_PATH) || state.is(Blocks.DIRT);
        *///?}
        if (!farmable && !state.is(Blocks.COARSE_DIRT)) {
            return;
        }
        Direction down = PlanetBlockUp.downFor(level, pos, Blocks.FARMLAND.defaultBlockState());
        if (down == Direction.DOWN) {
            return;
        }
        event.setCanceled(true);
        Direction up = down.getOpposite();
        if (side == down || !level.getBlockState(pos.relative(up)).isAir()) {
            event.setCancellationResult(InteractionResult.FAIL);
            return;
        }
        BlockState result = farmable ? Blocks.FARMLAND.defaultBlockState() : Blocks.DIRT.defaultBlockState();
        Player player = event.getEntity();
        if (!level.isClientSide()) {
            //? if >=26.3 {
            level.playSound(null, pos, SoundEvents.HOE_TILL.value(), SoundSource.BLOCKS, 1.0F, 1.0F);
            //?} else {
            /*level.playSound(null, pos, SoundEvents.HOE_TILL, SoundSource.BLOCKS, 1.0F, 1.0F);
            *///?}
            level.setBlock(pos, result, Block.UPDATE_ALL_IMMEDIATE);
            level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, result));
            stack.hurtAndBreak(1, player, event.getHand());
        }
        event.setCancellationResult(InteractionResult.SUCCESS);
    }
}
