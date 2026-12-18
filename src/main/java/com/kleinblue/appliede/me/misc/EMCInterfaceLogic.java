/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.me.misc;

import ae2.api.config.Actionable;
import ae2.api.networking.GridFlags;
import ae2.api.networking.IGridNode;
import ae2.api.networking.IManagedGridNode;
import ae2.api.networking.security.IActionHost;
import ae2.api.networking.security.IActionSource;
import ae2.api.networking.ticking.IGridTickable;
import ae2.api.networking.ticking.TickRateModulation;
import ae2.api.networking.ticking.TickingRequest;
import ae2.api.stacks.AEItemKey;
import ae2.api.stacks.AEKey;
import ae2.api.stacks.AEKeyType;
import ae2.api.stacks.GenericStack;
import ae2.api.storage.MEStorage;
import ae2.api.upgrades.IUpgradeInventory;
import ae2.api.upgrades.IUpgradeableObject;
import ae2.api.upgrades.UpgradeInventories;
import ae2.core.AEConfig;
import ae2.util.ConfigInventory;
import ae2.util.Platform;
import com.kleinblue.appliede.AppliedE;
import com.kleinblue.appliede.me.service.EMCStorage;
import com.kleinblue.appliede.me.service.KnowledgeService;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;

import java.util.List;
import javax.annotation.Nullable;

/**
 * Shared logic for the block and cable forms of the ME Transmutation Interface: it keeps a config of requested item
 * stacks, moves matching items in and out of the network, and converts them into EMC (or back) through ProjectE.
 */
public class EMCInterfaceLogic implements IActionHost, IGridTickable, IUpgradeableObject {

    private static final int SLOTS_PER_PAGE = 18;

    private final EMCInterfaceLogicHost host;
    private final IManagedGridNode mainNode;

    private final ConfigInventory config;
    private final ConfigInventory storage;
    private final IUpgradeInventory upgrades;

    private final MEStorage localInvHandler;
    private final GenericStack[] plannedWork;
    private final IActionSource source = IActionSource.ofMachine(this);

    @Nullable private WrappedEMCStorage emcStorage;

    private boolean hasConfig;

    public EMCInterfaceLogic(IManagedGridNode node, EMCInterfaceLogicHost host, Item machineItem) {
        this(node, host, machineItem, SLOTS_PER_PAGE);
    }

    public EMCInterfaceLogic(IManagedGridNode node, EMCInterfaceLogicHost host, Item machineItem, int slots) {
        this.host = host;
        this.mainNode = node.setFlags(GridFlags.REQUIRE_CHANNEL)
            .addService(IGridTickable.class, this)
            .setIdlePowerUsage(10);

        this.config = ConfigInventory.configStacks(slots)
            .slotFilter(what -> what instanceof AEItemKey)
            .allowOverstacking(true)
            .changeListener(this::onConfigRowChanged)
            .build();
        this.storage = ConfigInventory.storage(slots)
            .slotFilter(this::storageFilter)
            .allowOverstacking(true)
            .changeListener(this::onStorageChanged)
            .build();
        this.upgrades = UpgradeInventories.forMachine(machineItem, 1, host::saveChanges);

        this.localInvHandler = new DelegatingEMCInventory();
        this.plannedWork = new GenericStack[slots];

        this.config.useRegisteredCapacities();
        this.storage.useRegisteredCapacities();

        // GenericSlotCapacities is filled by AE2 at startup; pin the documented interface capacity so both the config
        // and the storage slots reject amounts they could never hold instead of silently accepting them.
        var slotCapacity = AEConfig.instance().getInterfaceItemSlotCapacity();

        this.config.setCapacity(AEKeyType.items(), slotCapacity);
        this.storage.setCapacity(AEKeyType.items(), slotCapacity);
    }

    public ConfigInventory getConfig() {
        return this.config;
    }

    public ConfigInventory getStorage() {
        return this.storage;
    }

    public MEStorage getInventory() {
        return this.hasConfig ? this.localInvHandler : this.emcStorage;
    }

