/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.team;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * One team and everything its members share, laid out the way Team ProjectE lays out a team: an owner, the other
 * members, and an EMC pool and a knowledge set that are either shared by everyone or kept per member.
 * <p>
 * All access happens on the server thread.
 */
public final class Team {

    private static final String TAG_ID = "Id";
    private static final String TAG_OWNER = "Owner";
    private static final String TAG_MEMBERS = "Members";
    private static final String TAG_MEMBER = "Member";
    private static final String TAG_EMC = "Emc";
    private static final String TAG_KNOWLEDGE = "Knowledge";

    private final UUID id;
    private final TeamManager manager;
    private final List<UUID> members = new ArrayList<>();

    private UUID owner;

    private TeamEmc emc = new TeamEmc.Shared();
    private TeamKnowledge knowledge = new TeamKnowledge.Shared();

    Team(UUID id, UUID owner, TeamManager manager) {
        this.id = id;
        this.owner = owner;
        this.manager = manager;
    }

    Team(NBTTagCompound tag, TeamManager manager) {
        this.id = UUID.fromString(tag.getString(TAG_ID));
        this.owner = UUID.fromString(tag.getString(TAG_OWNER));
        this.manager = manager;

        NBTTagList list = tag.getTagList(TAG_MEMBERS, Constants.NBT.TAG_COMPOUND);
        for (var i = 0; i < list.tagCount(); i++) {
            members.add(UUID.fromString(list.getCompoundTagAt(i).getString(TAG_MEMBER)));
        }

        emc = TeamEmc.load(tag.getCompoundTag(TAG_EMC));
        knowledge = TeamKnowledge.load(tag.getCompoundTag(TAG_KNOWLEDGE));
    }

    public UUID getId() {
        return id;
    }

    public UUID getOwner() {
        return owner;
    }

    /** The members other than the owner. */
    public List<UUID> getMembers() {
        return new ArrayList<>(members);
    }

    /** The owner followed by the other members. */
    public List<UUID> getAll() {
        var all = new ArrayList<UUID>(members.size() + 1);
        all.add(owner);
        all.addAll(members);
        return all;
    }

    public boolean isOwner(UUID player) {
        return owner.equals(player);
    }

    public boolean isMember(UUID player) {
        return owner.equals(player) || members.contains(player);
    }

    public boolean isSharingEmc() {
        return emc instanceof TeamEmc.Shared;
    }

    public boolean isSharingKnowledge() {
        return knowledge instanceof TeamKnowledge.Shared;
    }

    public BigInteger getEmc(UUID player) {
        return emc.get(player);
    }

    public void setEmc(BigInteger value, UUID player) {
        if (value.signum() < 0) {
            value = BigInteger.ZERO;
        }
        manager.markDirty();
        emc.set(value, player);
        TeamSync.markDirty(this);
    }

    public boolean hasKnowledge(UUID player, net.minecraft.item.ItemStack stack) {
        return knowledge.hasFullKnowledge(player) || TeamKnowledge.contains(knowledge.get(player), stack);
    }

    public boolean addKnowledge(UUID player, net.minecraft.item.ItemStack stack) {
        if (knowledge.add(player, stack)) {
            manager.markDirty();
            TeamSync.markDirty(this);
            return true;
        }
        return false;
    }

    public boolean removeKnowledge(UUID player, net.minecraft.item.ItemStack stack) {
        if (knowledge.remove(player, stack)) {
            manager.markDirty();
            TeamSync.markDirty(this);
            return true;
        }
        return false;
    }

    public void clearKnowledge(UUID player) {
        manager.markDirty();
        knowledge.clear(player);
        TeamSync.markDirty(this);
    }

    public boolean hasFullKnowledge(UUID player) {
        return knowledge.hasFullKnowledge(player);
    }

    public void setFullKnowledge(boolean fullKnowledge, UUID player) {
        manager.markDirty();
        knowledge.setFullKnowledge(player, fullKnowledge);
        TeamSync.markDirty(this);
    }

    /** Turns EMC sharing on or off; only the owner is allowed to do this. */
    public void setSharingEmc(boolean share) {
        if (isSharingEmc() == share) {
            return;
        }
        manager.markDirty();
        emc = emc.convert(owner);
    }

    /** Turns knowledge sharing on or off; only the owner is allowed to do this. */
    public void setSharingKnowledge(boolean share) {
        if (isSharingKnowledge() == share) {
            return;
        }
        manager.markDirty();
        knowledge = knowledge.convert(owner);
    }

    public void addMember(UUID player) {
        manager.markDirty();
        manager.invalidate(player);
        members.add(player);
    }

    /**
     * Removes a member. In a team that does not share, the EMC and knowledge kept for this member are dropped with
     * him. When the owner leaves, a random remaining member becomes the owner; a team without any member is deleted.
     *
     * @return whether the team still exists
     */
    public boolean removeMember(UUID player) {
        manager.markDirty();
        manager.invalidate(player);
        knowledge.removeMember(player);
        emc.removeMember(player);

        if (owner.equals(player)) {
            if (members.isEmpty()) {
                manager.removeTeam(id);
                return false;
            }
            UUID newOwner = members.get(ThreadLocalRandom.current().nextInt(members.size()));
            owner = newOwner;
            members.remove(newOwner);
        } else {
            members.remove(player);
        }
        return true;
    }

    /**
     * Moves a player from the team he is in right now into this one, bringing along what is his own: everything from
     * a team he owned, and the amounts kept per member when his team did not share them.
     */
    public void addMemberWithKnowledge(Team original, UUID player) {
        manager.markDirty();
        addMember(player);

        if (original.isOwner(player)) {
            setEmc(getEmc(player).add(original.getEmc(player)), player);
            original.setEmc(BigInteger.ZERO, player);
            carryFullKnowledge(original, player);
            original.getOwnKnowledge(player).forEach(stack -> addKnowledge(player, stack));
            original.clearKnowledge(player);
        } else {
            if (!original.isSharingEmc()) {
                setEmc(getEmc(player).add(original.getEmc(player)), player);
                original.setEmc(BigInteger.ZERO, player);
            }
            if (!original.isSharingKnowledge()) {
                carryFullKnowledge(original, player);
                original.getOwnKnowledge(player).forEach(stack -> addKnowledge(player, stack));
                original.clearKnowledge(player);
            }
        }

        original.removeMember(player);
    }

    private void carryFullKnowledge(Team original, UUID player) {
        if (original.hasFullKnowledge(player)) {
            setFullKnowledge(true, player);
            original.setFullKnowledge(false, player);
        }
    }

    /** What the given member knows, regardless of whether the team shares its knowledge. */
    List<net.minecraft.item.ItemStack> getOwnKnowledge(UUID player) {
        return knowledge.get(player);
    }

    /** Transfers ownership to a member of this team. */
    public void transferOwner(UUID newOwner) {
        if (owner.equals(newOwner) || !members.contains(newOwner)) {
            return;
        }
        manager.markDirty();
        members.add(owner);
        owner = newOwner;
        members.remove(newOwner);
    }

    NBTTagCompound write() {
        var tag = new NBTTagCompound();
        tag.setString(TAG_ID, id.toString());
        tag.setString(TAG_OWNER, owner.toString());

        var list = new NBTTagList();
        for (var member : members) {
            var entry = new NBTTagCompound();
            entry.setString(TAG_MEMBER, member.toString());
            list.appendTag(entry);
        }
        tag.setTag(TAG_MEMBERS, list);

        tag.setTag(TAG_EMC, emc.write());
        tag.setTag(TAG_KNOWLEDGE, knowledge.write());
        return tag;
    }

}
