/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.client;

import com.kleinblue.appliede.AppliedE;
import com.kleinblue.appliede.me.key.EMCKey;
import com.kleinblue.appliede.me.key.EMCKeyType;

import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

/**
 * Explicitly binds every item to its {@code models/item/*.json} file so inventory rendering never falls back to the
 * missing model.
 */
@Mod.EventBusSubscriber(modid = AppliedE.MOD_ID, value = Side.CLIENT)
public final class ClientRegistration {

    private ClientRegistration() { }

    @SubscribeEvent
    public static void registerModels(ModelRegistryEvent event) {
        register(AppliedE.emcInterfaceItem, "emc_interface");
        register(AppliedE.cableEmcInterface, "cable_emc_interface");
        register(AppliedE.emcModule, "emc_module");
        register(AppliedE.emcImportBus, "emc_import_bus");
        register(AppliedE.emcExportBus, "emc_export_bus");
        register(AppliedE.learningCard, "learning_card");
        register(AppliedE.dummyEmcItem, "dummy_emc_item");
        register(AppliedE.transmutationTerminal, "transmutation_terminal");
        register(AppliedE.wirelessTerminal, "wireless_transmutation_terminal");

        ae2.api.client.AEKeyRendering.register(EMCKeyType.TYPE, EMCKey.class, new EMCKeyRenderHandler());
    }

    private static void register(Item item, String modelPath) {
        if (item == null) {
            return;
        }

        var location = new ModelResourceLocation(new ResourceLocation(AppliedE.MOD_ID, modelPath), "inventory");
        ModelLoader.setCustomModelResourceLocation(item, 0, location);
    }

}
