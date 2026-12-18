/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.me.key;

import ae2.api.stacks.AEKey;
import ae2.api.stacks.AEKeyType;
import com.kleinblue.appliede.AppliedE;
import com.kleinblue.appliede.AppliedEConfig;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextComponentTranslation;

import javax.annotation.Nullable;

public final class EMCKeyType extends AEKeyType {

    public static final EMCKeyType TYPE = new EMCKeyType();

    private EMCKeyType() {
        super(new ResourceLocation("projecte", "emc"), EMCKey.class,
            new TextComponentTranslation("key." + AppliedE.MOD_ID + ".emc")
        );
    }

    @Nullable
    @Override
    public AEKey readFromPacket(PacketBuffer input) {
        return EMCKey.of(input.readVarInt());
    }

    @Nullable
    @Override
    public AEKey loadKeyFromTag(NBTTagCompound tag) {
        var tier = tag.getInteger(EMCKey.TIER_TAG);
        return tier > 0 ? EMCKey.of(tier) : null;
    }

    @Override
    public int getAmountPerOperation() {
        return AppliedEConfig.emcPerOperation;
    }

    @Override
    public int getAmountPerByte() {
        return AppliedEConfig.emcPerByte;
    }

    @Override
    public boolean supportsFuzzyRangeSearch() {
        return false;
    }

}
