/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.me.service;

import ae2.api.config.Actionable;
import ae2.api.networking.security.IActionSource;
import ae2.api.stacks.AEItemKey;
import ae2.api.stacks.AEKey;
import ae2.api.stacks.KeyCounter;
import ae2.api.storage.MEStorageChangeListener;
import ae2.api.storage.MEStorageMonitor;
import com.kleinblue.appliede.AppliedE;

import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;

import java.util.ArrayList;
import java.util.List;

/**
 * A read/write view of ProjectE knowledge presented as an AE item storage. The storage reports the network EMC only;
 * learned items are exposed by the crafting service as craftable entries, and extracting one buys it with EMC.
 */
public final class EMCItemView implements MEStorageMonitor {

    private static final ITextComponent DESCRIPTION = new TextComponentTranslation("item." + AppliedE.MOD_ID +
            ".transmutation_terminal.name"
    );

    private final KnowledgeService service;
    private final List<ListenerRegistration> listeners = new ArrayList<>();

    public EMCItemView(KnowledgeService service) {
        this.service = service;
        service.addView(this);
    }

    void refreshList() {
        notifyChange(null, 0, true);
    }

    @Override
    public void getAvailableStacks(KeyCounter out) {
        // Report the network EMC only. Learned items are listed by the crafting service as craftable entries, so the
        // terminal never invents an "EMC could buy this many" stock amount for them.
        service.getStorage().getAvailableStacks(out);
    }

    @Override
    public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
        if (amount <= 0) {
            return 0;
        }

        // EMC never matches the item path below, but a crafting CPU still has to be able to dump EMC output back into
        // the grid through whichever storage view the terminal exposed.
        if (what instanceof com.kleinblue.appliede.me.key.EMCKey) {
            return service.getStorage().insert(what, amount, mode, source);
        }

        if (!(what instanceof AEItemKey item)) {
            return 0;
        }

        var inserted = service.getStorage().insertItem(item, amount, mode, source, true);

        if (mode == Actionable.MODULATE && inserted > 0) {
            notifyChange(what, inserted, true);
        }

        return inserted;
    }

    @Override
    public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
        if (amount <= 0) {
            return 0;
        }

        if (what instanceof com.kleinblue.appliede.me.key.EMCKey) {
            return service.getStorage().extract(what, amount, mode, source);
        }

        if (!(what instanceof AEItemKey item)) {
            return 0;
        }

        var extracted = service.getStorage().extractItem(item, amount, mode, source);

        if (mode == Actionable.MODULATE && extracted > 0) {
            notifyChange(what, -extracted, true);
        }

        return extracted;
    }

    private void notifyChange(AEKey what, long delta, boolean listUpdate) {
        for (var registration : new ArrayList<>(listeners)) {
            if (!registration.listener.isValid(registration.token)) {
                listeners.remove(registration);
                continue;
            }

            if (listUpdate) {
                registration.listener.onListUpdate();
            } else {
                registration.listener.onStackChange(what, delta);
            }
        }
    }

    @Override
    public void addListener(MEStorageChangeListener listener, Object verificationToken) {
        listeners.add(new ListenerRegistration(listener, verificationToken));
    }

    @Override
    public void removeListener(MEStorageChangeListener listener) {
        listeners.removeIf(registration -> registration.listener == listener);
    }

    @Override
    public ITextComponent getDescription() {
        return DESCRIPTION;
    }

    private record ListenerRegistration(MEStorageChangeListener listener, Object token) { }

}
