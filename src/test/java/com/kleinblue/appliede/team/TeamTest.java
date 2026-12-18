/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.team;

import org.junit.jupiter.api.Test;

import net.minecraft.nbt.NBTTagCompound;

import java.math.BigInteger;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Membership, the switching of what is shared, and the save of the teams, as the upstream {@code TPTeam} does it. */
class TeamTest extends Booted {

    private static final UUID OWNER = Teams.A;
    private static final UUID MEMBER = Teams.B;
    private static final UUID OTHER = Teams.C;
    private static final UUID STRANGER = Teams.D;

    private final TeamManager manager = Teams.manager();

    private Team soloTeam(UUID player) {
        return manager.getOrCreateTeam(player);
    }

    private Team teamWithMembers(UUID owner, UUID... members) {
        var team = soloTeam(owner);
        for (UUID member : members) {
            team.addMember(member);
        }
        return team;
    }

    @Test
    void aNewTeamHoldsOnlyItsOwner() {
        var team = soloTeam(OWNER);

        Teams.assertTeam(OWNER, team);
        assertTrue(team.isOwner(OWNER));
        assertFalse(team.isOwner(MEMBER));
        assertTrue(team.isSharingEmc());
        assertTrue(team.isSharingKnowledge());
        assertEquals(BigInteger.ZERO, team.getEmc(OWNER));
        assertTrue(team.getOwnKnowledge(OWNER).isEmpty());
        assertFalse(team.hasKnowledge(OWNER, Teams.diamond()));
        assertEquals(team, manager.getOrCreateTeam(OWNER), "the same player gets the same team");
        assertEquals(1, manager.getTeams().size());
    }

    @Test
    void aPlayerIsFoundInHisTeamAfterJoiningAndLeaving() {
        var team = teamWithMembers(OWNER, MEMBER);

        assertEquals(team, manager.getTeamByMember(MEMBER));
        Teams.assertTeam(OWNER, team, MEMBER);

        team.removeMember(MEMBER);
        assertNull(manager.getTeamByMember(MEMBER), "a player who left is no longer found in the team");
        Teams.assertTeam(OWNER, team);

        team.addMember(MEMBER);
        assertEquals(team, manager.getTeamByMember(MEMBER), "a player who comes back is found again");
    }

    @Test
    void aMemberWhoLeavesIsForgotten() {
        var team = teamWithMembers(OWNER, MEMBER, OTHER);

        assertTrue(team.removeMember(MEMBER));

        Teams.assertTeam(OWNER, team, OTHER);
        assertFalse(team.isMember(MEMBER));
        assertTrue(manager.isDirty(), "the change is saved");
    }

    @Test
    void theOwnerLeavingHandsTheTeamToAMember() {
        for (int i = 0; i < 40; i++) {
            var local = Teams.manager();
            var team = local.getOrCreateTeam(OWNER);
            local.getOrCreateTeam(MEMBER);
            local.getOrCreateTeam(OTHER);
            team.addMember(MEMBER);
            team.addMember(OTHER);

            assertTrue(team.removeMember(OWNER));

            UUID owner = team.getOwner();
            assertTrue(owner.equals(MEMBER) || owner.equals(OTHER), "a member takes over");
            UUID left = owner.equals(MEMBER) ? OTHER : MEMBER;
            Teams.assertTeam(owner, team, left);
            assertFalse(team.isMember(OWNER));
            assertNull(local.getTeamByMember(OWNER));
        }
    }

    @Test
    void theOwnerLeavingAloneDeletesTheTeam() {
        var team = teamWithMembers(OWNER, MEMBER);
        team.removeMember(MEMBER);

        assertFalse(team.removeMember(OWNER), "nothing is left of the team");

        assertNull(manager.getTeam(team.getId()));
        assertNull(manager.getTeamByMember(OWNER));
        assertEquals(0, manager.getTeams().size());
    }

    @Test
    void theOwnerLeavingAloneDeletesHisTeamFromTheSave() {
        var team = soloTeam(OWNER);

        assertFalse(team.removeMember(OWNER));

        var loaded = Teams.roundTrip(manager);
        assertEquals(0, loaded.getTeams().size());
    }

