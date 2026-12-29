package com.tifus.watererosion;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import org.apache.logging.log4j.Logger;

@Mod(
    modid = WaterErosionMod.MODID,
    name = "Water Erosion TFC",
    version = "1.1",
    acceptedMinecraftVersions = "[1.12.2]",
    dependencies = "required-after:mixinbooter;after:tfc"
)
public class WaterErosionMod {
    public static final String MODID = "watererosion";
    public static Logger logger;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        logger = event.getModLog();
        logger.info("Water Erosion TFC 1.1 initialized");
    }
}
