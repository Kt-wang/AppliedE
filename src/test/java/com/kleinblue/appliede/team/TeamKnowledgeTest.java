/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.team;

import org.junit.jupiter.api.Test;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.Constants;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The transmutation knowledge of a team: shared by everyone, or one set per member. */
class TeamKnowledgeTest extends Booted {

    private static final UUID OWNER = Teams.A;
    private static final UUID MEMBER = Teams.B;
    private static final UUID OTHER = Teams.C;

    @Test
    void sharedKnowledgeIsOneSetForEveryMember() {
        var knowledge = new TeamKnowledge.Shared();

        assertTrue(knowledge.add(MEMBER, Teams.diamond()));
        assertTrue(knowledge.hasFullKnowledge(OWNER) == knowledge.hasFullKnowledge(MEMBER));
        assertTrue(Teams.has(knowledge, OWNER, Teams.diamond()));
        assertTrue(Teams.has(knowledge, Teams.D, Teams.diamond()));
        assertFalse(Teams.has(knowledge, OWNER, Teams.emerald()));
    }

    @Test
    void addingTheSameItemTwiceChangesNothing() {
        var knowledge = new TeamKnowledge.Shared();

        assertTrue(knowledge.add(OWNER, Teams.diamond()));
        assertFalse(knowledge.add(MEMBER, Teams.diamond()));
        assertEquals(1, knowledge.get(OWNER).size());
    }

    @Test
    void knowledgeIsMatchedByItemAndDamageOnly() {
        var knowledge = new TeamKnowledge.Shared();
        knowledge.add(OWNER, Teams.dye(1));

        assertTrue(Teams.has(knowledge, MEMBER, Teams.dye(1)));
        assertFalse(Teams.has(knowledge, MEMBER, Teams.dye(2)), "another damage value is another item");

        var stack = new ItemStack(Items.DYE, 64, 1);
        stack.setTagCompound(new NBTTagCompound());
        stack.getTagCompound().setString("display", "Name");
        assertTrue(Teams.has(knowledge, MEMBER, stack), "count and NBT do not matter to ProjectE 1.12.2");
    }

    @Test
    void knowledgeIsStoredAsASingleItem() {
        var knowledge = new TeamKnowledge.Shared();

        knowledge.add(OWNER, new ItemStack(Items.DIAMOND, 64));

        assertEquals(1, knowledge.get(OWNER).get(0).getCount());
    }

    @Test
    void theListHandedOutIsACopy() {
        var knowledge = new TeamKnowledge.Shared();
        knowledge.add(OWNER, Teams.diamond());

        assertThrows(UnsupportedOperationException.class, () -> knowledge.get(OWNER).clear());
        var stack = new ItemStack(Items.DIAMOND);
        assertThrows(UnsupportedOperationException.class, () -> knowledge.get(OWNER).add(stack));
        assertEquals(1, knowledge.get(OWNER).size(), "the team keeps its knowledge");
    }

    @Test
    void removingForgetsTheItemForEveryone() {
        var knowledge = new TeamKnowledge.Shared();
        knowledge.add(OWNER, Teams.diamond());
        knowledge.add(OWNER, Teams.emerald());

        assertTrue(knowledge.remove(MEMBER, new ItemStack(Items.DIAMOND, 7)));
        assertFalse(knowledge.remove(MEMBER, Teams.diamond()));
        assertFalse(Teams.has(knowledge, OWNER, Teams.diamond()));
        assertTrue(Teams.has(knowledge, OTHER, Teams.emerald()));
    }

    @Test
    void individualKnowledgeIsKeptPerMember() {
        var knowledge = new TeamKnowledge.Individual();

        assertTrue(knowledge.add(OWNER, Teams.diamond()));
        assertTrue(knowledge.add(MEMBER, Teams.emerald()));
        assertFalse(knowledge.add(OWNER, Teams.diamond()));

        assertTrue(Teams.has(knowledge, OWNER, Teams.diamond()));
        assertFalse(Teams.has(knowledge, OWNER, Teams.emerald()));
        assertFalse(Teams.has(knowledge, MEMBER, Teams.diamond()));
        assertTrue(Teams.has(knowledge, MEMBER, Teams.emerald()));
        assertTrue(knowledge.get(OTHER).isEmpty());
    }

    @Test
    void clearingForgetsTheItemsOfOneMemberOnly() {
        var knowledge = new TeamKnowledge.Individual();
        knowledge.add(OWNER, Teams.diamond());
        knowledge.add(MEMBER, Teams.emerald());

        knowledge.clear(OWNER);

        assertTrue(knowledge.get(OWNER).isEmpty());
        assertEquals(1, knowledge.get(MEMBER).size());

        var shared = new TeamKnowledge.Shared();
        shared.add(OWNER, Teams.diamond());
        shared.clear(OWNER);
        assertTrue(shared.get(MEMBER).isEmpty(), "shared knowledge belongs to the whole team");
    }

