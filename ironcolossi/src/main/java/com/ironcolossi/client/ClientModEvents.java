package com.ironcolossi.client;

import com.ironcolossi.IronColossi;
import com.ironcolossi.client.renderer.KaijuRenderer;
import com.ironcolossi.client.renderer.MechRenderer;
import com.ironcolossi.registry.ModEntities;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = IronColossi.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientModEvents {
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        ModEntities.MECHS.values().forEach(type -> event.registerEntityRenderer(type.get(), MechRenderer::new));
        event.registerEntityRenderer(ModEntities.CUSTOM_MECH.get(), MechRenderer::new);
        event.registerEntityRenderer(ModEntities.GRAVEMAW.get(), KaijuRenderer::new);
        event.registerEntityRenderer(ModEntities.CRAGBACK.get(), KaijuRenderer::new);
        event.registerEntityRenderer(ModEntities.VOLTSPINE.get(), KaijuRenderer::new);
        event.registerEntityRenderer(ModEntities.SKYREAVER.get(), KaijuRenderer::new);
        event.registerEntityRenderer(ModEntities.TIDEWRATH.get(), KaijuRenderer::new);
        event.registerEntityRenderer(ModEntities.MAGMAROTH.get(), KaijuRenderer::new);
        event.registerEntityRenderer(ModEntities.BROODMOTHER.get(), KaijuRenderer::new);
        event.registerEntityRenderer(ModEntities.PARASITE.get(), com.ironcolossi.client.renderer.ParasiteRenderer::new);
        event.registerEntityRenderer(ModEntities.KAIJU_CARCASS.get(), com.ironcolossi.client.renderer.CarcassRenderer::new);
        event.registerEntityRenderer(ModEntities.AIRLIFT.get(), com.ironcolossi.client.renderer.AirliftRenderer::new);
        event.registerEntityRenderer(ModEntities.TITAN_PROJECTILE.get(), com.ironcolossi.client.renderer.TitanProjectileRenderer::new);
        event.registerEntityRenderer(ModEntities.DEBRIS.get(), com.ironcolossi.client.renderer.DebrisRenderer::new);
    }

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent event) {
        for (KeyMapping k : ModKeys.WEAPONS) event.register(k);
        event.register(ModKeys.BOARD);
        event.register(ModKeys.INTERIOR);
        event.register(ModKeys.DODGE);
        event.register(ModKeys.CAMERA);
        event.register(ModKeys.LOCK);
        event.register(ModKeys.FREE_LOOK);
        event.register(ModKeys.CINEMA);
    }

    @SubscribeEvent
    public static void overlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "pilot_hud", new PilotHud());
    }
}
