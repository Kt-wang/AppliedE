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
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The EMC pool of a team, following the design of Team ProjectE: either one amount shared by every member, or one
 * amount per member while sharing is turned off.
 */
public interface TeamEmc {

    static TeamEmc load(NBTTagCompound tag) {
        TeamEmc data = Individual.TYPE.equals(tag.getString("Type")) ? new Individual() : new Shared();
        data.read(tag);
        return data;
    }

    /** Total EMC the given member may spend. */
    BigInteger get(UUID player);

    void set(BigInteger emc, UUID player);

    /** Forgets everything stored for a member that left the team; a shared pool is left untouched. */
    void removeMember(UUID player);

    /** Converts the pool into the other mode, handing a shared pool to its owner. */
    TeamEmc convert(UUID owner);

    void read(NBTTagCompound tag);

    NBTTagCompound write();

    final class Shared implements TeamEmc {

        static final String TYPE = "Shared";

        private BigInteger emc = BigInteger.ZERO;

        @Override
        public BigInteger get(UUID player) {
            return emc;
        }

        @Override
        public void set(BigInteger emc, UUID player) {
            this.emc = emc;
        }

        @Override
        public void removeMember(UUID player) { }

        @Override
        public TeamEmc convert(UUID owner) {
            TeamEmc individual = new Individual();
            individual.set(emc, owner);
            return individual;
        }

        @Override
        public void read(NBTTagCompound tag) {
            emc = new BigInteger(tag.getString("Emc"));
        }

        @Override
        public NBTTagCompound write() {
            var tag = new NBTTagCompound();
            tag.setString("Type", TYPE);
            tag.setString("Emc", emc.toString());
            return tag;
        }

    }

    final class Individual implements TeamEmc {

        static final String TYPE = "Individual";

        private final Map<UUID, BigInteger> emc = new HashMap<>();

        @Override
        public BigInteger get(UUID player) {
            return emc.getOrDefault(player, BigInteger.ZERO);
        }

        @Override
        public void set(BigInteger amount, UUID player) {
            emc.put(player, amount);
        }

        @Override
        public void removeMember(UUID player) {
            emc.remove(player);
        }

        @Override
        public TeamEmc convert(UUID owner) {
            TeamEmc shared = new Shared();
            shared.set(emc.values().stream().reduce(BigInteger.ZERO, BigInteger::add), owner);
            return shared;
        }

        @Override
        public void read(NBTTagCompound tag) {
            emc.clear();
            NBTTagList list = tag.getTagList("Emc", Constants.NBT.TAG_COMPOUND);
            for (var i = 0; i < list.tagCount(); i++) {
                var entry = list.getCompoundTagAt(i);
                emc.put(UUID.fromString(entry.getString("Player")), new BigInteger(entry.getString("Emc")));
            }
        }

        @Override
        public NBTTagCompound write() {
            var tag = new NBTTagCompound();
            tag.setString("Type", TYPE);
            NBTTagList list = new NBTTagList();
            emc.forEach((player, amount) -> {
                var entry = new NBTTagCompound();
                entry.setString("Player", player.toString());
                entry.setString("Emc", amount.toString());
                list.appendTag(entry);
            });
            tag.setTag("Emc", list);
            return tag;
        }

    }

}
