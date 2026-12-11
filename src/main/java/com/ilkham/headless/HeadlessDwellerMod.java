package com.ilkham.headless;

import com.ilkham.headless.client.HeadlessRenderer;
import com.ilkham.headless.entity.HeadlessEntity;
import com.ilkham.headless.events.HeadlessDirectorEvents;
import com.ilkham.headless.init.ModEntities;
import net.minecraft.entity.ai.attributes.GlobalEntityTypeAttributes;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(HeadlessDwellerMod.MOD_ID)
public class HeadlessDwellerMod {
    public static final String MOD_ID = "headlessdweller";

    public HeadlessDwellerMod() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModEntities.ENTITY_TYPES.register(modEventBus);
        ModEntities.ITEMS.register(modEventBus);

        modEventBus.addListener(this::setup);
        modEventBus.addListener(this::doClientStuff);

        MinecraftForge.EVENT_BUS.register(new HeadlessDirectorEvents());
    }

    private void setup(final FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            GlobalEntityTypeAttributes.put(ModEntities.HEADLESS.get(), HeadlessEntity.createAttributes().build());
        });
    }

    private void doClientStuff(final FMLClientSetupEvent event) {
        RenderingRegistry.registerEntityRenderingHandler(ModEntities.HEADLESS.get(), HeadlessRenderer::new);
    }
}
