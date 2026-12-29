package com.tifus.watererosion.erosion;

import com.tifus.watererosion.config.WaterErosionConfig;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fluids.BlockFluidBase;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class ErosionEngine {
    private static final int SOURCE = 0;
    private static final int FLOW7 = 7;
    private static final int FALLING7 = 15;
    private static final int FLAGS = 3;

    private static final Vec3i VECTOR_DOWN = new Vec3i(0, -1, 0);
    private static final Vec3i VECTOR_UP = new Vec3i(0, 1, 0);

    private static final List<Vec3i> POS_EIGHT_AROUND = Arrays.asList(
        new Vec3i(0, 0, -1), new Vec3i(1, 0, -1), new Vec3i(1, 0, 0), new Vec3i(1, 0, 1),
        new Vec3i(0, 0, 1), new Vec3i(-1, 0, 1), new Vec3i(-1, 0, 0), new Vec3i(-1, 0, -1)
    );

    private static int lastTick = -1;
    private static int changesThisTick = 0;

    private static boolean canConsumeBudget(World world) {
        int currentTick = (world.getMinecraftServer() != null)
            ? world.getMinecraftServer().getTickCounter()
            : (int) (world.getTotalWorldTime() & 0x7FFFFFFF);
        if (currentTick != lastTick) {
            lastTick = currentTick;
            changesThisTick = 0;
        }
        return changesThisTick < WaterErosionConfig.maxChangesPerTick;
    }

    private static void consumeBudget() {
        changesThisTick++;
    }

    public static void run(World world, BlockPos pos, IBlockState state, Random rand) {
        if (!canConsumeBudget(world)) {
            return;
        }

        int level = getFluidLevel(state);
        if (level < 0) {
            return;
        }

        if (maybeSourceBreak(world, pos, state, rand, level)) {
            return;
        }

        if (maybeAddMoss(world, pos, rand)) {
            return;
        }

        if (level == SOURCE) {
            return;
        }

        if (WaterErosionConfig.enableSedimentation && maybeDepositSediment(world, pos, rand, level)) {
            return;
        }

        if (maybeFlowingWall(world, pos, state, rand, level)) {
            return;
        }
        maybeErodeEdge(world, pos, state, rand, level);
        maybeDecayUnder(world, pos, state, level);
    }

    private static int getFluidLevel(IBlockState state) {
        Block block = state.getBlock();
        if (block instanceof BlockLiquid) {
            return state.getValue(BlockLiquid.LEVEL);
        }
        if (block instanceof BlockFluidBase) {
            return state.getValue(BlockFluidBase.LEVEL);
        }
        return -1;
    }

    private static boolean isFluidBlock(Block block) {
        return block instanceof BlockLiquid || block instanceof BlockFluidBase;
    }

    private static Vec3d getFlowVelocity(World world, BlockPos pos, IBlockState state) {
        Block block = state.getBlock();
        if (block instanceof BlockFluidBase) {
            return ((BlockFluidBase) block).getFlowVector(world, pos);
        }
        if (block instanceof BlockLiquid) {
            return block.modifyAcceleration(world, pos, null, Vec3d.ZERO);
        }
        return Vec3d.ZERO;
    }

    private static IBlockState createFluidStateWithLevel(IBlockState sourceFluidState, int newLevel) {
        Block block = sourceFluidState.getBlock();
        if (block instanceof BlockFluidBase) {
            int clamped = Math.max(1, Math.min(FLOW7, newLevel));
            return block.getDefaultState().withProperty(BlockFluidBase.LEVEL, clamped);
        }
        return block.getDefaultState().withProperty(BlockLiquid.LEVEL, newLevel);
    }

    private static void playErosionFeedback(World world, BlockPos pos, IBlockState oldState) {
        if (WaterErosionConfig.enableParticles && world instanceof WorldServer) {
            int stateId = Block.getStateId(oldState);
            ((WorldServer) world).spawnParticle(
                EnumParticleTypes.BLOCK_DUST,
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                8, 0.3, 0.3, 0.3, 0.05, stateId
            );
        }
        if (WaterErosionConfig.enableSounds) {
            SoundType soundType = oldState.getBlock().getSoundType(oldState, world, pos, null);
            world.playSound(
                null, pos, soundType.getBreakSound(),
                SoundCategory.BLOCKS, 0.25f, 0.85f + world.rand.nextFloat() * 0.3f
            );
        }
    }

    private static boolean exceedsMaxDepth(World world, BlockPos pos) {
        int maxDepth = WaterErosionConfig.maxErosionDepth;
        if (maxDepth <= 0) {
            return false;
        }
        int waterAbove = 0;
        BlockPos check = pos.up();
        while (isFluidBlock(world.getBlockState(check).getBlock())) {
            waterAbove++;
            if (waterAbove >= maxDepth) {
                return true;
            }
            check = check.up();
        }
        return false;
    }

    private static boolean maybeSourceBreak(World world, BlockPos pos, IBlockState state, Random rand, int level) {
        if (!WaterErosionConfig.allowStandingWaterBreak || level != SOURCE || !canConsumeBudget(world) || !world.isAirBlock(pos.up())) {
            return false;
        }

        Vec3d velocity = getFlowVelocity(world, pos, state);
        if (velocity.x * velocity.x + velocity.z * velocity.z > 0.001) {
            return false;
        }

        List<Vec3i> dirs = Arrays.asList(
            new Vec3i(1, 0, 0), new Vec3i(-1, 0, 0),
            new Vec3i(0, 0, 1), new Vec3i(0, 0, -1)
        );
        Collections.shuffle(dirs, rand);

        for (Vec3i dir : dirs) {
            BlockPos sidePos = pos.add(dir);
            IBlockState sideState = world.getBlockState(sidePos);
            if (world.isAirBlock(sidePos)
                || isFluidBlock(sideState.getBlock())
                || !ErodableBlocks.canSourceBreak(world, sidePos)
                || treeInColumn(world, sidePos)
                || distanceToAirWaterInFlowPath(world, pos, dir, level) == 128) {
                continue;
            }

            int waterFound = 0;
            for (int mult : Arrays.asList(1, 2, 3)) {
                BlockPos backPos = pos.add(-dir.getX() * mult, 0, -dir.getZ() * mult);
                if (!isFluidBlock(world.getBlockState(backPos).getBlock())) {
                    break;
                }
                waterFound++;
            }

            if (waterFound >= 1) {
                if (!ErodableBlocks.maybeErode(rand, world, sidePos)) {
                    return false;
                }
                world.setBlockState(sidePos, Blocks.AIR.getDefaultState(), FLAGS);
                world.notifyNeighborsOfStateChange(sidePos, Blocks.AIR, false);
                playErosionFeedback(world, sidePos, sideState);
                consumeBudget();
                return true;
            }
        }
        return false;
    }

    private static boolean maybeDepositSediment(World world, BlockPos pos, Random rand, int level) {
        if (level < 5 || level > FLOW7 || !canConsumeBudget(world)) {
            return false;
        }

        BlockPos underPos = pos.down();
        IBlockState underState = world.getBlockState(underPos);
        Block underBlock = underState.getBlock();
        ResourceLocation rl = underBlock.getRegistryName();

        if (rand.nextInt(WaterErosionConfig.clayFormationOdds) == 0) {
            if (rl != null && "tfc".equals(rl.getNamespace())) {
                String path = rl.getPath();
                if (path.startsWith("sand/") || path.startsWith("gravel/")) {
                    String rock = path.substring(path.indexOf('/') + 1);
                    Block clayBlock = ErodableBlocks.getTfcBlock("clay", rock);
                    if (clayBlock != Blocks.AIR) {
                        world.setBlockState(underPos, clayBlock.getDefaultState(), FLAGS);
                        consumeBudget();
                        return true;
                    }
                }
            } else if (underBlock == Blocks.SAND || underBlock == Blocks.GRAVEL) {
                world.setBlockState(underPos, Blocks.CLAY.getDefaultState(), FLAGS);
                consumeBudget();
                return true;
            }
        }

        if (world.isAirBlock(pos.up()) && rand.nextInt(WaterErosionConfig.sedimentDepositOdds) == 0) {
            if (rl != null && "tfc".equals(rl.getNamespace())) {
                String path = rl.getPath();
                if (path.startsWith("raw/") || path.startsWith("cobble/") || path.startsWith("mossy_cobble/")) {
                    String rock = path.substring(path.indexOf('/') + 1);
                    Block sandBlock = ErodableBlocks.getTfcBlock("sand", rock);
                    if (sandBlock != Blocks.AIR) {
                        world.setBlockState(pos, sandBlock.getDefaultState(), FLAGS);
                        consumeBudget();
                        return true;
                    }
                }
            } else if (underBlock == Blocks.STONE || underBlock == Blocks.COBBLESTONE) {
                world.setBlockState(pos, Blocks.SAND.getDefaultState(), FLAGS);
                consumeBudget();
                return true;
            }
        }

        return false;
    }

    private static void maybeErodeEdge(World world, BlockPos pos, IBlockState state, Random rand, int level) {
        if (!canConsumeBudget(world) || exceedsMaxDepth(world, pos)) {
            return;
        }
        BlockPos underPos = pos.down();
        if (treeInColumn(world, underPos) || !ErodableBlocks.canErode(world, underPos) || !ErodableBlocks.maybeErode(rand, world, underPos)) {
            return;
        }
        if (!isEdge(world, pos) && level != FLOW7) {
            return;
        }

        IBlockState oldUnderState = world.getBlockState(underPos);
        IBlockState decayState = ErodableBlocks.maybeDecay(rand, world, underPos);
        if (decayState.getBlock() != Blocks.AIR) {
            world.setBlockState(underPos, decayState, FLAGS);
            playErosionFeedback(world, underPos, oldUnderState);
            consumeBudget();
            return;
        }

        int underLevel = (level < FALLING7) ? level + 1 : FALLING7;
        world.setBlockState(underPos, createFluidStateWithLevel(state, underLevel), FLAGS);
        playErosionFeedback(world, underPos, oldUnderState);
        consumeBudget();

        if (getFluidLevel(state) == SOURCE) {
            return;
        }

        world.setBlockState(pos, Blocks.AIR.getDefaultState(), FLAGS);
        int upDeleteCount = 0;
        BlockPos posUp = pos.up();
        while (isFluidBlock(world.getBlockState(posUp).getBlock())) {
            upDeleteCount++;
            if (upDeleteCount > 3 || getFluidLevel(world.getBlockState(posUp)) == SOURCE) {
                break;
            }
            world.setBlockState(posUp, Blocks.AIR.getDefaultState(), FLAGS);
            posUp = posUp.up();
        }
    }

    private static boolean isEdge(World world, BlockPos pos) {
        for (BlockPos sidePos : Arrays.asList(pos.north(), pos.south(), pos.east(), pos.west())) {
            if (isFluidBlock(world.getBlockState(sidePos.down()).getBlock())) {
                return true;
            }
        }
        return false;
    }

    private static boolean treeInColumn(World world, BlockPos pos) {
        if (ErodableBlocks.isTreeOrRoot(world, pos)) {
            return true;
        }
        BlockPos currentPos = pos.up();
        for (int i = 0; i < 6; i++) {
            if (ErodableBlocks.isTreeOrRoot(world, currentPos)) {
                return true;
            }
            if (world.isAirBlock(currentPos)) {
                return false;
            }
            currentPos = currentPos.up();
        }
        return false;
    }

    private static boolean maybeFlowingWall(World world, BlockPos pos, IBlockState state, Random rand, int level) {
        if (level < 1 || level > FLOW7 || !canConsumeBudget(world)) {
            return false;
        }

        Vec3d velocity = getFlowVelocity(world, pos, state);
        if (velocity.x * velocity.x + velocity.z * velocity.z < 0.04) {
            return false;
        }

        int flow7Adjust = (level == FLOW7) ? -1 : 0;
        Vec3i dirForward = new Vec3i(
            Math.round(velocity.x),
            velocity.y + flow7Adjust,
            Math.round(velocity.z)
        );
        BlockPos posForward = pos.add(dirForward);
        Block blockForward = world.getBlockState(posForward).getBlock();

        if (world.isAirBlock(posForward) || isFluidBlock(blockForward) || blockForward == Blocks.LAVA || blockForward == Blocks.FLOWING_LAVA) {
            return false;
        }

        Vec3i dirLeft = dirForward.crossProduct(VECTOR_DOWN);
        Vec3i dirRight = dirForward.crossProduct(VECTOR_UP);
        BlockPos posLeft = pos.add(dirLeft);
        BlockPos posRight = pos.add(dirRight);

        boolean canForward = ErodableBlocks.canErode(world, posForward) && !treeInColumn(world, posForward);
        boolean canLeft = ErodableBlocks.canErode(world, posLeft) && !treeInColumn(world, posLeft);
        boolean canRight = ErodableBlocks.canErode(world, posRight) && !treeInColumn(world, posRight);

        if (!canForward && !canLeft && !canRight) {
            return false;
        }

        int shortestDist = 128;
        Vec3i shortestDir = null;

        if (canForward) {
            int d = distanceToAirWaterInFlowPath(world, pos, dirForward, level);
            if (d < shortestDist) { shortestDist = d; shortestDir = dirForward; }
        }
        if (canLeft) {
            int d = distanceToAirWaterInFlowPath(world, pos, dirLeft, level);
            if (d < shortestDist) { shortestDist = d; shortestDir = dirLeft; }
        }
        if (canRight) {
            int d = distanceToAirWaterInFlowPath(world, pos, dirRight, level);
            if (d < shortestDist) { shortestDist = d; shortestDir = dirRight; }
        }

        if (shortestDir == null) {
            return false;
        }

        BlockPos flowPos = pos.add(shortestDir);
        if (treeInColumn(world, flowPos)) {
            return false;
        }
        if (!ErodableBlocks.canErode(world, flowPos) || !ErodableBlocks.maybeErode(rand, world, flowPos)) {
            return false;
        }

        IBlockState oldWallState = world.getBlockState(flowPos);
        world.setBlockState(flowPos, Blocks.AIR.getDefaultState(), FLAGS);
        world.notifyNeighborsOfStateChange(flowPos, Blocks.AIR, false);
        playErosionFeedback(world, flowPos, oldWallState);
        consumeBudget();
        return true;
    }

    private static int distanceToAirWaterInFlowPath(World world, BlockPos pos, Vec3i dir, int level) {
        if (level > FLOW7) {
            return 128;
        }
        int dist = 0;
        int remaining = 7 - level;
        BlockPos cur = pos;

        while (remaining > 0) {
            remaining--;
            dist++;
            cur = cur.add(dir);
            IBlockState st = world.getBlockState(cur);
            Block b = st.getBlock();
            if (world.isAirBlock(cur) || b.isLeaves(st, world, cur) || isFluidBlock(b)) {
                return dist;
            }
            if (!ErodableBlocks.canErode(world, cur)) {
                return 128;
            }
        }

        cur = cur.down();
        remaining = 7;
        while (remaining > 0) {
            remaining--;
            dist++;
            cur = cur.add(dir);
            IBlockState st = world.getBlockState(cur);
            Block b = st.getBlock();
            if (world.isAirBlock(cur) || b.isLeaves(st, world, cur)) {
                return dist;
            }
        }
        return 128;
    }

    private static void maybeDecayUnder(World world, BlockPos pos, IBlockState state, int level) {
        if (level == SOURCE || level > FLOW7 || !canConsumeBudget(world)) {
            return;
        }
        BlockPos underPos = pos.down();
        if (treeInColumn(world, underPos) || !ErodableBlocks.canErode(world, underPos)) {
            return;
        }
        IBlockState decayTo = ErodableBlocks.decayTo(world, underPos);
        if (decayTo.getBlock() == Blocks.AIR) {
            return;
        }

        Vec3d velocity = getFlowVelocity(world, pos, state);
        if (velocity.x * velocity.x + velocity.z * velocity.z < 0.04) {
            return;
        }

        BlockPos flowPos = underPos.add(new Vec3i(Math.round(velocity.x), 0, Math.round(velocity.z)));
        Block flowBlock = world.getBlockState(flowPos).getBlock();
        if (!ErodableBlocks.getDecayList(world, underPos).contains(flowBlock)) {
            return;
        }

        world.setBlockState(underPos, decayTo, FLAGS);
        consumeBudget();
    }

    private static boolean maybeAddMoss(World world, BlockPos pos, Random rand) {
        if (!canConsumeBudget(world)) {
            return false;
        }
        List<Vec3i> dirs = new ArrayList<>(POS_EIGHT_AROUND);
        Collections.shuffle(dirs, rand);

        for (Vec3i dir : dirs) {
            BlockPos sidePos = pos.add(dir);
            Block sideBlock = world.getBlockState(sidePos).getBlock();
            ResourceLocation rl = sideBlock.getRegistryName();
            boolean isTfcCobble = rl != null && "tfc".equals(rl.getNamespace()) && rl.getPath().startsWith("cobble/");
            boolean isGregTechCobble = rl != null && "gregtech".equals(rl.getNamespace()) && "stone_cobble".equals(rl.getPath());
            boolean isVanillaCobble = sideBlock == Blocks.COBBLESTONE || sideBlock == Blocks.COBBLESTONE_WALL;

            if (!isTfcCobble && !isGregTechCobble && !isVanillaCobble) {
                continue;
            }

            IBlockState mossState = ErodableBlocks.maybeDecay(rand, world, sidePos);
            if (mossState.getBlock() != Blocks.AIR) {
                world.setBlockState(sidePos, mossState, FLAGS);
                consumeBudget();
                return true;
            }
            break;
        }
        return false;
    }
}
