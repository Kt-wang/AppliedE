/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.me.key;

import ae2.api.stacks.AEKey;
import ae2.api.stacks.AEKeyType;
import com.kleinblue.appliede.AppliedE;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

import java.util.List;
import java.util.Objects;

/**
 * An EMC amount, split into tiers of {@link AppliedE#TIER_LIMIT} so that values beyond a single long can still be
 * represented inside the network. Tier 1 is plain EMC, tier 2 is one TIER_LIMIT, and so on.
 */
public final class EMCKey extends AEKey {

    public static final String TIER_TAG = "tier";
    public static final EMCKey BASE = new EMCKey(1);

    private final int tier;

    private EMCKey(int tier) {
        if (tier <= 0) {
            throw new IllegalArgumentException("Tier must be positive");
        }
        this.tier = tier;
    }

    public static EMCKey of(int tier) {
        return tier == 1 ? BASE : new EMCKey(tier);
    }

    public int getTier() {
        return tier;
    }

    @Override
    public AEKeyType getType() {
        return EMCKeyType.TYPE;
    }

    @Override
    public AEKey dropSecondary() {
        return this;
    }

    @Override
    public NBTTagCompound toTag() {
        var tag = new NBTTagCompound();
        tag.setInteger(TIER_TAG, tier);
        return tag;
    }

    @Override
    public Object getPrimaryKey() {
        return tier;
    }

    @Override
    public ResourceLocation getId() {
        return new ResourceLocation("projecte", "emc_" + tier);
    }

    @Override
    public void writeToPacket(PacketBuffer data) {
        data.writeVarInt(tier);
    }

    @Override
    public Object getReadOnlyStack() {
        return null;
    }

    @Override
    protected ITextComponent computeDisplayName() {
        return new TextComponentTranslation(tier == 1
                ? "key." + AppliedE.MOD_ID + ".emc"
                : "key." + AppliedE.MOD_ID + ".emc_tiered",
            tier
        );
    }

    @Override
    public boolean hasComponents() {
        return true;
    }

    @Override
    public net.minecraft.nbt.NBTBase get(String componentId) {
        return TIER_TAG.equals(componentId) ? toTag().getTag(TIER_TAG) : null;
    }

    @Override
    public void addDrops(long amount, List<ItemStack> drops, World level, BlockPos pos) {
        // EMC is not an item and cannot be dropped
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof EMCKey key && tier == key.tier;
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(tier);
    }

    @Override
    public String toString() {
        return "EMC(tier=" + tier + ")";
    }

}
