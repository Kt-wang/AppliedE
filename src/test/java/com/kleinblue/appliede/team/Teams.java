/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.team;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import java.math.BigInteger;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Building blocks the team tests share. */
final class Teams {

    static final UUID A = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    static final UUID B = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    static final UUID C = UUID.fromString("00000000-0000-0000-0000-00000000000c");
    static final UUID D = UUID.fromString("00000000-0000-0000-0000-00000000000d");

    /** More EMC than a single long can hold, the amount a ProjectE provider alone would lose. */
    static final BigInteger HUGE = BigInteger.valueOf(Long.MAX_VALUE).add(BigInteger.TEN.pow(30));

    private Teams() { }

    static TeamManager manager() {
        return new TeamManager("test");
    }

    static ItemStack diamond() {
        return new ItemStack(Items.DIAMOND);
    }

    static ItemStack emerald() {
        return new ItemStack(Items.EMERALD);
    }

    /** The same item with another damage value; knowledge tells items apart by item and damage. */
    static ItemStack dye(int damage) {
        return new ItemStack(Items.DYE, 1, damage);
    }

    static void assertTeam(UUID owner, Team team, UUID... members) {
        assertEquals(owner, team.getOwner());
        assertEquals(members.length, team.getMembers().size(), "member count");
        for (UUID member : members) {
            assertTrue(team.isMember(member), "member " + member);
        }
        assertEquals(members.length + 1, team.getAll().size(), "no member listed twice");
        assertEquals(owner, team.getAll().get(0), "the owner is listed first");
        assertFalse(team.isMember(D), "a stranger is never a member");
    }

    static void assertKnown(ItemStack expected, ItemStack actual) {
        assertEquals(expected.getItem(), actual.getItem(), "item");
        assertEquals(expected.getItemDamage(), actual.getItemDamage(), "damage");
    }

    /** What {@link Team#hasKnowledge} answers, asked of the knowledge store alone. */
    static boolean has(TeamKnowledge knowledge, UUID player, ItemStack stack) {
        return knowledge.hasFullKnowledge(player) || TeamKnowledge.contains(knowledge.get(player), stack);
    }

    /** A manager loaded from what the given one writes, as it comes back from the world save. */
    static TeamManager roundTrip(TeamManager manager) {
        var copy = new TeamManager("copy");
        copy.readFromNBT(manager.writeToNBT(new NBTTagCompound()));
        assertEquals(manager.getTeams().size(), copy.getTeams().size(), "team count survives the save");
        return copy;
    }

}
