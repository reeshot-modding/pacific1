package com.ironcolossi.registry;

import com.ironcolossi.IronColossi;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public class ModTabs {
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, IronColossi.MODID);

    public static final RegistryObject<CreativeModeTab> MAIN = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.ironcolossi"))
            .icon(() -> new ItemStack(ModItems.BASTION_WARDEN_CORE.get()))
            .displayItems((params, out) -> {
                out.accept(ModItems.BASTION_WARDEN_CORE.get());
                out.accept(ModItems.ABYSSAL_LURE.get());
                out.accept(ModItems.GRAVEMAW_SPAWN_EGG.get());
            }).build());
}
