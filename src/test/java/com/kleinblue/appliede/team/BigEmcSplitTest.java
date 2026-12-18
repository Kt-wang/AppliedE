/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.team;

import com.lord.projecte_no_limits.bigemc.BigEmc;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * How a team amount is split into the long ProjectE stores and the reserve ProjectE No Limits adds. A provider only
 * exists on a running server, so this covers the arithmetic it relies on.
 */
class BigEmcSplitTest {

    @Test
    void theLongPartOfAnAmountNeverExceedsALong() {
        assertEquals(5000L, TeamKnowledgeProvider.longPart(BigInteger.valueOf(5000)));
        assertEquals(Long.MAX_VALUE, TeamKnowledgeProvider.longPart(Teams.HUGE));
        assertEquals(0L, TeamKnowledgeProvider.longPart(BigInteger.ZERO));
        assertEquals(Long.MAX_VALUE, TeamKnowledgeProvider.longPart(BigInteger.TEN.pow(400)));
    }

    @Test
    void theReserveIsWhatDoesNotFitIntoALong() {
        assertEquals(BigInteger.ZERO, TeamKnowledgeProvider.reserveOf(BigInteger.valueOf(5000)));
        assertEquals(BigInteger.ZERO, TeamKnowledgeProvider.reserveOf(BigInteger.valueOf(Long.MAX_VALUE)));
        assertEquals(BigInteger.TEN.pow(30), TeamKnowledgeProvider.reserveOf(Teams.HUGE));
    }

    @Test
    void thePartsAddUpToTheAmount() {
        var total = BigInteger.valueOf(Long.MAX_VALUE).multiply(BigInteger.TEN).add(BigInteger.valueOf(77));

        assertEquals(total,
            BigInteger.valueOf(TeamKnowledgeProvider.longPart(total)).add(TeamKnowledgeProvider.reserveOf(total))
        );
    }

    @Test
    void theSplitIsTheOneNoLimitsUses() {
        assertEquals(BigInteger.valueOf(Long.MAX_VALUE), BigEmc.LONG_MAX);
        assertEquals("pnl_reserve", BigEmc.NBT_KEY);
    }

}