    @Test
    void removingSomeoneOutsideTheTeamChangesNothing() {
        var team = teamWithMembers(OWNER, MEMBER);

        assertTrue(team.removeMember(STRANGER));

        Teams.assertTeam(OWNER, team, MEMBER);
    }

    @Test
    void ownershipIsHandedToAMember() {
        var team = teamWithMembers(OWNER, MEMBER, OTHER);

        team.transferOwner(OTHER);
        Teams.assertTeam(OTHER, team, MEMBER, OWNER);

        team.transferOwner(OWNER);
        Teams.assertTeam(OWNER, team, MEMBER, OTHER);

        team.transferOwner(STRANGER);
        team.transferOwner(OWNER);
        Teams.assertTeam(OWNER, team, MEMBER, OTHER);
    }

    @Test
    void everyoneSpendsTheSameEmcWhileShared() {
        var team = teamWithMembers(OWNER, MEMBER);

        team.setEmc(BigInteger.valueOf(5000), MEMBER);

        assertEquals(BigInteger.valueOf(5000), team.getEmc(OWNER));
        assertEquals(BigInteger.valueOf(5000), team.getEmc(MEMBER));
        team.setEmc(team.getEmc(OTHER).subtract(BigInteger.valueOf(200)), OTHER);
        assertEquals(BigInteger.valueOf(4800), team.getEmc(OWNER), "what one spends is gone for everyone");
    }

    @Test
    void emcPastALongIsNotLost() {
        var team = teamWithMembers(OWNER, MEMBER);

        team.setEmc(Teams.HUGE, MEMBER);

        assertEquals(Teams.HUGE, team.getEmc(OWNER));
        var loaded = Teams.roundTrip(manager).getTeamByMember(MEMBER);
        assertEquals(Teams.HUGE, loaded.getEmc(MEMBER));
    }

    @Test
    void aNegativeAmountBecomesZero() {
        var team = soloTeam(OWNER);

        team.setEmc(BigInteger.valueOf(-5), OWNER);

        assertEquals(BigInteger.ZERO, team.getEmc(OWNER));
    }

    @Test
    void turningEmcSharingOffGivesThePoolToTheOwner() {
        var team = teamWithMembers(OWNER, MEMBER);
        team.setEmc(BigInteger.valueOf(5000), MEMBER);

        team.setSharingEmc(false);

        assertFalse(team.isSharingEmc());
        assertEquals(BigInteger.valueOf(5000), team.getEmc(OWNER));
        assertEquals(BigInteger.ZERO, team.getEmc(MEMBER));
    }

    @Test
    void turningEmcSharingOnPoolsEveryAmount() {
        var team = teamWithMembers(OWNER, MEMBER, OTHER);
        team.setSharingEmc(false);
        team.setEmc(BigInteger.valueOf(5000), OWNER);
        team.setEmc(BigInteger.valueOf(300), MEMBER);
        team.setEmc(Teams.HUGE, OTHER);

        team.setSharingEmc(true);

        var pooled = BigInteger.valueOf(5300).add(Teams.HUGE);
        assertEquals(pooled, team.getEmc(OWNER));
        assertEquals(pooled, team.getEmc(MEMBER));
        assertEquals(pooled, team.getEmc(OTHER));
    }

    @Test
    void turningSharingOffAndOnAgainKeepsTheTotal() {
        var team = teamWithMembers(OWNER, MEMBER);
        team.setEmc(BigInteger.valueOf(5000), OWNER);

        team.setSharingEmc(false);
        team.setSharingEmc(true);

        assertEquals(BigInteger.valueOf(5000), team.getEmc(MEMBER));
    }

    @Test
    void switchingWhatIsSharedAlreadySetChangesNothing() {
        var team = teamWithMembers(OWNER, MEMBER);
        team.setEmc(BigInteger.valueOf(5000), OWNER);
        team.addKnowledge(OWNER, Teams.diamond());

        team.setSharingEmc(true);
        team.setSharingKnowledge(true);

        assertEquals(BigInteger.valueOf(5000), team.getEmc(MEMBER));
        assertTrue(team.hasKnowledge(MEMBER, Teams.diamond()));
    }

