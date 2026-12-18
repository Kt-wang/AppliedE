/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.integration.jei;

import com.kleinblue.appliede.AppliedE;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.IModRegistry;
import mezz.jei.api.JEIPlugin;
import mezz.jei.api.ingredients.VanillaTypes;
import mezz.jei.api.recipe.IRecipeCategoryRegistration;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/**
 * JEI/HEI integration: the transmutation catalogue plus a description page for every AppliedE item.
 */
@JEIPlugin
public final class AppliedEJeiPlugin implements IModPlugin {

    private static void addCatalyst(IModRegistry registry, Item item) {
        if (item != null) {
            registry.addRecipeCatalyst(new ItemStack(item), TransmutationRecipeCategory.UID);
        }
    }

    private static void describe(IModRegistry registry, Item item, String key) {
        if (item != null) {
            registry.addIngredientInfo(new ItemStack(item), VanillaTypes.ITEM, key);
        }
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registry) {
        registry.addRecipeCategories(new TransmutationRecipeCategory(registry.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void register(IModRegistry registry) {
        registry.addRecipes(TransmutationRecipes.build(), TransmutationRecipeCategory.UID);

        addCatalyst(registry, AppliedE.transmutationTerminal);
        addCatalyst(registry, AppliedE.wirelessTerminal);

        describe(registry, AppliedE.emcInterfaceItem, "jei.appliede.info.emc_interface");
        describe(registry, AppliedE.cableEmcInterface, "jei.appliede.info.cable_emc_interface");
        describe(registry, AppliedE.emcModule, "jei.appliede.info.emc_module");
        describe(registry, AppliedE.emcImportBus, "jei.appliede.info.emc_import_bus");
        describe(registry, AppliedE.emcExportBus, "jei.appliede.info.emc_export_bus");
        describe(registry, AppliedE.learningCard, "jei.appliede.info.learning_card");
        describe(registry, AppliedE.transmutationTerminal, "jei.appliede.info.transmutation_terminal");
        describe(registry, AppliedE.wirelessTerminal, "jei.appliede.info.wireless_transmutation_terminal");
    }

}
