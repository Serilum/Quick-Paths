package com.serilum.quickpaths.events;
import com.serilum.quickpaths.util.Reference;

import com.mojang.datafixers.util.Pair;
import com.natamus.collective.functions.BlockFunctions;
import com.natamus.collective.functions.MessageFunctions;
import com.natamus.collective.functions.NumberFunctions;
import com.natamus.collective.services.Services;
import com.serilum.quickpaths.util.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.*;

public class PathEvent {
	private static final HashMap<String, BlockPos> playerNameStartPos = new HashMap<>();
	private static final HashMap<String, BlockState> playerNameStartState = new HashMap<>();
	private static final HashMap<BlockPos, Pair<Date, HashMap<BlockPos, BlockState>>> lastPaths = new HashMap<>();

	private static int currentTick = 6000;
	
	public static void onServerTick(MinecraftServer minecraftServer) {
		if (currentTick != 0) {
			currentTick -= 1;
			return;
		}
		currentTick = 6000;
		
		Date now = new Date();

		List<BlockPos> toRemove = new ArrayList<>();
		HashMap<BlockPos, Pair<Date, HashMap<BlockPos, BlockState>>> loop = new HashMap<>(lastPaths);
		for (BlockPos key : loop.keySet()) {

			Date pathDate = loop.get(key).getFirst();
			long ms = (now.getTime()-pathDate.getTime());
			if (ms > 300000) {
				toRemove.add(key);
			}
		}

		for (BlockPos tr : toRemove) {
			lastPaths.remove(tr);
		}
	}

	public static boolean onRightClickGrass(Level level, Player player, InteractionHand hand, BlockPos targetPos, BlockHitResult hitVec) {
		if (level.isClientSide()) {
			return true;
		}

		ItemStack handStack = player.getItemInHand(hand);
		if (!Services.TOOLFUNCTIONS.isShovel(handStack)) {
			return true;
		}

		Date now = new Date();
		BlockState targetState = level.getBlockState(targetPos);
		if (targetState.isAir() || Util.isPathPlant(targetState)) {
			targetPos = targetPos.below().immutable();
			targetState = level.getBlockState(targetPos);
		}

		if (targetState.is(Blocks.DIRT_PATH)) {
			if (lastPaths.containsKey(targetPos)) {
				int count = 0;
				Pair<Date, HashMap<BlockPos, BlockState>> pair = lastPaths.get(targetPos);

				long ms = (now.getTime()-pair.getFirst().getTime());
				if (ms < 300000) {
					for (Map.Entry<BlockPos, BlockState> pathEntry : pair.getSecond().entrySet()) {
						BlockPos pathPos = pathEntry.getKey();
						if (level.getBlockState(pathPos).is(Blocks.DIRT_PATH) && level.getBlockState(pathPos.above()).isAir()) {
							level.setBlockAndUpdate(pathPos, pathEntry.getValue());
							count+=1;
						}
					}
				}

				lastPaths.remove(targetPos);
				MessageFunctions.sendTranslatableMessage(player, "[" + Reference.NAME + "] ", "collective.quickpaths.message.blocksrestored", ChatFormatting.DARK_GREEN, count);
				return false;
			}
		}
		else if (!Util.turnsIntoPath(targetState)) {
			return true;
		}

		if (handStack.getDamageValue() >= handStack.getMaxDamage()-1 && player.isCrouching()) {
			MessageFunctions.sendTranslatableMessage(player, "[" + Reference.NAME + "] ", "collective.quickpaths.message.shoveltoodamaged", ChatFormatting.RED);
			return false;
		}

		String playerName = player.getName().getString();
		if (playerNameStartPos.containsKey(playerName) && !player.isCrouching()) {
			BlockPos startPos = playerNameStartPos.get(playerName);

			boolean moveX = true;
			int difX = startPos.getX()-targetPos.getX();
			int difZ = startPos.getZ()-targetPos.getZ();
			int beginDifX = difX;
			int beginDifZ = difZ;

			List<Pair<Integer, Integer>> xzSet = new ArrayList<>();
			HashMap<BlockPos, BlockState> pathStates = new HashMap<>();
			pathStates.put(startPos, playerNameStartState.get(playerName));

			for (int lyd = startPos.getY()+9; lyd >= startPos.getY()-10; lyd -= 1) {
				difX = beginDifX;
				difZ = beginDifZ;
				moveX = true;

				while (difX != 0 || difZ != 0) {
					if (moveX) {
						difX += NumberFunctions.moveToZero(difX);
						moveX = difZ == 0;
					}
					else {
						difZ += NumberFunctions.moveToZero(difZ);
						moveX = difX != 0;
					}

					Pair<Integer, Integer> xz = new Pair<>(targetPos.getX()+difX, targetPos.getZ()+difZ);
					if (xzSet.contains(xz)) {
						continue;
					}

					BlockPos betweenPos = new BlockPos(targetPos.getX() + difX, lyd, targetPos.getZ() + difZ);
					BlockState betweenState = level.getBlockState(betweenPos);
					if (!Util.turnsIntoPath(betweenState)) {
						continue;
					}

					BlockPos abovePos = betweenPos.above();
					BlockState aboveState = level.getBlockState(abovePos);
					if (!aboveState.isAir()) {
						if (!Util.isPathPlant(aboveState)) {
							xzSet.add(xz);
							continue;
						}

						BlockFunctions.dropBlock(level, abovePos);
					}

					level.setBlockAndUpdate(betweenPos, Blocks.DIRT_PATH.defaultBlockState());

					pathStates.put(betweenPos, betweenState);
					xzSet.add(xz);

					if (!player.isCreative()) {
						handStack.hurtAndBreak(1, (ServerLevel)level, null, (item) -> {});
					}
				}
			}

			if (handStack.getDamageValue() > handStack.getMaxDamage()) {
				handStack.setDamageValue(handStack.getMaxDamage()-1);
			}

			lastPaths.put(targetPos, new Pair<>(now, pathStates));
			playerNameStartPos.remove(playerName);
			playerNameStartState.remove(playerName);
			MessageFunctions.sendTranslatableMessage(player, "[" + Reference.NAME + "] ", "collective.quickpaths.message.pathblockscreated", ChatFormatting.DARK_GREEN, pathStates.size());
		}
		else {
			if (!player.isCrouching()) {
				return true;
			}

			BlockState startState = targetState;
			if (playerNameStartPos.containsKey(playerName)) {
				BlockPos lastStartPos = playerNameStartPos.get(playerName);
				BlockState lastStartState = playerNameStartState.get(playerName);

				if (lastStartPos.equals(targetPos)) {
					startState = lastStartState;
				}
				else if (level.getBlockState(lastStartPos).is(Blocks.DIRT_PATH)) {
					level.setBlockAndUpdate(lastStartPos, lastStartState);
				}
			}

			level.setBlockAndUpdate(targetPos, Blocks.DIRT_PATH.defaultBlockState());

			playerNameStartPos.put(playerName, targetPos);
			playerNameStartState.put(playerName, startState);
			MessageFunctions.sendTranslatableMessage(player, "[" + Reference.NAME + "] ", "collective.quickpaths.message.startingpointset", ChatFormatting.DARK_GREEN, targetPos.getX(), targetPos.getY(), targetPos.getZ());
			return false;
		}

		return true;
	}
}