    @Test
    void aSharedPoolStaysWithTheTeamWhenSomeoneLeaves() {
        var team = teamWithMembers(OWNER, MEMBER, OTHER);
        team.setEmc(BigInteger.valueOf(5000), MEMBER);
        team.addKnowledge(MEMBER, Teams.diamond());

        team.removeMember(MEMBER);

        assertEquals(BigInteger.valueOf(5000), team.getEmc(OWNER));
        assertTrue(team.hasKnowledge(OTHER, Teams.diamond()));
    }

    @Test
    void aSharedPoolStaysWithTheTeamWhenTheOwnerLeaves() {
        var team = teamWithMembers(OWNER, MEMBER);
        team.setEmc(Teams.HUGE, OWNER);
        team.addKnowledge(OWNER, Teams.diamond());

        team.removeMember(OWNER);

        Teams.assertTeam(MEMBER, team);
        assertEquals(Teams.HUGE, team.getEmc(MEMBER));
        assertTrue(team.hasKnowledge(MEMBER, Teams.diamond()));
    }

    @Test
    void whatIsNotSharedIsDroppedWithTheOneWhoLeaves() {
        var team = teamWithMembers(OWNER, MEMBER, OTHER);
        team.setSharingEmc(false);
        team.setSharingKnowledge(false);
        team.setEmc(BigInteger.valueOf(5000), OWNER);
        team.setEmc(BigInteger.valueOf(300), MEMBER);
        team.addKnowledge(OWNER, Teams.diamond());
        team.addKnowledge(MEMBER, Teams.emerald());
        team.setFullKnowledge(true, MEMBER);

        team.removeMember(MEMBER);

        assertEquals(BigInteger.valueOf(5000), team.getEmc(OWNER));
        assertEquals(BigInteger.ZERO, team.getEmc(OTHER));
        assertTrue(team.hasKnowledge(OWNER, Teams.diamond()));
        assertFalse(team.hasKnowledge(OWNER, Teams.emerald()));
        assertFalse(team.hasKnowledge(OWNER, Teams.emerald()));
        assertFalse(team.hasFullKnowledge(OTHER));
    }

    @Test
    void theOwnerLeavingATeamThatDoesNotShareKeepsTheRest() {
        var team = teamWithMembers(OWNER, MEMBER);
        team.setSharingEmc(false);
        team.setSharingKnowledge(false);
        team.setEmc(BigInteger.valueOf(5000), OWNER);
        team.setEmc(BigInteger.valueOf(300), MEMBER);
        team.addKnowledge(MEMBER, Teams.emerald());

        team.removeMember(OWNER);

        Teams.assertTeam(MEMBER, team);
        assertEquals(BigInteger.valueOf(300), team.getEmc(MEMBER));
        assertTrue(team.hasKnowledge(MEMBER, Teams.emerald()));
    }

    @Test
    void turningKnowledgeSharingOffGivesTheKnowledgeToTheOwner() {
        var team = teamWithMembers(OWNER, MEMBER);
        team.addKnowledge(OWNER, Teams.diamond());
        team.addKnowledge(MEMBER, Teams.emerald());
        team.setFullKnowledge(true, MEMBER);

        team.setSharingKnowledge(false);

        assertFalse(team.isSharingKnowledge());
        assertTrue(team.hasKnowledge(OWNER, Teams.diamond()));
        assertTrue(team.hasKnowledge(OWNER, Teams.emerald()));
        assertTrue(team.hasFullKnowledge(OWNER));
        assertFalse(team.hasKnowledge(MEMBER, Teams.diamond()));
        assertFalse(team.hasFullKnowledge(MEMBER));
    }

    @Test
    void turningKnowledgeSharingOnJoinsEverySet() {
        var team = teamWithMembers(OWNER, MEMBER);
        team.setSharingKnowledge(false);
        team.addKnowledge(OWNER, Teams.diamond());
        team.addKnowledge(MEMBER, Teams.emerald());
        team.addKnowledge(MEMBER, Teams.diamond());

        team.setSharingKnowledge(true);

        assertEquals(2, team.getOwnKnowledge(OTHER).size());
        assertTrue(team.hasKnowledge(OTHER, Teams.diamond()));
        assertTrue(team.hasKnowledge(OTHER, Teams.emerald()));
    }

