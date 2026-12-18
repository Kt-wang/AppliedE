/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.emc;

import ae2.api.parts.IPartItem;
import ae2.core.definitions.AEBlocks;
import ae2.core.definitions.AEItems;
import ae2.core.definitions.AEParts;
import ae2.parts.p2p.P2PTunnelPart;
import ae2.recipes.AERecipeTypes;
import ae2.recipes.transform.TransformRecipe;
import com.kleinblue.appliede.AppliedE;
import moze_intel.projecte.api.proxy.IEMCProxy;
import moze_intel.projecte.emc.EMCMapper;
import moze_intel.projecte.emc.SimpleStack;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.util.NonNullList;

/**
 * 1.12.2 stand-in for the four 1.20 EMC mappers.
 * <p>
 * ProjectE 1.12.2 computes its EMC graph once, in {@code FMLServerStartingEvent}, and exposes no mapper SPI. So instead
 * of registering mappings beforehand, this class waits for the graph to exist, reads the values it needs from
 * {@link moze_intel.projecte.api.ProjectEAPI} and appends the missing entries to {@link EMCMapper#emc} directly. Entries already present are
 * never overwritten.
 */
public final class AppliedEMCMappings {

    /**
     * Recipes may depend on each other (fluix -> charged certus -> ...), so the catalogue is resolved in several passes.
     */
    private static final int RESOLUTION_PASSES = 4;

    private AppliedEMCMappings() { }

    public static void applyMappings() {
        var proxy = ProjectEAPIProxy.get();

        if (proxy == null) {
            return;
        }

        try {
            for (int pass = 0; pass < RESOLUTION_PASSES; pass++) {
                mapChargerRecipes(proxy);
                mapInscriberRecipes(proxy);
                mapTransformRecipes(proxy);
            }

            mapP2PTunnels(proxy);
            mapFacades(proxy);
        } catch (RuntimeException e) {
            // Never let a bad third-party recipe break world loading.
            AppliedE.LOGGER.error("Failed to apply AE2 EMC mappings", e);
        }
    }

    private static void mapChargerRecipes(IEMCProxy proxy) {
        for (var recipe : AERecipeTypes.CHARGER.getRecipes()) {
            var input = ingredientValue(proxy, recipe.getIngredient());

            if (input > 0) {
                put(recipe.getResultItem(), input);
            }
        }
    }

    private static void mapInscriberRecipes(IEMCProxy proxy) {
        for (var recipe : AERecipeTypes.INSCRIBER.getRecipes()) {
            var output = recipe.getResultItem();

            if (output.isEmpty()) {
                continue;
            }

            // Recipes that consume their own output (the extra presses) would create a cycle.
            if (matches(recipe.getTopOptional(), output) || matches(recipe.getBottomOptional(), output)) {
                continue;
            }

            long value = ingredientValue(proxy, recipe.getMiddleInput());

            if (value <= 0) {
                continue;
            }

            value += optionalValue(proxy, recipe.getTopOptional());
            value += optionalValue(proxy, recipe.getBottomOptional());

            put(output, value);
        }
    }

    private static void mapTransformRecipes(IEMCProxy proxy) {
        for (TransformRecipe recipe : AERecipeTypes.TRANSFORM.getRecipes()) {
            long value = 0;

            for (var ingredient : recipe.getIngredients()) {
                long part = ingredientValue(proxy, ingredient);

                if (part <= 0) {
                    value = 0;
                    break;
                }

                value += part;
            }

            if (recipe.getCircumstance().isExplosion()) {
                value += proxy.getValue(AEBlocks.TINY_TNT.stack());
            }

            if (value > 0) {
                put(recipe.getResultItem(), value);
            }
        }
    }

    /**
     * Every P2P tunnel is crafted from the same base parts, so they share one price: whatever the ME tunnel is worth.
     */
    private static void mapP2PTunnels(IEMCProxy proxy) {
        var tunnels = NonNullList.<ItemStack>create();

        for (Item item : Item.REGISTRY) {
            if (item instanceof IPartItem<?> partItem &&
                P2PTunnelPart.class.isAssignableFrom(partItem.getPartClass())) {
                tunnels.add(new ItemStack(item));
            }
        }

        long reference = 0;

        for (ItemStack tunnel : tunnels) {
            reference = Math.max(reference, proxy.getValue(tunnel));
        }

        if (reference <= 0) {
            reference = proxy.getValue(AEParts.ME_P2P_TUNNEL.stack());
        }

        if (reference > 0) {
            for (ItemStack tunnel : tunnels) {
                put(tunnel, reference);
            }
        }
    }

    /**
     * Upstream {@code FacadeMapper}: 4 cable anchors + 1 block = 4 facades of that block. ProjectE 1.12.2 keys EMC by
     * item and damage only, so every facade shares a single value; as with any other recipe, ProjectE would use the
     * cheapest conversion, hence the minimum over all facade-capable blocks.
     */
    private static void mapFacades(IEMCProxy proxy) {
        var facadeItem = AEItems.FACADE.asItem();
        long anchor = proxy.getValue(AEParts.CABLE_ANCHOR.stack());

        if (anchor <= 0 || proxy.hasValue(AEItems.FACADE.stack())) {
            return;
        }

        long cheapest = 0;

        for (Block block : Block.REGISTRY) {
            var blockStack = new ItemStack(block);

            if (blockStack.isEmpty() || facadeItem.createFacadeForItem(blockStack, false).isEmpty()) {
                continue;
            }

            long value = (4 * anchor + proxy.getValue(blockStack)) / 4;

            if (value > 0 && (cheapest == 0 || value < cheapest)) {
                cheapest = value;
            }
        }

        if (cheapest > 0) {
            put(AEItems.FACADE.stack(), cheapest);
        }
    }

    private static long optionalValue(IEMCProxy proxy, Ingredient ingredient) {
        if (ingredient == Ingredient.EMPTY || ingredient.apply(ItemStack.EMPTY)) {
            return 0;
        }

        return ingredientValue(proxy, ingredient);
    }

    private static boolean matches(Ingredient ingredient, ItemStack stack) {
        return ingredient != Ingredient.EMPTY && ingredient.apply(stack);
    }

    private static long ingredientValue(IEMCProxy proxy, Ingredient ingredient) {
        if (ingredient == Ingredient.EMPTY) {
            return 0;
        }

        long min = Long.MAX_VALUE;

        for (ItemStack candidate : ingredient.getMatchingStacks()) {
            long value = proxy.getValue(candidate);

            if (value > 0 && value < min) {
                min = value;
            }
        }

        return min == Long.MAX_VALUE ? 0 : min;
    }

    private static void put(ItemStack stack, long value) {
        if (stack.isEmpty() || value <= 0) {
            return;
        }

        var key = new SimpleStack(stack);

        if (EMCMapper.emc.containsKey(key)) {
            return;
        }

        EMCMapper.emc.put(key, value);
        AppliedE.LOGGER.debug("EMC mapping: {} -> {}", key, value);
    }

    /**
     * Isolates the ProjectE API lookup so a missing ProjectE only costs the mapping, never a crash.
     */
    private static final class ProjectEAPIProxy {

        private ProjectEAPIProxy() { }

        private static IEMCProxy get() {
            try {
                return moze_intel.projecte.api.ProjectEAPI.getEMCProxy();
            } catch (RuntimeException e) {
                AppliedE.LOGGER.warn("ProjectE EMC proxy unavailable, skipping AE2 EMC mappings", e);
                return null;
            }
        }

    }

}
