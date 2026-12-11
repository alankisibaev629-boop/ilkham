package com.ilkham.headless.client;

import com.ilkham.headless.HeadlessDwellerMod;
import com.ilkham.headless.entity.HeadlessEntity;
import net.minecraft.client.renderer.entity.BipedRenderer;
import net.minecraft.client.renderer.entity.EntityRendererManager;
import net.minecraft.client.renderer.entity.layers.HeldItemLayer;
import net.minecraft.util.ResourceLocation;

public class HeadlessRenderer extends BipedRenderer<HeadlessEntity, HeadlessModel> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(HeadlessDwellerMod.MOD_ID, "textures/entity/headless.png");

    public HeadlessRenderer(EntityRendererManager renderManagerIn) {
        super(renderManagerIn, new HeadlessModel(), 0.45F);
        this.addLayer(new HeldItemLayer<>(this));
    }

    @Override
    public ResourceLocation getTextureLocation(HeadlessEntity entity) {
        return TEXTURE;
    }
}
