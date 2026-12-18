/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.container;

import ae2.api.config.Actionable;
import ae2.api.inventories.InternalInventory;
import ae2.api.networking.security.IActionSource;
import ae2.api.stacks.AEItemKey;
import ae2.container.GuiIds;
import ae2.container.SlotSemantic;
import ae2.container.SlotSemantics;
import ae2.container.guisync.GuiSync;
import ae2.container.me.common.ContainerMEStorage;
import ae2.container.slot.FakeSlot;
import ae2.helpers.InventoryAction;
import com.kleinblue.appliede.me.misc.TransmutationTerminalHost;
import com.kleinblue.appliede.me.service.KnowledgeService;
import moze_intel.projecte.api.capabilities.IKnowledgeProvider;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

/**
 * Full ME storage terminal container whose item list is backed by ProjectE knowledge, plus the two
 * "drop an item here" slots of the original mod: one transmutes into network EMC, one forgets the item.
 */
public class ContainerTransmutationTerminal extends ContainerMEStorage {

    public static final SlotSemantic TRANSMUTE = SlotSemantics.register("APPLIEDE_TRANSMUTE", false);

    public static final SlotSemantic UNLEARN = SlotSemantics.register("APPLIEDE_UNLEARN", false);

    private static final String ACTION_SET_SHIFT = "setShiftDestination";
    private static final String ACTION_HIDE_LEARNED = "hideLearnedText";
    private static final String ACTION_HIDE_UNLEARNED = "hideUnlearnedText";
    private static final String ACTION_LEARN_ALL = "learnAllItems";

    private static final int LABEL_TICKS = 300;

    private final TransmutationTerminalHost host;

    private final Slot transmuteSlot = new FakeSlot(InternalInventory.empty(), 0, 0, 0);
    private final Slot unlearnSlot = new FakeSlot(InternalInventory.empty(), 0, 0, 0);

    @GuiSync(200) public boolean shiftToTransmute;

    @GuiSync(201) public int learnedLabelTicks;

    @GuiSync(202) public int unlearnedLabelTicks;

    public ContainerTransmutationTerminal(InventoryPlayer playerInventory, TransmutationTerminalHost host) {
        super(GuiIds.GuiKey.ME_STORAGE_TERMINAL, playerInventory, host);
        this.host = host;
        registerClientAction(ACTION_SET_SHIFT, Boolean.class, host::setShiftToTransmute);
        registerClientAction(ACTION_HIDE_LEARNED, () -> learnedLabelTicks--);
        registerClientAction(ACTION_HIDE_UNLEARNED, () -> unlearnedLabelTicks--);
        registerClientAction(ACTION_LEARN_ALL, this::learnAll);
        addSlot(transmuteSlot, TRANSMUTE);
        addSlot(unlearnSlot, UNLEARN);
    }

    public TransmutationTerminalHost getHost() {
        return host;
    }

    @Override
    public void doAction(EntityPlayerMP player, InventoryAction action, int slot, long id) {
        super.doAction(player, action, slot, id);

        if (slot < 0 || slot >= inventorySlots.size()) {
            return;
        }

        Slot target = getSlot(slot);

        if (target == transmuteSlot && !getCarried().isEmpty()) {
            ItemStack carried = getCarried();
            int transmuted = transmuteItem(carried, action == InventoryAction.SPLIT_OR_PLACE_SINGLE, player);

            if (transmuted > 0) {
                ItemStack reduced = carried.copy();
                reduced.setCount(reduced.getCount() - transmuted);
                setCarried(reduced.getCount() <= 0 ? ItemStack.EMPTY : reduced);
            }
        }

        if (target == unlearnSlot && !getCarried().isEmpty()) {
            unlearnItem(getCarried(), player);
        }
    }