    @Test
    void fullKnowledgeIsKeptPerMemberWhileNotShared() {
        var team = teamWithMembers(OWNER, MEMBER);
        team.setSharingKnowledge(false);

        team.setFullKnowledge(true, MEMBER);

        assertTrue(team.hasKnowledge(MEMBER, Teams.diamond()));
        assertFalse(team.hasKnowledge(OWNER, Teams.diamond()));
    }

    @Test
    /** Full knowledge is turned off by the provider of the player, as upstream does; the team only forgets the items. */
    void clearingForgetsTheItems() {
        var team = soloTeam(OWNER);
        team.addKnowledge(OWNER, Teams.diamond());
        team.setFullKnowledge(true, OWNER);

        team.clearKnowledge(OWNER);

        assertTrue(team.hasFullKnowledge(OWNER));
        assertTrue(team.getOwnKnowledge(OWNER).isEmpty());
    }

    @Test
    void removingKnowledgeForgetsIt() {
        var team = soloTeam(OWNER);
        team.addKnowledge(OWNER, Teams.diamond());
        team.addKnowledge(OWNER, Teams.dye(1));

        assertFalse(team.removeKnowledge(OWNER, Teams.emerald()));
        assertTrue(team.removeKnowledge(OWNER, Teams.dye(1)));

        assertEquals(1, team.getOwnKnowledge(OWNER).size());
        assertTrue(team.hasKnowledge(OWNER, Teams.diamond()));
    }

    @Test
    void theListsHandedOutAreCopies() {
        var team = teamWithMembers(OWNER, MEMBER);
        team.addKnowledge(OWNER, Teams.diamond());

        team.getMembers().clear();
        assertThrows(UnsupportedOperationException.class, () -> team.getOwnKnowledge(OWNER).clear());

        assertEquals(1, team.getMembers().size());
        assertEquals(1, team.getOwnKnowledge(OWNER).size());
    }

    @Test
    void theOwnerTakesHisPoolAndKnowledgeWithHimWhenHeJoinsAnotherTeam() {
        var original = teamWithMembers(OWNER, MEMBER);
        original.setEmc(BigInteger.valueOf(1000), OWNER);
        original.addKnowledge(OWNER, Teams.diamond());
        original.setFullKnowledge(true, OWNER);

        var target = teamWithMembers(OTHER);
        target.setEmc(BigInteger.valueOf(100), OTHER);
        target.addKnowledge(OTHER, Teams.emerald());

        target.addMemberWithKnowledge(original, OWNER);

        Teams.assertTeam(OTHER, target, OWNER);
        assertEquals(BigInteger.valueOf(1100), target.getEmc(OWNER));
        assertEquals(BigInteger.valueOf(1100), target.getEmc(OTHER));
        assertTrue(target.hasKnowledge(OWNER, Teams.diamond()));
        assertTrue(target.hasKnowledge(OWNER, Teams.emerald()));
        assertTrue(target.hasFullKnowledge(OWNER));

        Teams.assertTeam(MEMBER, original);
        assertEquals(BigInteger.ZERO, original.getEmc(MEMBER), "what the owner took is gone from his old team");
        assertFalse(original.hasKnowledge(MEMBER, Teams.diamond()));
        assertFalse(original.hasFullKnowledge(MEMBER));
        assertEquals(2, manager.getTeams().size());
    }

    @Test
    void aMemberTakesNothingFromASharedTeamWhenHeJoinsAnother() {
        var original = teamWithMembers(OWNER, MEMBER);
        original.setEmc(BigInteger.valueOf(1000), OWNER);
        original.addKnowledge(OWNER, Teams.diamond());

        var target = teamWithMembers(OTHER);
        target.setEmc(BigInteger.valueOf(100), OTHER);
        target.addKnowledge(OTHER, Teams.emerald());

        target.addMemberWithKnowledge(original, MEMBER);

        Teams.assertTeam(OTHER, target, MEMBER);
        assertEquals(BigInteger.valueOf(100), target.getEmc(OWNER), "a shared pool is not his to take");
        assertFalse(target.hasKnowledge(OWNER, Teams.diamond()));
        assertFalse(target.hasKnowledge(MEMBER, Teams.diamond()));

        Teams.assertTeam(OWNER, original);
        assertEquals(BigInteger.valueOf(1000), original.getEmc(OWNER));
        assertTrue(original.hasKnowledge(OWNER, Teams.diamond()));
    }

