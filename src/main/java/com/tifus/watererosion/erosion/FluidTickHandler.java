package com.tifus.watererosion.erosion;

import com.tifus.watererosion.WaterErosionMod;
import com.tifus.watererosion.config.WaterErosionConfig;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fluids.BlockFluidBase;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.Random;

@Mod.EventBusSubscriber(modid = WaterErosionMod.MODID)
public class FluidTickHandler {

    @SubscribeEvent
    public static void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.world.isRemote || WaterErosionConfig.erosionSpeedMultiplier <= 0.0) {
            return;
        }
        World world = event.world;
        if (world.playerEntities.isEmpty()) {
            return;
        }
        Random rand = world.rand;

        for (EntityPlayer player : world.playerEntities) {
            int baseX = (int) player.posX;
            int baseY = (int) player.posY;
            int baseZ = (int) player.posZ;

            for (int i = 0; i < 1280; i++) {
                int x, y, z;
                if (i < 1024) {
                    x = baseX + rand.nextInt(97) - 48;
                    z = baseZ + rand.nextInt(97) - 48;
                    y = Math.max(1, Math.min(254, baseY + rand.nextInt(49) - 24));
                } else {
                    x = baseX + rand.nextInt(161) - 80;
                    z = baseZ + rand.nextInt(161) - 80;
                    y = Math.max(1, Math.min(254, baseY + rand.nextInt(97) - 48));
                }

                BlockPos pos = new BlockPos(x, y, z);
                if (!world.isBlockLoaded(pos)) {
                    continue;
                }
                IBlockState state = world.getBlockState(pos);
                if (state.getMaterial() == Material.WATER) {
                    Block block = state.getBlock();
                    if (block instanceof BlockFluidBase || block instanceof BlockLiquid) {
                        ErosionEngine.run(world, pos, state, rand);
                    }
                }
            }
        }
    }
}
