/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.integration.jei;

import com.kleinblue.appliede.AppliedE;
import moze_intel.projecte.api.ProjectEAPI;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 * Builds the JEI catalogue from ProjectE's EMC registry: every registered stack that carries a positive sell value.
 */
public final class TransmutationRecipes {

    private TransmutationRecipes() { }

    public static List<TransmutationRecipeWrapper> build() {
        var proxy = ProjectEAPI.getEMCProxy();
        var seen = new HashSet<String>();
        var recipes = new ArrayList<TransmutationRecipeWrapper>();

        for (Item item : Item.REGISTRY) {
            if (item == null || item == AppliedE.dummyEmcItem) {
                continue;
            }

            var subItems = NonNullList.<ItemStack>create();

            try {
                item.getSubItems(CreativeTabs.SEARCH, subItems);
            } catch (RuntimeException e) {
                continue;
            }

            for (ItemStack stack : subItems) {
                if (stack.isEmpty() || !proxy.hasValue(stack)) {
                    continue;
                }

                long value = proxy.getValue(stack);

                if (value <= 0) {
                    continue;
                }

                var id = Item.REGISTRY.getNameForObject(item) + "@" + stack.getMetadata();
                if (!seen.add(id)) {
                    continue;
                }

                recipes.add(new TransmutationRecipeWrapper(stack.copy(), value));
            }
        }

        return recipes;
    }

}
