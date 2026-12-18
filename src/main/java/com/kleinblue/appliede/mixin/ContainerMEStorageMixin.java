/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.mixin;

import ae2.api.stacks.AEItemKey;
import ae2.container.me.common.ContainerMEStorage;
import ae2.container.me.common.IncrementalUpdateHelper;
import com.kleinblue.appliede.me.service.KnowledgeService;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Pushes the items the grid's players have learned into every ME terminal's inventory update, so they show up in the
 * terminal's list even though the network stores none of them. AE2 sends zero-amount entries as-is, which is exactly
 * what makes them appear as "craftable" rows, and a shift-click on such a row is served by the EMC storage.
 * <p>
 * Upstream does the same with a mixin on {@code MEStorageMenu.broadcastChanges} for every terminal that shows
 * craftables; the 1.12.2 container always shows craftables and keeps the incremental update helper private, so the
 * change has to be injected at the same place.
 */
@Mixin(ContainerMEStorage.class)
public abstract class ContainerMEStorageMixin {

    @Unique private final Set<AEItemKey> appliede$known = new HashSet<>();

    @Shadow @Final private IncrementalUpdateHelper updateHelper;

    /**
     * Every item the grid's players have learned, or nothing while the terminal is not attached to an active grid.
     */
    @Unique
    private Set<AEItemKey> appliede$getKnownItems() {
        var node = ((ContainerMEStorage) (Object) this).getGridNode();

        if (node == null || !node.isActive()) {
            return Collections.emptySet();
        }

        var knowledge = node.grid().getService(KnowledgeService.class);
        return knowledge != null ? knowledge.getKnownItems() : Collections.emptySet();
    }

    @Inject(method = "broadcastChanges",
        at = @At(value = "INVOKE", target = "Lae2/container/me/common/IncrementalUpdateHelper;hasChanges()Z")
    )
    private void appliede$pushKnownItems(CallbackInfo ci) {
        var known = appliede$getKnownItems();

        // A full update rebuilds the list from the network contents only, so the known items have to survive until
        // the next incremental pass; leaving the previous set untouched does exactly that.
        if (this.updateHelper.isFullUpdate()) {
            for (var key : known) {
                this.updateHelper.addChange(key);
            }

            return;
        }

        for (var key : known) {
            if (!this.appliede$known.contains(key)) {
                this.updateHelper.addChange(key);
            }
        }

        for (var key : this.appliede$known) {
            if (!known.contains(key)) {
                this.updateHelper.addChange(key);
            }
        }

        this.appliede$known.clear();
        this.appliede$known.addAll(known);
    }

}
