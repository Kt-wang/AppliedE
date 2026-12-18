/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.team;

import org.junit.jupiter.api.Test;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants;

import java.math.BigInteger;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The EMC pool of a team: shared by everyone, or one per member. */
class TeamEmcTest extends Booted {

    private static final UUID OWNER = Teams.A;
    private static final UUID MEMBER = Teams.B;
    private static final UUID OTHER = Teams.C;

    @Test
    void sharedPoolIsOneAmountForEveryMember() {
        var pool = new TeamEmc.Shared();

        pool.set(BigInteger.valueOf(5000), MEMBER);

        assertEquals(BigInteger.valueOf(5000), pool.get(OWNER));
        assertEquals(BigInteger.valueOf(5000), pool.get(MEMBER));
        assertEquals(BigInteger.valueOf(5000), pool.get(OTHER));
        assertEquals(BigInteger.valueOf(5000), pool.get(Teams.D));
    }

    @Test
    void individualPoolIsOneAmountPerMember() {
        var pool = new TeamEmc.Individual();

        pool.set(BigInteger.valueOf(5000), OWNER);
        pool.set(BigInteger.valueOf(300), MEMBER);

        assertEquals(BigInteger.valueOf(5000), pool.get(OWNER));
        assertEquals(BigInteger.valueOf(300), pool.get(MEMBER));
        assertEquals(BigInteger.ZERO, pool.get(OTHER), "a member without an amount has nothing");
    }

    @Test
    void sharingToIndividualHandsThePoolToTheOwner() {
        var pool = new TeamEmc.Shared();
        pool.set(BigInteger.valueOf(5000), MEMBER);

        var individual = pool.convert(OWNER);

        assertTrue(individual instanceof TeamEmc.Individual);
        assertEquals(BigInteger.valueOf(5000), individual.get(OWNER));
        assertEquals(BigInteger.ZERO, individual.get(MEMBER));
        assertEquals(BigInteger.ZERO, individual.get(OTHER));
    }

    @Test
    void individualToSharingSumsEveryMembersAmount() {
        var pool = new TeamEmc.Individual();
        pool.set(BigInteger.valueOf(5000), OWNER);
        pool.set(BigInteger.valueOf(300), MEMBER);
        pool.set(Teams.HUGE, OTHER);

        var shared = pool.convert(OWNER);

        assertTrue(shared instanceof TeamEmc.Shared);
        var expected = BigInteger.valueOf(5300).add(Teams.HUGE);
        assertEquals(expected, shared.get(OWNER));
        assertEquals(expected, shared.get(MEMBER));
        assertEquals(expected, shared.get(Teams.D));
    }

    @Test
    void leavingDropsOnlyTheIndividualAmount() {
        var individual = new TeamEmc.Individual();
        individual.set(BigInteger.valueOf(5000), OWNER);
        individual.set(BigInteger.valueOf(300), MEMBER);
        individual.removeMember(MEMBER);
        assertEquals(BigInteger.valueOf(5000), individual.get(OWNER));
        assertEquals(BigInteger.ZERO, individual.get(MEMBER));

        var shared = new TeamEmc.Shared();
        shared.set(BigInteger.valueOf(5000), MEMBER);
        shared.removeMember(MEMBER);
        assertEquals(BigInteger.valueOf(5000), shared.get(OWNER), "a shared pool stays with the team");
        assertEquals(BigInteger.valueOf(5000), shared.get(OTHER));
    }

    @Test
    void sharedPoolSurvivesTheSave() {
        var pool = new TeamEmc.Shared();
        pool.set(Teams.HUGE, MEMBER);

        var tag = pool.write();
        assertEquals("Shared", tag.getString("Type"), "an empty type means a shared pool, as upstream stores it");
        assertEquals(Teams.HUGE.toString(), tag.getString("Emc"), "the amount is kept as text, not as a long");

        var loaded = TeamEmc.load(tag);
        assertEquals(Teams.HUGE, loaded.get(OTHER));
    }

    @Test
    void individualPoolSurvivesTheSave() {
        var pool = new TeamEmc.Individual();
        pool.set(Teams.HUGE, OWNER);
        pool.set(BigInteger.valueOf(300), MEMBER);

        var tag = pool.write();
        assertEquals("Individual", tag.getString("Type"));
        var entries = tag.getTagList("Emc", Constants.NBT.TAG_COMPOUND);
        assertEquals(2, entries.tagCount());

        var loaded = TeamEmc.load(tag);
        assertTrue(loaded instanceof TeamEmc.Individual);
        assertEquals(Teams.HUGE, loaded.get(OWNER));
        assertEquals(BigInteger.valueOf(300), loaded.get(MEMBER));
        assertEquals(BigInteger.ZERO, loaded.get(OTHER));
    }

    @Test
    void missingTypeIsASharedPool() {
        var tag = new NBTTagCompound();
        tag.setString("Emc", "12");
        assertTrue(TeamEmc.load(tag) instanceof TeamEmc.Shared);
        assertEquals(BigInteger.valueOf(12), TeamEmc.load(tag).get(Teams.D));
    }

    @Test
    void savedListIsEmptyWithoutMembers() {
        var tag = new TeamEmc.Individual().write();
        var entries = assertInstanceOf(NBTTagList.class, tag.getTag("Emc"));
        assertEquals(0, entries.tagCount());
    }

}
