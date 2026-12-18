/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.team;

import moze_intel.projecte.utils.ItemHelper;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The transmutation knowledge of a team, following the design of Team ProjectE: either one set of items shared by
 * every member, or one set per member while sharing is turned off.
 * <p>
 * ProjectE 1.12.2 tells items apart by item and damage only, so NBT is not part of the stored knowledge.
 */
public interface TeamKnowledge {

    /** Compares by item and damage, the same way ProjectE 1.12.2 compares learned items. */
    static boolean contains(List<ItemStack> knowledge, ItemStack stack) {
        for (var known : knowledge) {
            if (ItemHelper.basicAreStacksEqual(known, stack)) {
                return true;
            }
        }
        return false;
    }

    static List<ItemStack> copyOf(List<ItemStack> knowledge) {
        var copy = new ArrayList<ItemStack>(knowledge.size());
        for (var stack : knowledge) {
            copy.add(stack.copy());
        }
        return Collections.unmodifiableList(copy);
    }

    /** A one-item copy of the stack, the form knowledge is stored in. */
    static ItemStack asKnown(ItemStack stack) {
        var known = stack.copy();
        known.setCount(1);
        return known;
    }

    static List<ItemStack> readStacks(NBTTagList list) {
        var stacks = new ArrayList<ItemStack>();
        for (var i = 0; i < list.tagCount(); i++) {
            var stack = new ItemStack(list.getCompoundTagAt(i));
            if (!stack.isEmpty() && !contains(stacks, stack)) {
                stacks.add(asKnown(stack));
            }
        }
        return stacks;
    }

    static NBTTagList writeStacks(List<ItemStack> stacks) {
        var list = new NBTTagList();
        for (var stack : stacks) {
            list.appendTag(stack.writeToNBT(new NBTTagCompound()));
        }
        return list;
    }

    static TeamKnowledge load(NBTTagCompound tag) {
        TeamKnowledge data = Individual.TYPE.equals(tag.getString("Type")) ? new Individual() : new Shared();
        data.read(tag);
        return data;
    }

    boolean add(UUID player, ItemStack stack);

    boolean remove(UUID player, ItemStack stack);

    void clear(UUID player);

    /** A fresh unmodifiable list; editing it does not change the team. */
    List<ItemStack> get(UUID player);

    void setFullKnowledge(UUID player, boolean fullKnowledge);

    boolean hasFullKnowledge(UUID player);

    /** Forgets everything stored for a member that left the team; shared knowledge is left untouched. */
    void removeMember(UUID player);

    /** Converts the knowledge into the other mode, handing shared knowledge to its owner. */
    TeamKnowledge convert(UUID owner);

    void read(NBTTagCompound tag);

    NBTTagCompound write();

    final class Shared implements TeamKnowledge {

        static final String TYPE = "Shared";

        private final List<ItemStack> knowledge = new ArrayList<>();

        private boolean fullKnowledge;

        @Override
        public boolean add(UUID player, ItemStack stack) {
            if (contains(knowledge, stack)) {
                return false;
            }
            knowledge.add(asKnown(stack));
            return true;
        }

        @Override
        public boolean remove(UUID player, ItemStack stack) {
            return knowledge.removeIf(known -> ItemHelper.basicAreStacksEqual(known, stack));
        }

        @Override
        public void clear(UUID player) {
            knowledge.clear();
        }

        @Override
        public List<ItemStack> get(UUID player) {
            return copyOf(knowledge);
        }

        @Override
        public void setFullKnowledge(UUID player, boolean fullKnowledge) {
            this.fullKnowledge = fullKnowledge;
        }

        @Override
        public boolean hasFullKnowledge(UUID player) {
            return fullKnowledge;
        }

        @Override
        public void removeMember(UUID player) { }

        @Override
        public TeamKnowledge convert(UUID owner) {
            TeamKnowledge individual = new Individual();
            for (var stack : knowledge) {
                individual.add(owner, stack);
            }
            individual.setFullKnowledge(owner, fullKnowledge);
            return individual;
        }