    @Override
    public IUpgradeInventory getUpgrades() {
        return this.upgrades;
    }

    private boolean storageFilter(AEKey what) {
        if (!(what instanceof AEItemKey item)) {
            return false;
        }

        var grid = this.mainNode.getGrid();

        if (grid == null) {
            return true;
        }

        var knowledge = grid.getService(KnowledgeService.class);
        if (knowledge == null) {
            return true;
        }

        // With a learning card the buffer also accepts items that are not known yet but do have an EMC value.
        return knowledge.getKnownItems().contains(item) ||
            (this.isUpgradedWith(AppliedE.learningCard) &&
                moze_intel.projecte.api.ProjectEAPI.getEMCProxy().hasValue(item.getReadOnlyStack()));
    }

    public void readFromNBT(NBTTagCompound tag) {
        this.config.readFromChildTag(tag, "config");
        this.storage.readFromChildTag(tag, "storage");
        this.upgrades.readFromNBT(tag, "upgrades");
        this.readConfig();
    }

    public void writeToNBT(NBTTagCompound tag) {
        this.config.writeToChildTag(tag, "config");
        this.storage.writeToChildTag(tag, "storage");
        this.upgrades.writeToNBT(tag, "upgrades");
    }

    @Nullable
    @Override
    public IGridNode getActionableNode() {
        return this.mainNode.getNode();
    }

    @Override
    public TickingRequest getTickingRequest(IGridNode node) {
        return new TickingRequest(5, 120, !this.hasWorkToDo());
    }

    @Override
    public TickRateModulation tickingRequest(IGridNode node, int ticksSinceLastCall) {
        if (!this.mainNode.isActive()) {
            return TickRateModulation.SLEEP;
        }

        var couldDoWork = false;

        for (var i = 0; i < this.plannedWork.length; i++) {
            var work = this.plannedWork[i];

            if (work != null) {
                couldDoWork = this.tryUsePlan(i, work.what(), work.amount()) || couldDoWork;

                if (couldDoWork) {
                    this.updatePlan(i);
                }
            }
        }

        return this.hasWorkToDo()
            ? couldDoWork ? TickRateModulation.URGENT : TickRateModulation.SLOWER
            : TickRateModulation.SLEEP;
    }

    private boolean hasWorkToDo() {
        for (var requiredWork : this.plannedWork) {
            if (requiredWork != null) {
                return true;
            }
        }

        return false;
    }

    private void updatePlan() {
        var hadWork = this.hasWorkToDo();

        for (var i = 0; i < this.config.size(); i++) {
            this.updatePlan(i);
        }

        var hasWork = this.hasWorkToDo();

        if (hadWork != hasWork) {
            this.mainNode.ifPresent((grid, node) -> {
                if (hasWork) {
                    grid.getTickManager().alertDevice(node);
                } else {
                    grid.getTickManager().sleepDevice(node);
                }
            });
        }
    }

    private void updatePlan(int slot) {
        var req = this.config.getStack(slot);
        var stored = this.storage.getStack(slot);

        if (req == null && stored != null) {
            this.plannedWork[slot] = new GenericStack(stored.what(), -stored.amount());
        } else if (req != null) {
            if (stored == null) {
                this.plannedWork[slot] = req;
            } else if (req.what().equals(stored.what())) {
                this.plannedWork[slot] = req.amount() != stored.amount()
                    ? new GenericStack(req.what(), req.amount() - stored.amount())
                    : null;
            } else {
                this.plannedWork[slot] = new GenericStack(stored.what(), -stored.amount());
            }
        } else {
            this.plannedWork[slot] = null;
        }
    }

