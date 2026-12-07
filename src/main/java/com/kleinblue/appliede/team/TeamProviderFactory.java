/*
 * Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.team;

import com.kleinblue.appliede.me.service.NoLimitsBridge;

import net.minecraft.entity.player.EntityPlayerMP;

import java.util.UUID;

/**
 * Creates the team knowledge provider suited to the installed mods.
 */
public final class TeamProviderFactory {

    private TeamProviderFactory() { }

    public static TeamKnowledgeProvider create(EntityPlayerMP player) {
        if (NoLimitsBridge.isAvailable()) {
            return new BigTeamKnowledgeProvider(player);
        }
        return new TeamKnowledgeProvider(player);
    }

    public static TeamKnowledgeProvider createOffline(UUID playerUUID) {
        if (NoLimitsBridge.isAvailable()) {
            return new BigTeamKnowledgeProvider(playerUUID);
        }
        return new TeamKnowledgeProvider(playerUUID);
    }

}