    @Test
    void aMemberTakesHisOwnEmcAndKnowledgeFromATeamThatDoesNotShare() {
        var original = teamWithMembers(OWNER, MEMBER);
        original.setSharingEmc(false);
        original.setSharingKnowledge(false);
        original.setEmc(BigInteger.valueOf(5000), OWNER);
        original.setEmc(BigInteger.valueOf(300), MEMBER);
        original.addKnowledge(OWNER, Teams.diamond());
        original.addKnowledge(MEMBER, Teams.emerald());
        original.setFullKnowledge(true, MEMBER);

        var target = teamWithMembers(OTHER);
        target.setSharingEmc(false);
        target.setSharingKnowledge(false);
        target.setEmc(BigInteger.valueOf(100), OTHER);
        target.addKnowledge(OTHER, Teams.dye(1));

        target.addMemberWithKnowledge(original, MEMBER);

        assertEquals(BigInteger.valueOf(300), target.getEmc(MEMBER));
        assertEquals(BigInteger.valueOf(100), target.getEmc(OTHER), "the owner of the team he joined keeps his own");
        assertTrue(target.hasKnowledge(MEMBER, Teams.emerald()));
        // His full knowledge came along, so there is nothing he does not know any more.
        assertTrue(target.hasKnowledge(MEMBER, Teams.diamond()));
        assertTrue(target.hasFullKnowledge(MEMBER));
        assertFalse(target.hasFullKnowledge(OTHER));

        Teams.assertTeam(OWNER, original);
        assertEquals(BigInteger.valueOf(5000), original.getEmc(OWNER));
        assertEquals(BigInteger.ZERO, original.getEmc(MEMBER));
        assertFalse(original.hasKnowledge(OWNER, Teams.emerald()));
    }

    @Test
    void aMemberOfATeamThatSharesOnlyItsEmcTakesHisKnowledge() {
        var original = teamWithMembers(OWNER, MEMBER);
        original.setSharingKnowledge(false);
        original.setEmc(BigInteger.valueOf(1000), OWNER);
        original.addKnowledge(MEMBER, Teams.emerald());

        var target = teamWithMembers(OTHER);

        target.addMemberWithKnowledge(original, MEMBER);

        assertEquals(BigInteger.ZERO, target.getEmc(MEMBER), "the EMC was shared, so it stays behind");
        assertTrue(target.hasKnowledge(MEMBER, Teams.emerald()));
        assertFalse(original.hasKnowledge(OWNER, Teams.emerald()));
    }

    @Test
    void aMemberOfATeamThatSharesOnlyItsKnowledgeTakesHisEmc() {
        var original = teamWithMembers(OWNER, MEMBER);
        original.setSharingEmc(false);
        original.setEmc(BigInteger.valueOf(300), MEMBER);
        original.addKnowledge(OWNER, Teams.diamond());

        var target = teamWithMembers(OTHER);
        target.setSharingEmc(false);

        target.addMemberWithKnowledge(original, MEMBER);

        assertEquals(BigInteger.valueOf(300), target.getEmc(MEMBER));
        assertFalse(target.hasKnowledge(MEMBER, Teams.diamond()), "the knowledge was shared, so it stays behind");
        assertTrue(original.hasKnowledge(OWNER, Teams.diamond()));
    }

    @Test
    void joiningFromATeamOfOneDeletesThatTeam() {
        var original = soloTeam(OWNER);
        original.setEmc(BigInteger.valueOf(300), OWNER);
        original.addKnowledge(OWNER, Teams.emerald());
        var target = teamWithMembers(OTHER);
        assertEquals(2, manager.getTeams().size());

        target.addMemberWithKnowledge(original, OWNER);

        assertEquals(1, manager.getTeams().size(), "the empty team of the one who joined is deleted");
        assertNull(manager.getTeam(original.getId()));
        assertEquals(target, manager.getTeamByMember(OWNER));
        assertEquals(BigInteger.valueOf(300), target.getEmc(OWNER));
        assertTrue(target.hasKnowledge(OWNER, Teams.emerald()));
    }

