package com.ilkham.headless.client;

import com.google.common.collect.ImmutableList;
import com.ilkham.headless.entity.HeadlessEntity;
import net.minecraft.client.renderer.entity.model.BipedModel;
import net.minecraft.client.renderer.model.ModelRenderer;
import net.minecraft.util.math.MathHelper;

public class HeadlessModel extends BipedModel<HeadlessEntity> {

    public HeadlessModel() {
        super(0.0F);
        // Hide head and hat completely so there is literally no head
        this.head.visible = false;
        this.hat.visible = false;
    }

    @Override
    protected Iterable<ModelRenderer> headParts() {
        return ImmutableList.of();
    }

    @Override
    public void setupAnim(HeadlessEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        this.head.visible = false;
        this.hat.visible = false;

        if (entity.isStalkingState()) {
            // Unnatural eerie stillness when watching the player
            this.rightArm.xRot = -0.15F + MathHelper.sin(ageInTicks * 0.05F) * 0.03F;
            this.leftArm.xRot = 0.05F;
            this.rightArm.zRot = 0.05F;
            this.leftArm.zRot = -0.05F;
        } else if (entity.isAggressive()) {
            // Raised axe swing / relentless chase pose
            this.rightArm.xRot = -1.85F + MathHelper.sin(limbSwing * 0.8F) * 0.35F;
            this.leftArm.xRot = -0.6F + MathHelper.cos(limbSwing * 0.8F) * 0.25F;
        }
    }
}
