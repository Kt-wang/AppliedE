/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.compat;

import com.lord.projecte_no_limits.bigemc.BigEmc;
import com.lord.projecte_no_limits.bigemc.IBigEmcHolder;
import moze_intel.projecte.api.ProjectEAPI;
import moze_intel.projecte.api.capabilities.IKnowledgeProvider;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;

import java.math.BigInteger;

/**
 * Client half of the reserve sync that ProjectE No Limits sends on its own packet.
 * <p>
 * This is the original handler body, kept as it was: parse the value, hop to the client thread, and store it on the
 * player's knowledge provider when that provider carries the mod's reserve field. It lives in its own class so that a
 * dedicated server never links against anything client only - {@link NoLimitsReserveSync} reaches it by name.
 */
public final class ClientReserveApplier {

    private ClientReserveApplier() { }

    public static void apply(String raw) {
        final BigInteger reserve = BigEmc.parse(raw);

        Minecraft.getMinecraft().addScheduledTask(() -> {
            EntityPlayerSP player = Minecraft.getMinecraft().player;

            if (player == null) {
                return;
            }

            IKnowledgeProvider knowledge = player.getCapability(ProjectEAPI.KNOWLEDGE_CAPABILITY, null);

            if (knowledge instanceof IBigEmcHolder) {
                ((IBigEmcHolder) knowledge).setPnlReserve(reserve);
            }
        });
    }

}
