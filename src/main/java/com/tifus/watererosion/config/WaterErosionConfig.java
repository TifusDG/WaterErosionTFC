package com.tifus.watererosion.config;

import com.tifus.watererosion.WaterErosionMod;
import net.minecraftforge.common.config.Config;
import net.minecraftforge.common.config.ConfigManager;
import net.minecraftforge.fml.client.event.ConfigChangedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Config(modid = WaterErosionMod.MODID, name = "watererosion")
@Mod.EventBusSubscriber(modid = WaterErosionMod.MODID)
public class WaterErosionConfig {

    @Config.Comment("Global multiplier for erosion speed. 1.0 = default, 0.5 = twice slower, 0.0 = disable erosion.")
    @Config.RangeDouble(min = 0.0, max = 10.0)
    public static double erosionSpeedMultiplier = 1.0;

    @Config.Comment("If true, stationary water source blocks (lakes and ponds) can erode and break through soft shorelines. Disabled by default so high sea-level worlds like TFC do not flood.")
    public static boolean allowStandingWaterBreak = false;

    @Config.Comment("Maximum water column depth (blocks of water above) where riverbed erosion can dig deeper. 0 = unlimited (stops at raw stone).")
    @Config.RangeInt(min = 0, max = 64)
    public static int maxErosionDepth = 3;

    @Config.Comment("Maximum number of erosion/sedimentation block updates per server tick to prevent TPS spikes during large TFC collapses.")
    @Config.RangeInt(min = 1, max = 256)
    public static int maxChangesPerTick = 12;

    @Config.Comment("If true, tilled farmland blocks will be immune to water erosion.")
    public static boolean protectFarmland = false;

    @Config.Comment("Allow slow-moving shallow water edges to deposit sandbars and turn underwater gravel/sand into clay.")
    public static boolean enableSedimentation = true;

    @Config.Comment("1-in-X chance per random tick for slow water edges to turn underwater sand/gravel into clay.")
    @Config.RangeInt(min = 1, max = 1000)
    public static int clayFormationOdds = 45;

    @Config.Comment("1-in-X chance per random tick for slow water edges over rock/cobble to deposit a sandbar.")
    @Config.RangeInt(min = 1, max = 1000)
    public static int sedimentDepositOdds = 60;

    @Config.Comment("Spawn block dust particles when water erodes a block.")
    public static boolean enableParticles = true;

    @Config.Comment("Play subtle block break sounds when water erodes or collapses a block.")
    public static boolean enableSounds = true;

    @SubscribeEvent
    public static void onConfigChanged(ConfigChangedEvent.OnConfigChangedEvent event) {
        if (WaterErosionMod.MODID.equals(event.getModID())) {
            ConfigManager.sync(WaterErosionMod.MODID, Config.Type.INSTANCE);
        }
    }
}