    @Test
    void whatIsSharedComesBackFromTheSave() {
        var team = teamWithMembers(OWNER, MEMBER);
        team.setEmc(Teams.HUGE, OWNER);
        team.addKnowledge(OWNER, Teams.diamond());
        team.addKnowledge(MEMBER, Teams.emerald());
        team.setFullKnowledge(true, OWNER);
        var savedId = team.getId();

        var loaded = Teams.roundTrip(manager).getTeamByMember(MEMBER);

        assertEquals(savedId, loaded.getId());
        assertTrue(loaded.isSharingEmc());
        assertTrue(loaded.isSharingKnowledge());
        Teams.assertTeam(OWNER, loaded, MEMBER);
        assertEquals(Teams.HUGE, loaded.getEmc(MEMBER));
        assertEquals(2, loaded.getOwnKnowledge(MEMBER).size());
        assertTrue(loaded.hasKnowledge(MEMBER, Teams.diamond()));
        assertTrue(loaded.hasFullKnowledge(MEMBER));
    }

    @Test
    void whatIsNotSharedComesBackFromTheSave() {
        var team = teamWithMembers(OWNER, MEMBER, OTHER);
        team.setSharingEmc(false);
        team.setSharingKnowledge(false);
        team.setEmc(Teams.HUGE, OWNER);
        team.setEmc(BigInteger.valueOf(300), MEMBER);
        team.addKnowledge(OWNER, Teams.diamond());
        team.addKnowledge(MEMBER, Teams.emerald());
        team.addKnowledge(MEMBER, Teams.dye(3));
        team.setFullKnowledge(true, MEMBER);
        var savedId = team.getId();

        var loaded = Teams.roundTrip(manager).getTeam(savedId);

        assertEquals(savedId, loaded.getId());
        assertFalse(loaded.isSharingEmc());
        assertFalse(loaded.isSharingKnowledge());
        Teams.assertTeam(OWNER, loaded, MEMBER, OTHER);
        assertEquals(Teams.HUGE, loaded.getEmc(OWNER));
        assertEquals(BigInteger.valueOf(300), loaded.getEmc(MEMBER));
        assertEquals(BigInteger.ZERO, loaded.getEmc(OTHER));
        assertTrue(loaded.hasKnowledge(OWNER, Teams.diamond()));
        assertFalse(loaded.hasKnowledge(OWNER, Teams.emerald()));
        assertFalse(loaded.hasFullKnowledge(OWNER));
        assertEquals(2, loaded.getOwnKnowledge(MEMBER).size());
        assertTrue(loaded.hasKnowledge(MEMBER, Teams.dye(3)));
        assertTrue(loaded.hasFullKnowledge(MEMBER));
    }

    @Test
    void everyTeamComesBackFromTheSave() {
        teamWithMembers(OWNER, MEMBER);
        var second = soloTeam(OTHER);

        var loaded = Teams.roundTrip(manager);

        assertEquals(second.getId(), loaded.getTeam(second.getId()).getId());
        assertEquals(2, loaded.getTeams().size());
        assertFalse(loaded.getTeam(second.getId()).isMember(MEMBER));
    }

    @Test
    void anEmptySaveHoldsNoTeam() {
        var empty = new TeamManager("empty");

        var loaded = Teams.roundTrip(empty);

        assertNull(loaded.getTeamByMember(OWNER));
        assertEquals(0, loaded.getTeams().size());
    }

    @Test
    void aDamagedIdIsNotAccepted() {
        var tag = new NBTTagCompound();
        var list = new net.minecraft.nbt.NBTTagList();
        var entry = new NBTTagCompound();
        entry.setString("Id", "not an id");
        entry.setString("Owner", OWNER.toString());
        list.appendTag(entry);
        tag.setTag("Teams", list);

        assertThrows(IllegalArgumentException.class, () -> manager.readFromNBT(tag));
    }

    @Test
    void twoTeamsNeverShareAnId() {
        var one = soloTeam(OWNER);
        var two = soloTeam(MEMBER);

        assertNotEquals(one.getId(), two.getId());
        assertEquals(2, manager.getTeams().size());
    }

}
