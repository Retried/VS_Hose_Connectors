package com.mk2525.vsfluidlink;

import com.mk2525.vsfluidlink.registry.ModBlockEntities;
import com.mk2525.vsfluidlink.registry.ModBlocks;
import com.simibubi.create.content.kinetics.BlockStressValues;
import com.simibubi.create.foundation.utility.Couple;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(VsFluidLinkMod.MOD_ID)
public class VsFluidLinkMod {
    public static final String MOD_ID = "vsfluidlink";

    public VsFluidLinkMod() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModBlocks.register(modEventBus);
        ModBlockEntities.register(modEventBus);
        
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, VsFluidLinkConfig.SERVER_SPEC);
        
        modEventBus.addListener(this::commonSetup);

        MinecraftForge.EVENT_BUS.register(this);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            registerStressValues();
        });
    }

    private void registerStressValues() {
        BlockStressValues.registerProvider(MOD_ID, new BlockStressValues.IStressValueProvider() {
            @Override
            public double getImpact(Block block) {
                return block == ModBlocks.ITEM_HOSE_CONNECTOR.get() || block == ModBlocks.ITEM_MAGNET_HOSE_CONNECTOR.get() ? 2.0 : 0.0;
            }

            @Override
            public double getCapacity(Block block) {
                return 0.0;
            }

            @Override
            public boolean hasImpact(Block block) {
                return getImpact(block) > 0.0;
            }

            @Override
            public boolean hasCapacity(Block block) {
                return false;
            }

            @Override
            public Couple<Integer> getGeneratedRPM(Block block) {
                return null;
            }
        });
    }
}