    /**
     * Feeds an item into the network, learning it on the way if the player did not know it yet.
     */
    private int transmuteItem(ItemStack stack, boolean singleItem, EntityPlayer player) {
        if (stack.isEmpty() || !(player instanceof EntityPlayerMP)) {
            return 0;
        }

        KnowledgeService knowledge = resolveKnowledge();

        if (knowledge == null || !knowledge.isTrackingPlayer(player.getUniqueID())) {
            return 0;
        }

        IKnowledgeProvider provider = knowledge.getProvider(player.getUniqueID());
        int knownBefore = provider == null ? 0 : provider.getKnowledge().size();

        long inserted = knowledge.getStorage()
            .insertItem(AEItemKey.of(stack), singleItem ? 1 : stack.getCount(), Actionable.MODULATE,
                IActionSource.ofPlayer(player), true
            );

        if (inserted > 0) {
            int knownAfter = provider == null ? 0 : provider.getKnowledge().size();

            if (knownAfter > knownBefore) {
                showLearned();
            }
        }

        return (int) inserted;
    }

    /**
     * Forgets an item the player already knows, the counterpart of the transmute slot.
     */
    private void unlearnItem(ItemStack stack, EntityPlayer player) {
        if (stack.isEmpty() || !(player instanceof EntityPlayerMP)) {
            return;
        }

        KnowledgeService knowledge = resolveKnowledge();

        if (knowledge == null || !knowledge.isTrackingPlayer(player.getUniqueID())) {
            return;
        }

        IKnowledgeProvider provider = knowledge.getProvider(player.getUniqueID());

        if (provider == null || !provider.hasKnowledge(stack)) {
            return;
        }

        provider.removeKnowledge(stack);
        provider.sync((EntityPlayerMP) player);
        learnedLabelTicks = 0;
        unlearnedLabelTicks = LABEL_TICKS;
        broadcastChanges();
    }

    private void learnAll() {
        var node = host.getActionableNode();

        if (node == null || node.grid() == null) {
            return;
        }

        KnowledgeService knowledge = node.grid().getService(KnowledgeService.class);

        if (knowledge == null) {
            return;
        }

        for (var provider : knowledge.getProviders()) {
            provider.setFullKnowledge(true);
        }

        knowledge.onServerStartTick();

        for (var player : net.minecraftforge
            .fml
            .common
            .FMLCommonHandler
            .instance()
            .getMinecraftServerInstance()
            .getPlayerList()
            .getPlayers()) {
            if (knowledge.isTrackingPlayer(player.getUniqueID())) {
                knowledge.getProvider(player.getUniqueID()).sync(player);
            }
        }

        learnedLabelTicks = LABEL_TICKS;
        unlearnedLabelTicks = 0;
        broadcastChanges();
    }

    private KnowledgeService resolveKnowledge() {
        var node = host.getActionableNode();

        if (node == null || node.grid() == null) {
            return null;
        }

        return node.grid().getService(KnowledgeService.class);
    }

    public void setShiftToTransmute(boolean transmute) {
        if (isClientSide()) {
            sendClientAction(ACTION_SET_SHIFT, transmute);
            return;
        }

        shiftToTransmute = transmute;
    }

    public void requestLearnAll() {
        if (isClientSide()) {
            sendClientAction(ACTION_LEARN_ALL);
        }
    }

    public void decrementLearnedTicks() {
        if (isClientSide()) {
            sendClientAction(ACTION_HIDE_LEARNED);
        }
    }

    public void decrementUnlearnedTicks() {
        if (isClientSide()) {
            sendClientAction(ACTION_HIDE_UNLEARNED);
        }
    }

    public void showLearned() {
        learnedLabelTicks = LABEL_TICKS;
        unlearnedLabelTicks = 0;
        broadcastChanges();
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer player, int index) {
        if (shiftToTransmute && index >= 0 && index < inventorySlots.size()) {
            Slot slot = getSlot(index);

            // Only items that physically sit in the player's inventory may be fed into the network.
            if (slot.inventory instanceof InventoryPlayer) {
                ItemStack stack = slot.getStack();

                if (!stack.isEmpty()) {
                    int transmuted = transmuteItem(stack, false, player);

                    if (transmuted > 0) {
                        ItemStack remaining = stack.copy();
                        remaining.setCount(remaining.getCount() - transmuted);
                        slot.putStack(remaining.getCount() <= 0 ? ItemStack.EMPTY : remaining);
                    }
                }

                return ItemStack.EMPTY;
            }
        }

        return super.transferStackInSlot(player, index);
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();

        if (!isClientSide()) {
            shiftToTransmute = host.getShiftToTransmute();
        }
    }

}
