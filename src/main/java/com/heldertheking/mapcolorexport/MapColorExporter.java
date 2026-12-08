package com.heldertheking.mapcolorexport;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;

@Mod(MapColorExporter.MODID)
public class MapColorExporter {
    public static final String MODID = "mapcolorexporter";
    public static final Logger LOGGER = LogUtils.getLogger();

    public MapColorExporter(IEventBus modEventBus, ModContainer modContainer) {
    }
}