        @Override
        public void read(NBTTagCompound tag) {
            knowledge.clear();
            knowledge.addAll(readStacks(tag.getTagList("Knowledge", Constants.NBT.TAG_COMPOUND)));
            fullKnowledge = tag.getBoolean("FullKnowledge");
        }

        @Override
        public NBTTagCompound write() {
            var tag = new NBTTagCompound();
            tag.setString("Type", TYPE);
            tag.setTag("Knowledge", writeStacks(knowledge));
            tag.setBoolean("FullKnowledge", fullKnowledge);
            return tag;
        }

    }

    final class Individual implements TeamKnowledge {

        static final String TYPE = "Individual";

        private final Map<UUID, List<ItemStack>> knowledge = new HashMap<>();
        private final Set<UUID> fullKnowledge = new HashSet<>();

        private List<ItemStack> listOf(UUID player) {
            return knowledge.computeIfAbsent(player, uuid -> new ArrayList<>());
        }

        @Override
        public boolean add(UUID player, ItemStack stack) {
            var list = listOf(player);
            if (contains(list, stack)) {
                return false;
            }
            list.add(asKnown(stack));
            return true;
        }

        @Override
        public boolean remove(UUID player, ItemStack stack) {
            var list = knowledge.get(player);
            return list != null && list.removeIf(known -> ItemHelper.basicAreStacksEqual(known, stack));
        }

        @Override
        public void clear(UUID player) {
            knowledge.remove(player);
        }

        @Override
        public List<ItemStack> get(UUID player) {
            var list = knowledge.get(player);
            return list != null ? copyOf(list) : Collections.emptyList();
        }

        @Override
        public void setFullKnowledge(UUID player, boolean isFull) {
            if (isFull) {
                fullKnowledge.add(player);
            } else {
                fullKnowledge.remove(player);
            }
        }

        @Override
        public boolean hasFullKnowledge(UUID player) {
            return fullKnowledge.contains(player);
        }

        @Override
        public void removeMember(UUID player) {
            knowledge.remove(player);
            fullKnowledge.remove(player);
        }

        @Override
        public TeamKnowledge convert(UUID owner) {
            TeamKnowledge shared = new Shared();
            for (var list : knowledge.values()) {
                for (var stack : list) {
                    shared.add(owner, stack);
                }
            }
            shared.setFullKnowledge(owner, !fullKnowledge.isEmpty());
            return shared;
        }

        @Override
        public void read(NBTTagCompound tag) {
            knowledge.clear();
            fullKnowledge.clear();
            NBTTagList players = tag.getTagList("Knowledge", Constants.NBT.TAG_COMPOUND);
            for (var i = 0; i < players.tagCount(); i++) {
                var entry = players.getCompoundTagAt(i);
                UUID player = UUID.fromString(entry.getString("Player"));
                var stacks = readStacks(entry.getTagList("Knowledge", Constants.NBT.TAG_COMPOUND));
                knowledge.put(player, new ArrayList<>(stacks));
                if (entry.getBoolean("FullKnowledge")) {
                    fullKnowledge.add(player);
                }
            }
        }

        @Override
        public NBTTagCompound write() {
            var tag = new NBTTagCompound();
            tag.setString("Type", TYPE);
            NBTTagList playersList = new NBTTagList();
            Map<UUID, NBTTagCompound> players = new HashMap<>();
            for (var player : fullKnowledge) {
                players.computeIfAbsent(player, uuid -> new NBTTagCompound()).setBoolean("FullKnowledge", true);
            }
            for (var entry : knowledge.entrySet()) {
                players.computeIfAbsent(entry.getKey(), uuid -> new NBTTagCompound())
                    .setTag("Knowledge", writeStacks(entry.getValue()));
            }
            for (var entry : players.entrySet()) {
                entry.getValue().setString("Player", entry.getKey().toString());
                playersList.appendTag(entry.getValue());
            }
            tag.setTag("Knowledge", playersList);
            return tag;
        }

    }

}
