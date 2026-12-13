package com.example.adaptivestalker;

import com.example.adaptivestalker.client.RenderAdaptiveStalker;
import com.example.adaptivestalker.entity.EntityAdaptiveStalker;

import cpw.mods.fml.client.registry.RenderingRegistry;

public class ClientProxy extends CommonProxy {
    @Override
    public void registerRenderers() {
        RenderingRegistry.registerEntityRenderingHandler(EntityAdaptiveStalker.class, new RenderAdaptiveStalker());
    }
}