    @Test
    void fullKnowledgeIsTrackedPerMember() {
        var knowledge = new TeamKnowledge.Individual();

        knowledge.setFullKnowledge(MEMBER, true);

        assertTrue(knowledge.hasFullKnowledge(MEMBER));
        assertTrue(Teams.has(knowledge, MEMBER, Teams.diamond()), "full knowledge knows every item");
        assertFalse(knowledge.hasFullKnowledge(OWNER));
        assertFalse(Teams.has(knowledge, OWNER, Teams.diamond()));

        knowledge.setFullKnowledge(MEMBER, false);
        assertFalse(knowledge.hasFullKnowledge(MEMBER));
    }

    @Test
    void fullKnowledgeAppliesToEveryoneWhenShared() {
        var knowledge = new TeamKnowledge.Shared();

        knowledge.setFullKnowledge(MEMBER, true);

        assertTrue(knowledge.hasFullKnowledge(OWNER));
        assertTrue(Teams.has(knowledge, OTHER, Teams.emerald()));
    }

    @Test
    void leavingDropsOnlyTheIndividualKnowledge() {
        var individual = new TeamKnowledge.Individual();
        individual.add(OWNER, Teams.diamond());
        individual.add(MEMBER, Teams.emerald());
        individual.setFullKnowledge(MEMBER, true);
        individual.removeMember(MEMBER);

        assertEquals(1, individual.get(OWNER).size());
        assertTrue(individual.get(MEMBER).isEmpty());
        assertFalse(individual.hasFullKnowledge(MEMBER));

        var shared = new TeamKnowledge.Shared();
        shared.add(OWNER, Teams.diamond());
        shared.removeMember(MEMBER);
        assertTrue(Teams.has(shared, OTHER, Teams.diamond()), "shared knowledge stays with the team");
    }

    @Test
    void sharingToIndividualHandsTheKnowledgeToTheOwner() {
        var shared = new TeamKnowledge.Shared();
        shared.add(MEMBER, Teams.diamond());
        shared.add(OWNER, Teams.emerald());
        shared.setFullKnowledge(OWNER, true);

        var individual = shared.convert(OWNER);

        assertTrue(individual instanceof TeamKnowledge.Individual);
        assertEquals(2, individual.get(OWNER).size());
        assertTrue(individual.hasFullKnowledge(OWNER));
        assertTrue(individual.get(MEMBER).isEmpty());
        assertFalse(individual.hasFullKnowledge(MEMBER));
    }

    @Test
    void individualToSharingJoinsEveryMembersKnowledge() {
        var individual = new TeamKnowledge.Individual();
        individual.add(OWNER, Teams.diamond());
        individual.add(MEMBER, Teams.emerald());
        individual.add(MEMBER, Teams.diamond());
        individual.setFullKnowledge(OTHER, true);

        var shared = individual.convert(OWNER);

        assertTrue(shared instanceof TeamKnowledge.Shared);
        assertEquals(2, shared.get(MEMBER).size(), "the same item is listed once");
        assertTrue(Teams.has(shared, OTHER, Teams.diamond()));
        assertTrue(Teams.has(shared, OTHER, Teams.emerald()));
        assertTrue(shared.hasFullKnowledge(MEMBER), "one member with full knowledge gives it to the team");
    }

    @Test
    void individualKnowledgeSurvivesTheSave() {
        var knowledge = new TeamKnowledge.Individual();
        knowledge.add(OWNER, Teams.diamond());
        knowledge.add(MEMBER, Teams.emerald());
        knowledge.add(MEMBER, Teams.dye(3));
        knowledge.setFullKnowledge(OTHER, true);

        var loaded = TeamKnowledge.load(knowledge.write());

        assertTrue(loaded instanceof TeamKnowledge.Individual);
        assertEquals(1, loaded.get(OWNER).size());
        Teams.assertKnown(Teams.diamond(), loaded.get(OWNER).get(0));
        assertEquals(2, loaded.get(MEMBER).size());
        assertTrue(Teams.has(loaded, MEMBER, Teams.dye(3)));
        assertTrue(loaded.hasFullKnowledge(OTHER), "full knowledge without a list is saved as well");
        assertFalse(loaded.hasFullKnowledge(OWNER));
        assertTrue(loaded.get(OTHER).isEmpty());
    }

    @Test
    void sharedKnowledgeSurvivesTheSave() {
        var knowledge = new TeamKnowledge.Shared();
        knowledge.add(OWNER, Teams.diamond());
        knowledge.add(OWNER, Teams.emerald());
        knowledge.setFullKnowledge(OWNER, true);

        var tag = knowledge.write();
        assertEquals("Shared", tag.getString("Type"));
        assertEquals(2, tag.getTagList("Knowledge", Constants.NBT.TAG_COMPOUND).tagCount());

        var loaded = TeamKnowledge.load(tag);
        assertTrue(loaded.hasFullKnowledge(MEMBER));
        assertEquals(2, loaded.get(MEMBER).size());
        assertTrue(Teams.has(loaded, OTHER, Teams.diamond()));
    }

    @Test
    void missingTypeIsSharedKnowledge() {
        var tag = new NBTTagCompound();
        var loaded = TeamKnowledge.load(tag);
        assertTrue(loaded instanceof TeamKnowledge.Shared);
        List<ItemStack> list = loaded.get(OWNER);
        assertTrue(list.isEmpty());
    }

}
