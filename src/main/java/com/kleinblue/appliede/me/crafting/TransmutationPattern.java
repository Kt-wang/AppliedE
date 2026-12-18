/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.me.crafting;

import ae2.api.crafting.IPatternDetails;
import ae2.api.stacks.AEItemKey;
import ae2.api.stacks.AEKey;
import ae2.api.stacks.GenericStack;
import com.kleinblue.appliede.AppliedE;
import com.kleinblue.appliede.me.key.EMCKey;
import moze_intel.projecte.api.ProjectEAPI;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import javax.annotation.Nullable;

/**
 * Port of the upstream {@code TransmutationPattern}: a synthetic pattern that turns network EMC into an item, or into
 * a lower EMC tier. {@code job} keeps patterns built for different crafting jobs apart, mirroring upstream.
 */
public final class TransmutationPattern implements IPatternDetails {

    public static final String OUTPUT_TAG = "output";
    public static final String OUTPUT_KEY_TAG = "outputKey";
    public static final String AMOUNT_TAG = "amount";
    public static final String TIER_TAG = "tier";
    public static final String JOB_TAG = "job";

    @Nullable private final AEItemKey output;

    private final long amount;
    private final int tier;
    private final int job;

    private final AEItemKey definition;

    public TransmutationPattern(@Nullable AEItemKey output, long amount, int job) {
        this.output = output;
        this.amount = amount;
        this.tier = 1;
        this.job = job;
        this.definition = AEItemKey.of(createDefinition(output, amount, tier, job));
    }

    public TransmutationPattern(int tier) {
        this.output = null;
        this.amount = 1;
        this.tier = tier;
        this.job = 0;
        this.definition = AEItemKey.of(createDefinition(null, amount, tier, job));
    }

    private static ItemStack createDefinition(@Nullable AEItemKey output, long amount, int tier, int job) {
        var stack = new ItemStack(AppliedE.dummyEmcItem);
        var tag = new NBTTagCompound();

        if (output != null) {
            tag.setString(OUTPUT_TAG, output.getId().toString());
            tag.setTag(OUTPUT_KEY_TAG, output.toTag());
        }

        tag.setLong(AMOUNT_TAG, amount);
        tag.setInteger(TIER_TAG, tier);
        tag.setInteger(JOB_TAG, job);
        stack.setTagCompound(tag);
        return stack;
    }

    /**
     * Rebuilds a pattern from its definition stack, which is what AE2 persists inside a CPU job. Returns null when the
     * stack is not one of our definitions.
     */
    @Nullable
    public static TransmutationPattern fromDefinition(ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() != AppliedE.dummyEmcItem || stack.getTagCompound() == null) {
            return null;
        }

        var tag = stack.getTagCompound();
        var amount = tag.hasKey(AMOUNT_TAG) ? tag.getLong(AMOUNT_TAG) : 0L;
        var tier = tag.hasKey(TIER_TAG) ? tag.getInteger(TIER_TAG) : 1;
        var job = tag.getInteger(JOB_TAG);

        if (tag.hasKey(OUTPUT_KEY_TAG, 10)) {
            var key = AEItemKey.fromTag(tag.getCompoundTag(OUTPUT_KEY_TAG));
            return key != null ? new TransmutationPattern(key, amount, job) : new TransmutationPattern(tier);
        }

        if (tag.hasKey(OUTPUT_TAG)) {
            var item = net.minecraft.item.Item.REGISTRY.getObject(new net.minecraft.util.ResourceLocation(
                tag.getString(OUTPUT_TAG)));
            if (item != null) {
                return new TransmutationPattern(AEItemKey.of(item), amount, job);
            }
        }

        return new TransmutationPattern(tier);
    }

    @Override
    public AEItemKey getDefinition() {
        return definition;
    }

    @Override
    public IInput[] getInputs() {
        if (output == null) {
            return new IInput[] { new Input(1, tier) };
        }

        var value = ProjectEAPI.getEMCProxy().getValue(output.getReadOnlyStack());
        var remaining = BigInteger.valueOf(value).multiply(BigInteger.valueOf(amount));
        var inputs = new ArrayList<IInput>();
        var currentTier = 1;

        while (remaining.divide(AppliedE.TIER_LIMIT).signum() > 0) {
            inputs.add(new Input(remaining.remainder(AppliedE.TIER_LIMIT).longValue(), currentTier));
            remaining = remaining.divide(AppliedE.TIER_LIMIT);
            currentTier++;
        }

        inputs.add(new Input(remaining.longValue(), currentTier));
        return inputs.toArray(new IInput[0]);
    }

    @Override
    public List<GenericStack> getOutputs() {
        return List.of(output != null
                ? new GenericStack(output, amount)
                : new GenericStack(EMCKey.of(tier - 1), AppliedE.TIER_LIMIT.longValue())
        );
    }

    @Nullable
    public AEItemKey getOutput() {
        return output;
    }

    public long getAmount() {
        return amount;
    }

    public int getJob() {
        return job;
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof TransmutationPattern pattern &&
            Objects.equals(pattern.output, output) &&
            pattern.amount == amount &&
            pattern.tier == tier &&
            pattern.job == job;
    }

    @Override
    public int hashCode() {
        return Objects.hash(output, amount, tier, job);
    }

    private record Input(long amount, int tier) implements IPatternDetails.IInput {

        @Override
        public GenericStack[] possibleInputs() {
            return new GenericStack[] { new GenericStack(EMCKey.of(tier), amount) };
        }

        @Override
        public long getMultiplier() {
            return 1;
        }

        @Override
        public boolean isValid(AEKey input, World level) {
            return input instanceof EMCKey emc && emc.getTier() == tier;
        }

        @Nullable
        @Override
        public AEKey getRemainingKey(AEKey template) {
            return null;
        }

    }

}
