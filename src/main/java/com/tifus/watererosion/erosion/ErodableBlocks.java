package com.tifus.watererosion.erosion;

import com.tifus.watererosion.config.WaterErosionConfig;
import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class ErodableBlocks {
    private static final int SOURCE_BREAK_RESIST = 8;
    private static final int WOOL_RESIST = 1;
    private static final int SAND_RESIST = 1;
    private static final int GRAVEL_RESIST = 2;
    private static final int DIRT_RESIST = 4;
    private static final int CLAY_RESIST = 5;
    private static final int GRASS_RESIST = 6;
    private static final int COBBLE_RESIST = 20;

    private static final Map<Block, Integer> DECAY_ODDS = new HashMap<>();
    private static final Map<Block, Erodable> VANILLA_ERODABLES = new HashMap<>();

    static {
        DECAY_ODDS.put(Blocks.AIR, 0);
        DECAY_ODDS.put(Blocks.CLAY, 20);
        DECAY_ODDS.put(Blocks.SAND, 1);
        DECAY_ODDS.put(Blocks.GRAVEL, 0);
        DECAY_ODDS.put(Blocks.DIRT, 1);
        DECAY_ODDS.put(Blocks.MOSSY_COBBLESTONE, 0);

        VANILLA_ERODABLES.put(Blocks.WOOL, new Erodable(WOOL_RESIST, Blocks.AIR.getDefaultState()));
        VANILLA_ERODABLES.put(Blocks.CLAY, new Erodable(CLAY_RESIST, Blocks.AIR.getDefaultState()));
        VANILLA_ERODABLES.put(Blocks.SAND, new Erodable(SAND_RESIST, Blocks.CLAY.getDefaultState()));
        VANILLA_ERODABLES.put(Blocks.GRAVEL, new Erodable(GRAVEL_RESIST, Blocks.SAND.getDefaultState()));
        VANILLA_ERODABLES.put(Blocks.FARMLAND, new Erodable(DIRT_RESIST, Blocks.DIRT.getDefaultState()));
        VANILLA_ERODABLES.put(Blocks.DIRT, new Erodable(DIRT_RESIST, Blocks.GRAVEL.getDefaultState()));
        VANILLA_ERODABLES.put(Blocks.GRASS, new Erodable(GRASS_RESIST, Blocks.DIRT.getDefaultState()));
        VANILLA_ERODABLES.put(Blocks.GRASS_PATH, new Erodable(GRASS_RESIST, Blocks.GRASS.getDefaultState()));
        VANILLA_ERODABLES.put(Blocks.MOSSY_COBBLESTONE, new Erodable(COBBLE_RESIST, Blocks.GRAVEL.getDefaultState()));
        VANILLA_ERODABLES.put(Blocks.COBBLESTONE, new Erodable(COBBLE_RESIST, Blocks.MOSSY_COBBLESTONE.getDefaultState()));

        for (Erodable e : VANILLA_ERODABLES.values()) {
            Block cur = e.decayState.getBlock();
            while (cur != null && cur != Blocks.AIR) {
                e.decayList.add(cur);
                Erodable next = VANILLA_ERODABLES.get(cur);
                cur = (next != null) ? next.decayState.getBlock() : Blocks.AIR;
            }
        }
    }

    public static boolean isTreeOrRoot(World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        if (block.isWood(world, pos)) {
            return true;
        }
        ResourceLocation rl = block.getRegistryName();
        if (rl != null) {
            String ns = rl.getNamespace();
            String path = rl.getPath();
            if ("dynamictrees".equals(ns) || "dynamictreestfc".equals(ns)) {
                return true;
            }
            if (path.contains("rooty") || path.contains("surface_root") || path.endsWith("branch") || path.endsWith("branchx")) {
                return true;
            }
        }
        Class<?> cls = block.getClass();
        while (cls != null && cls != Block.class && cls != Object.class) {
            String name = cls.getName();
            if (name.contains("BlockBranch") || name.contains("BlockRooty") || name.contains("BlockSurfaceRoot") || name.contains("BlockLog")) {
                return true;
            }
            cls = cls.getSuperclass();
        }
        return false;
    }

    private static Erodable resolve(World world, BlockPos pos, IBlockState state) {
        if (isTreeOrRoot(world, pos)) {
            return null;
        }
        Block block = state.getBlock();
        if (block == Blocks.FARMLAND && WaterErosionConfig.protectFarmland) {
            return null;
        }
        if (VANILLA_ERODABLES.containsKey(block)) {
            return VANILLA_ERODABLES.get(block);
        }

        ResourceLocation rl = block.getRegistryName();
        if (rl != null) {
            String ns = rl.getNamespace();
            String path = rl.getPath();

            if ("tfc".equals(ns)) {
                int slash = path.indexOf('/');
                if (slash > 0) {
                    String type = path.substring(0, slash);
                    String rock = path.substring(slash + 1);
                    if ("farmland".equals(type) && WaterErosionConfig.protectFarmland) {
                        return null;
                    }
                    switch (type) {
                        case "dry_grass":
                            return buildTfcChain(GRASS_RESIST, "grass", rock);
                        case "grass":
                            return buildTfcChain(GRASS_RESIST, "dirt", rock);
                        case "clay_grass":
                            return buildTfcChain(GRASS_RESIST, "clay", rock);
                        case "farmland":
                            return buildTfcChain(DIRT_RESIST, "dirt", rock);
                        case "dirt":
                            return buildTfcChain(DIRT_RESIST, "gravel", rock);
                        case "gravel":
                            return buildTfcChain(GRAVEL_RESIST, "sand", rock);
                        case "sand":
                            return new Erodable(SAND_RESIST, Blocks.AIR.getDefaultState());
                        case "clay":
                            return new Erodable(CLAY_RESIST, Blocks.AIR.getDefaultState());
                        case "cobble":
                            return buildTfcChain(COBBLE_RESIST, "mossy_cobble", rock);
                        case "mossy_cobble":
                            return buildTfcChain(COBBLE_RESIST, "gravel", rock);
                    }
                }
            } else if ("gregtech".equals(ns)) {
                if ("stone_cobble".equals(path)) {
                    Block mossy = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("gregtech", "stone_cobble_mossy"));
                    if (mossy != null && mossy != Blocks.AIR) {
                        IBlockState mossyState = copyMatchingProperties(state, mossy.getDefaultState());
                        Erodable e = new Erodable(COBBLE_RESIST, mossyState);
                        e.decayList.add(mossy);
                        e.decayList.add(Blocks.GRAVEL);
                        e.decayList.add(Blocks.SAND);
                        return e;
                    }
                } else if ("stone_cobble_mossy".equals(path)) {
                    Erodable e = new Erodable(COBBLE_RESIST, Blocks.GRAVEL.getDefaultState());
                    e.decayList.add(Blocks.GRAVEL);
                    e.decayList.add(Blocks.SAND);
                    return e;
                }
            }
        }

        if (block.isLeaves(state, world, pos)) {
            return new Erodable(1, Blocks.AIR.getDefaultState());
        }
        return null;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static IBlockState copyMatchingProperties(IBlockState source, IBlockState target) {
        IBlockState result = target;
        for (IProperty prop : source.getPropertyKeys()) {
            if (result.getPropertyKeys().contains(prop)) {
                Comparable val = source.getValue(prop);
                result = result.withProperty(prop, val);
            }
        }
        return result;
    }

    public static Block getTfcBlock(String type, String rock) {
        Block b = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("tfc", type + "/" + rock));
        return (b != null) ? b : Blocks.AIR;
    }

    private static Erodable buildTfcChain(int resist, String nextType, String rock) {
        Block nextBlock = getTfcBlock(nextType, rock);
        Erodable e = new Erodable(resist, nextBlock.getDefaultState());
        String cur = nextType;
        while (cur != null) {
            Block b = getTfcBlock(cur, rock);
            if (b != Blocks.AIR) {
                e.decayList.add(b);
            }
            switch (cur) {
                case "grass": cur = "dirt"; break;
                case "dirt": cur = "gravel"; break;
                case "gravel": cur = "sand"; break;
                case "mossy_cobble": cur = "gravel"; break;
                default: cur = null; break;
            }
        }
        return e;
    }

    public static boolean canErode(World world, BlockPos pos) {
        return resolve(world, pos, world.getBlockState(pos)) != null;
    }

    public static boolean canSourceBreak(World world, BlockPos pos) {
        Erodable e = resolve(world, pos, world.getBlockState(pos));
        return e != null && e.resistanceOdds > 0 && e.resistanceOdds < SOURCE_BREAK_RESIST;
    }

    public static boolean maybeErode(Random rand, World world, BlockPos pos) {
        if (WaterErosionConfig.erosionSpeedMultiplier <= 0.0) {
            return false;
        }
        Erodable e = resolve(world, pos, world.getBlockState(pos));
        if (e == null || e.resistanceOdds <= 0) {
            return false;
        }
        int effectiveOdds = Math.max(1, (int) Math.round(e.resistanceOdds / WaterErosionConfig.erosionSpeedMultiplier));
        return rand.nextInt(effectiveOdds) == 0;
    }

    public static IBlockState maybeDecay(Random rand, World world, BlockPos pos) {
        Erodable e = resolve(world, pos, world.getBlockState(pos));
        if (e == null || e.decayState.getBlock() == Blocks.AIR) {
            return Blocks.AIR.getDefaultState();
        }
        Block decayBlock = e.decayState.getBlock();
        ResourceLocation rl = decayBlock.getRegistryName();
        if (rl != null && "tfc".equals(rl.getNamespace())) {
            int odds = rl.getPath().startsWith("clay/") ? 20 : 1;
            return (rand.nextInt(odds) == 0) ? e.decayState : Blocks.AIR.getDefaultState();
        }
        if (rl != null && "gregtech".equals(rl.getNamespace()) && "stone_cobble_mossy".equals(rl.getPath())) {
            return e.decayState;
        }
        Integer odds = DECAY_ODDS.get(decayBlock);
        if (odds == null || odds >= 100) {
            return Blocks.AIR.getDefaultState();
        }
        if (odds == 0 || rand.nextInt(odds) == 0) {
            return e.decayState;
        }
        return Blocks.AIR.getDefaultState();
    }

    public static IBlockState decayTo(World world, BlockPos pos) {
        Erodable e = resolve(world, pos, world.getBlockState(pos));
        return (e != null) ? e.decayState : Blocks.AIR.getDefaultState();
    }

    public static List<Block> getDecayList(World world, BlockPos pos) {
        Erodable e = resolve(world, pos, world.getBlockState(pos));
        return (e != null) ? e.decayList : new ArrayList<>();
    }

    private static class Erodable {
        final int resistanceOdds;
        final IBlockState decayState;
        final List<Block> decayList = new ArrayList<>();

        Erodable(int resistanceOdds, IBlockState decayState) {
            this.resistanceOdds = resistanceOdds;
            this.decayState = decayState;
        }
    }
}
