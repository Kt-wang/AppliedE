/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.mixin;

import com.kleinblue.appliede.team.TeamManager;
import com.kleinblue.appliede.team.TeamProviderFactory;
import moze_intel.projecte.api.capabilities.IKnowledgeProvider;
import moze_intel.projecte.impl.TransmutationOffline;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.UUID;

/**
 * ProjectE reads the knowledge of a player who is offline from his player file. With team sharing that knowledge
 * lives in the team instead, so the team provider takes the place of the copy made from the player file.
 */
@Mixin(TransmutationOffline.class)
public abstract class TransmutationOfflineMixin {

    @Shadow @Final private static Map<UUID, IKnowledgeProvider> cachedKnowledgeProviders;

    @Inject(method = "cacheOfflineData", at = @At("HEAD"), cancellable = true, require = 0)
    private static void appliede$useTeamProvider(UUID playerUUID, CallbackInfoReturnable<Boolean> cir) {
        if (!TeamManager.isEnabled() || TeamManager.get() == null) {
            return;
        }

        cachedKnowledgeProviders.put(playerUUID, TeamProviderFactory.createOffline(playerUUID));
        cir.setReturnValue(true);
    }

}
