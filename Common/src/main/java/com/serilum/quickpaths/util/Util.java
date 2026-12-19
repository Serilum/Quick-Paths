package com.serilum.quickpaths.util;

import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;

public class Util {
	public static boolean turnsIntoPath(BlockState blockState) {
		return blockState.is(BlockTags.TURNS_INTO_DIRT_PATH);
	}

	public static boolean isPathPlant(BlockState blockState) {
		return blockState.getBlock() instanceof VegetationBlock;
	}
}
