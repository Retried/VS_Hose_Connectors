package com.mk2525.vsfluidlink.registry;

import com.mk2525.vsfluidlink.VsFluidLinkMod;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

public class ModCreativeModeTabs {
    // Items join the tab through Item.Properties#tab in ModBlocks.
    public static final CreativeModeTab VS_FLUID_LINK_TAB = new CreativeModeTab(VsFluidLinkMod.MOD_ID) {
        @Override
        public ItemStack makeIcon() {
            return new ItemStack(ModBlocks.HOSE_CONNECTOR.get());
        }

        @Override
        public Component getDisplayName() {
            return Component.translatable("creativetab.vsfluidlink_tab");
        }
    };
}
