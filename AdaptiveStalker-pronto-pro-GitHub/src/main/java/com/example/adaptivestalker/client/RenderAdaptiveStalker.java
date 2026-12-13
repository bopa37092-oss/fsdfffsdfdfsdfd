package com.example.adaptivestalker.client;

import org.lwjgl.opengl.GL11;

import com.example.adaptivestalker.AdaptiveStalkerMod;
import com.example.adaptivestalker.StalkerConfig;
import com.example.adaptivestalker.entity.EntityAdaptiveStalker;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.gui.BossStatus;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.entity.RenderBiped;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.IBossDisplayData;
import net.minecraft.util.ResourceLocation;

@SideOnly(Side.CLIENT)
public class RenderAdaptiveStalker extends RenderBiped {

    private static final ResourceLocation TEXTURE = new ResourceLocation(AdaptiveStalkerMod.MODID,
            "textures/entity/stalker.png");

    public RenderAdaptiveStalker() {
        super(new ModelBiped(), 0.6F);
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return TEXTURE;
    }

    /** Ele cresce visualmente a cada nivel de evolucao. */
    @Override
    protected void preRenderCallback(EntityLivingBase entity, float partialTicks) {
        float s = 1.05F + ((EntityAdaptiveStalker) entity).getStage() * 0.03F;
        GL11.glScalef(s, s, s);
    }

    @Override
    public void doRender(EntityLiving entity, double x, double y, double z, float yaw, float partialTicks) {
        if (StalkerConfig.bossBar) {
            BossStatus.setBossStatus((IBossDisplayData) entity, true);
        }
        super.doRender(entity, x, y, z, yaw, partialTicks);
    }
}
