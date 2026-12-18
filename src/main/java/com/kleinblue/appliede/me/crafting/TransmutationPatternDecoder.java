/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.me.crafting;

import ae2.api.crafting.IPatternDetails;
import ae2.api.crafting.IPatternDetailsDecoder;
import ae2.api.stacks.AEItemKey;
import com.kleinblue.appliede.AppliedE;

import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import javax.annotation.Nullable;

/**
 * Lets AE2 rebuild a persisted CPU job that references a {@link TransmutationPattern}. AE2 stores the pattern
 * definition inside the job tag and decodes it again on world load; without this decoder the CPU throws
 * "Unavailable saved crafting pattern".
 */
public final class TransmutationPatternDecoder implements IPatternDetailsDecoder {

    public static final TransmutationPatternDecoder INSTANCE = new TransmutationPatternDecoder();

    private TransmutationPatternDecoder() { }

    @Override
    public boolean isEncodedPattern(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() == AppliedE.dummyEmcItem;
    }

    @Nullable
    @Override
    public IPatternDetails decodePattern(AEItemKey what, World level) {
        return what == null ? null : TransmutationPattern.fromDefinition(what.getReadOnlyStack());
    }

}