    private boolean tryUsePlan(int slot, AEKey what, long amount) {
        if (!(what instanceof AEItemKey item)) {
            return false;
        }

        var grid = this.mainNode.getGrid();

        if (grid == null) {
            return false;
        }

        var knowledge = grid.getService(KnowledgeService.class);

        if (knowledge == null) {
            return false;
        }

        if (amount < 0) {
            var toDeposit = -amount;
            var inSlot = this.storage.getStack(slot);

            if (inSlot == null || !what.equals(inSlot.what()) || inSlot.amount() < toDeposit) {
                return true;
            }

            var depositedItems = knowledge.getStorage()
                .insertItem(item, toDeposit, Actionable.MODULATE, this.source,
                    this.isUpgradedWith(AppliedE.learningCard)
                );

            if (depositedItems > 0) {
                this.storage.extract(slot, what, depositedItems, Actionable.MODULATE);
                return true;
            }
        }

        if (amount > 0) {
            return this.storage.insert(slot, what, amount, Actionable.SIMULATE) != amount ||
                this.acquireFromNetwork(knowledge, slot, what, amount);
        }

        return false;
    }

    private boolean acquireFromNetwork(KnowledgeService knowledge, int slot, AEKey what, long amount) {
        if (!(what instanceof AEItemKey item)) {
            return false;
        }

        var acquiredItems = knowledge.getStorage().extractItem(item, amount, Actionable.MODULATE, this.source);

        if (acquiredItems > 0) {
            var inserted = this.storage.insert(slot, what, acquiredItems, Actionable.MODULATE);

            if (inserted < acquiredItems) {
                AppliedE.LOGGER.warn("EMC Interface voided {}x{}", acquiredItems - inserted, what);
            }

            return true;
        }

        return false;
    }

    private void readConfig() {
        this.hasConfig = !this.config.isEmpty();
        this.updatePlan();
        this.notifyNeighbours();
    }

    private void onConfigRowChanged() {
        this.host.saveChanges();
        this.readConfig();
    }

    private void onStorageChanged() {
        this.host.saveChanges();
        this.updatePlan();
    }

    public void notifyNeighbours() {
        this.mainNode.ifPresent((grid, node) -> {
            if (node.isActive()) {
                grid.getTickManager().wakeDevice(node);
            }
        });

        var tile = this.host.getHostTile();

        if (tile != null && tile.getWorld() != null) {
            Platform.notifyBlocksOfNeighbors(tile.getWorld(), tile.getPos());
        }
    }

    public void gridChanged() {
        var grid = this.mainNode.getGrid();
        var knowledge = grid != null ? grid.getService(KnowledgeService.class) : null;
        this.emcStorage = knowledge != null ? new WrappedEMCStorage(knowledge.getStorage()) : null;
        this.notifyNeighbours();
    }

    public void addDrops(List<ItemStack> drops) {
        var tile = this.host.getHostTile();

        for (var i = 0; i < this.storage.size(); i++) {
            var stack = this.storage.getStack(i);

            if (stack != null && tile != null) {
                stack.what().addDrops(stack.amount(), drops, tile.getWorld(), tile.getPos());
            }
        }

        for (var stack : this.upgrades) {
            if (!stack.isEmpty()) {
                drops.add(stack);
            }
        }
    }

    public void clearContent() {
        this.storage.clear();
        this.upgrades.clear();
    }

    private final class WrappedEMCStorage implements MEStorage {

        private final EMCStorage storage;

        private WrappedEMCStorage(EMCStorage storage) {
            this.storage = storage;
        }

        @Override
        public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
            return what instanceof AEItemKey item && mainNode.isActive()
                ? storage.insertItem(item, amount, mode, source, isUpgradedWith(AppliedE.learningCard))
                : 0;
        }

        @Override
        public ITextComponent getDescription() {
            return new TextComponentTranslation("item." + AppliedE.MOD_ID + ".cable_emc_interface.name");
        }

    }

    private final class DelegatingEMCInventory implements MEStorage {

        @Override
        public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
            return storage.insert(what, amount, mode, source);
        }

        @Override
        public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
            return storage.extract(what, amount, mode, source);
        }

        @Override
        public void getAvailableStacks(ae2.api.stacks.KeyCounter out) {
            storage.getAvailableStacks(out);
        }

        @Override
        public ITextComponent getDescription() {
            return new TextComponentTranslation("item." + AppliedE.MOD_ID + ".cable_emc_interface.name");
        }

    }

}
