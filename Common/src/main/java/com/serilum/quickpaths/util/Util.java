package com.serilum.quickpaths.util;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public class Util {
	private static final List<Block> pathBlocks = List.of(Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.PODZOL, Blocks.COARSE_DIRT, Blocks.MYCELIUM, Blocks.ROOTED_DIRT);

	public static boolean turnsIntoPath(BlockState blockState) {
		return pathBlocks.contains(blockState.getBlock());
	}

	public static boolean isPathPlant(BlockState blockState) {
		return blockState.getBlock() instanceof VegetationBlock;
	}
}
