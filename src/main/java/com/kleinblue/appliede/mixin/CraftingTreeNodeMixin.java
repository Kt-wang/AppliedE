/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.mixin;

import ae2.api.crafting.IPatternDetails;
import ae2.api.networking.IGridNode;
import ae2.api.networking.crafting.ICraftingService;
import ae2.api.stacks.KeyCounter;
import ae2.crafting.CraftingCalculation;
import ae2.crafting.CraftingTreeNode;
import ae2.crafting.CraftingTreeProcess;
import ae2.crafting.inv.CraftingSimulationState;
import com.kleinblue.appliede.me.crafting.TransmutationPattern;
import com.kleinblue.appliede.me.service.KnowledgeService;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Port of the upstream crafting tree mixin. A transmutation pattern is offered once per known item with amount one, so
 * the crafting calculation has no idea how many items the parent process actually asked for. Capturing the request
 * amount and rebuilding the pattern with that amount is what makes EMC substitution charge the right price, and the
 * rebuilt pattern is registered as a temporary one so the CPU can actually push it later.
 */
@Mixin(CraftingTreeNode.class)
public abstract class CraftingTreeNodeMixin {

    @Unique private long appliede$requestedAmount;

    @Inject(method = "request", at = @At("HEAD"), require = 0)
    private void appliede$captureRequestedAmount(CraftingSimulationState inv, long requestedAmount,
        KeyCounter containerItems, CallbackInfo ci
    ) {
        this.appliede$requestedAmount = requestedAmount;
    }

    @WrapOperation(method = "buildChildPatterns",
        at = @At(value = "NEW",
            target = "(Lae2/api/networking/crafting/ICraftingService;Lae2/crafting/CraftingCalculation;Lae2/api/crafting/IPatternDetails;Lae2/crafting/CraftingTreeNode;)Lae2/crafting/CraftingTreeProcess;"
        ),
        require = 0
    )
    private CraftingTreeProcess appliede$rebuildWithRequestedAmount(ICraftingService craftingService,
        CraftingCalculation job, IPatternDetails details, CraftingTreeNode node,
        Operation<CraftingTreeProcess> original, @Local IGridNode gridNode
    ) {
        var pattern = details;

        if (details instanceof TransmutationPattern transmutation && transmutation.getOutput() != null) {
            pattern = new TransmutationPattern(transmutation.getOutput(), this.appliede$requestedAmount,
                System.identityHashCode(job)
            );
            gridNode.grid().getService(KnowledgeService.class).addTemporaryPattern(pattern);
        }

        return original.call(craftingService, job, pattern, node);
    }

}
