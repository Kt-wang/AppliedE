/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.team;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.event.ClickEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;

/**
 * What players can do with teams, following the behaviour of the Team ProjectE commands: inviting and joining,
 * leaving and kicking, handing over ownership and switching what the team shares.
 */
public final class Teams {

    /** Invitations that are still waiting for an answer, by the player who was invited. Cleared on server stop. */
    private static final Multimap<UUID, UUID> INVITATIONS = HashMultimap.create();

    private Teams() { }

    public static void clearInvitations() {
        INVITATIONS.clear();
    }

    /** The teams the player has been invited to. */
    public static Collection<UUID> invitationsOf(UUID player) {
        return INVITATIONS.get(player);
    }

    /** Whether the player is in a team with at least one other member. */
    public static boolean isInTeam(UUID player) {
        var team = TeamManager.teamOf(player);
        return team != null && team.getAll().size() > 1;
    }

    /**
     * Invites players to the team of the inviter, creating a team of his own if he has none. Players who are in the
     * team already are skipped.
     *
     * @return how many players were invited
     */
    public static int invite(EntityPlayerMP inviter, List<EntityPlayerMP> targets) {
        var manager = TeamManager.get();
        if (manager == null) {
            return 0;
        }

        var team = manager.getOrCreateTeam(inviter.getUniqueID());
        int invited = 0;
        for (var target : targets) {
            if (!team.isMember(target.getUniqueID())) {
                INVITATIONS.put(target.getUniqueID(), team.getId());
                sendInvitation(inviter, target, team);
                invited++;
            }
        }
        return invited;
    }

    private static void sendInvitation(EntityPlayerMP inviter, EntityPlayerMP target, Team team) {
        var message = new TextComponentTranslation("command.appliede.team.invitation", inviter.getDisplayName());
        message.setStyle(new Style().setBold(true));
        message.appendSibling(new TextComponentTranslation("command.appliede.team.invitation.accept").setStyle(
            new Style().setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,
                "/appliede team accept " + team.getId()
            ))));
        message.appendSibling(new TextComponentTranslation("command.appliede.team.invitation.decline").setStyle(
            new Style().setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,
                "/appliede team decline " + team.getId()
            ))));
        target.sendMessage(message);
    }

    /**
     * Moves the player into the team he was invited to and tells the team about it.
     *
     * @return the team joined, or {@code null} when the invitation or the team no longer exists
     */
    @Nullable
    public static Team accept(EntityPlayerMP player, UUID teamId) {
        var manager = TeamManager.get();
        if (manager == null || !INVITATIONS.remove(player.getUniqueID(), teamId)) {
            return null;
        }

        var team = manager.getTeam(teamId);
        if (team == null) {
            return null;
        }

        team.addMemberWithKnowledge(manager.getOrCreateTeam(player.getUniqueID()), player.getUniqueID());
        TeamKnowledgeProvider.syncTeam(team);
        for (UUID member : team.getAll()) {
            if (!member.equals(player.getUniqueID())) {
                notify(member, "command.appliede.team.joined_team", player.getDisplayName());
            }
        }
        return team;
    }

    /** Declines an invitation and tells the owner of the team. */
    public static boolean decline(EntityPlayerMP player, UUID teamId) {
        var manager = TeamManager.get();
        if (manager == null || !INVITATIONS.remove(player.getUniqueID(), teamId)) {
            return false;
        }

        var team = manager.getTeam(teamId);
        if (team != null) {
            notify(team.getOwner(), "command.appliede.team.invitation.declined_owner", player.getDisplayName());
        }
        return true;
    }

    /** Leaves the team; a team that is left by everyone is deleted. */
    public static boolean leave(EntityPlayerMP player) {
        return removeFrom(TeamManager.teamOf(player.getUniqueID()), player.getUniqueID());
    }

    /** Removes a player from his team; a team that is left by everyone is deleted. */
    public static boolean kick(UUID player) {
        return removeFrom(TeamManager.teamOf(player), player);
    }

    private static boolean removeFrom(@Nullable Team team, UUID player) {
        if (team == null) {
            return false;
        }

        team.removeMember(player);
        TeamKnowledgeProvider.syncTeam(team);
        notify(player, "command.appliede.team.left_team");
        return true;
    }

    /** Hands the team over to one of its members. */
    public static boolean transferOwnership(Team team, UUID newOwner) {
        if (!team.isMember(newOwner) || team.isOwner(newOwner)) {
            return false;
        }

        team.transferOwner(newOwner);
        TeamKnowledgeProvider.syncTeam(team);
        for (UUID member : team.getAll()) {
            notify(member, "command.appliede.team.transfer_ownership.success", nameOf(newOwner));
        }
        return true;
    }

    /** Turns sharing of EMC or of knowledge on or off. */
    public static void setSharing(Team team, boolean emc, boolean share) {
        if (emc) {
            team.setSharingEmc(share);
        } else {
            team.setSharingKnowledge(share);
        }
        TeamKnowledgeProvider.syncTeam(team);
    }

    /**
     * Disbands a team, which leaves its members without a team until each one gets a team of his own again.
     * A team of one is refused: it holds nothing but that player's own EMC and knowledge, so disbanding it would
     * throw his progress away.
     */
    public static boolean disband(UUID teamId) {
        var manager = TeamManager.get();
        var team = manager != null ? manager.getTeam(teamId) : null;
        if (team == null || team.getAll().size() <= 1) {
            return false;
        }

        for (UUID member : team.getAll()) {
            notify(member, "command.appliede.team.admin.disband.notify");
        }
        manager.removeTeam(teamId);
        return true;
    }

    private static void notify(UUID player, String key, Object... args) {
        var server = FMLCommonHandler.instance().getMinecraftServerInstance();
        var online = server != null ? server.getPlayerList().getPlayerByUUID(player) : null;
        if (online != null) {
            online.sendMessage(new TextComponentTranslation(key, args));
        }
    }

    /** The last name the server knows for the player, or his id when there is none. */
    public static String nameOf(UUID player) {
        var server = FMLCommonHandler.instance().getMinecraftServerInstance();
        var profile = server != null ? server.getPlayerProfileCache().getProfileByUUID(player) : null;
        return profile != null ? profile.getName() : player.toString();
    }

}
