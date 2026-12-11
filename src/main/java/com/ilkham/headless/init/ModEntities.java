package com.ilkham.headless.init;

import com.ilkham.headless.HeadlessDwellerMod;
import com.ilkham.headless.entity.HeadlessEntity;
import net.minecraft.entity.EntityClassification;
import net.minecraft.entity.EntityType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITIES, HeadlessDwellerMod.MOD_ID);

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, HeadlessDwellerMod.MOD_ID);

    public static final RegistryObject<EntityType<HeadlessEntity>> HEADLESS = ENTITY_TYPES.register("headless",
            () -> EntityType.Builder.<HeadlessEntity>of(HeadlessEntity::new, EntityClassification.MONSTER)
                    .sized(0.6F, 1.45F) // Steve width, headless height (no 0.5 head)
                    .fireImmune()
                    .clientTrackingRange(64)
                    .build(new ResourceLocation(HeadlessDwellerMod.MOD_ID, "headless").toString()));

    public static final RegistryObject<Item> HEADLESS_SPAWN_EGG = ITEMS.register("headless_spawn_egg",
            () -> new SpawnEggItem(HEADLESS.get(), 0x050505, 0x3A0000,
                    new Item.Properties().tab(ItemGroup.TAB_MISC)));
}
