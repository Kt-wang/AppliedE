/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.team;

import com.lord.projecte_no_limits.bigemc.IBigEmcHolder;

import net.minecraft.entity.player.EntityPlayer;

import java.math.BigInteger;
import java.util.UUID;

/**
 * The team knowledge provider for a server that runs ProjectE No Limits. Team EMC beyond a long is handed to the big
 * EMC reserve of No Limits, so a team is not limited to the EMC of a single long. Without No Limits the plain
 * {@link TeamKnowledgeProvider} is used and the limit is the one of ProjectE.
 * <p>
 * Only load and instantiate this class while No Limits is installed.
 */
public final class BigTeamKnowledgeProvider extends TeamKnowledgeProvider implements IBigEmcHolder {

    public BigTeamKnowledgeProvider(EntityPlayer player) {
        super(player);
    }

    public BigTeamKnowledgeProvider(UUID playerUUID) {
        super(playerUUID);
    }

    @Override
    public BigInteger getPnlReserve() {
        var team = team();
        return team != null ? reserveOf(team.getEmc(playerId())) : BigInteger.ZERO;
    }

    @Override
    public void setPnlReserve(BigInteger reserve) {
        var team = team();
        if (team == null) {
            return;
        }

        UUID player = playerId();
        team.setEmc(BigInteger.valueOf(getEmc()).add(reserve), player);
    }

}
