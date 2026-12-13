package com.ironcolossi.client;

import com.ironcolossi.IronColossi;
import com.ironcolossi.client.renderer.GravemawRenderer;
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
        event.registerEntityRenderer(ModEntities.GRAVEMAW.get(), GravemawRenderer::new);
        event.registerEntityRenderer(ModEntities.TITAN_PROJECTILE.get(), NoopRenderer::new);
    }

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent event) {
        for (KeyMapping k : ModKeys.WEAPONS) event.register(k);
        event.register(ModKeys.BOARD);
        event.register(ModKeys.CAMERA);
    }

    @SubscribeEvent
    public static void overlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "pilot_hud", new PilotHud());
    }
}
