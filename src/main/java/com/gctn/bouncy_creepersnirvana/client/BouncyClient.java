package com.gctn.bouncy_creepersnirvana.client;

import com.gctn.bouncy_creepersnirvana.BouncyCreeper;
import com.gctn.bouncy_creepersnirvana.BouncyCreepersNirvana;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.CreeperRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.monster.Creeper;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

@Mod(value = BouncyCreepersNirvana.MODID, dist = Dist.CLIENT)
public final class BouncyClient {
    public BouncyClient(IEventBus bus, ModContainer container) {
        bus.addListener(this::renderers);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    private void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(BouncyCreepersNirvana.BOUNCY_CREEPER.get(), Renderer::new);
    }

    private static final class Renderer extends CreeperRenderer {
        Renderer(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        protected void scale(Creeper entity, PoseStack pose, float partialTick) {
            super.scale(entity, pose, partialTick);
            // 叠加在原版引信膨胀之上，横向补偿保持弹跳时体积稳定，电弧层随模型一起变形。
            float height = 1.0F + ((BouncyCreeper) entity).stretch(partialTick);
            float width = 1.0F / Mth.sqrt(height);
            pose.scale(width, height, width);
        }
    }
}
