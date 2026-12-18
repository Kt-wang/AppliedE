/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.me.service;

import ae2.api.config.Actionable;
import ae2.api.config.PowerMultiplier;
import ae2.api.networking.energy.IEnergyService;
import ae2.api.networking.security.IActionHost;
import ae2.api.networking.security.IActionSource;
import ae2.api.stacks.AEItemKey;
import ae2.api.stacks.AEKey;
import ae2.api.stacks.KeyCounter;
import ae2.api.storage.MEStorage;
import ae2.api.storage.MEStorageChangeListener;
import ae2.api.storage.MEStorageMonitor;
import ae2.container.me.common.ContainerMEStorage;
import com.kleinblue.appliede.AppliedE;
import com.kleinblue.appliede.AppliedEConfig;
import com.kleinblue.appliede.container.ContainerTransmutationTerminal;
import com.kleinblue.appliede.me.key.EMCKey;
import moze_intel.projecte.api.ProjectEAPI;
import moze_intel.projecte.api.capabilities.IKnowledgeProvider;
import org.jetbrains.annotations.Nullable;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Exposes the aggregated EMC of all tracked players as a grid-wide {@link MEStorage}.
 * <p>
 * EMC amounts are split into tiers of {@link AppliedE#TIER_LIMIT} so that a network can hold more than a single long
 * worth of EMC.
 */
public final class EMCStorage implements MEStorageMonitor {

    private static final ITextComponent DESCRIPTION = new TextComponentTranslation("item." + AppliedE.MOD_ID +
            ".emc_module.name"
    );

    private final KnowledgeService service;
    private final List<ListenerRegistration> listeners = new ArrayList<>();

    /**
     * EMC that no single ProjectE player can hold any more because {@code IKnowledgeProvider} only stores a {@code long}.
     * Keeping it here means a network still never loses EMC past {@link Long#MAX_VALUE} per member.
     */
    private BigInteger overflow = BigInteger.ZERO;

    private int highestTier = 1;

    EMCStorage(KnowledgeService service) {
        this.service = service;
    }

    private static BigInteger sumEmc(List<IKnowledgeProvider> providers) {
        var total = BigInteger.ZERO;

        for (var provider : providers) {
            total = total.add(BigInteger.valueOf(provider.getEmc()));
        }

        return total;
    }

    private static void syncKnowledge(IKnowledgeProvider provider, UUID playerUUID) {
        var server = net.minecraftforge.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance();
        var player = server != null ? server.getPlayerList().getPlayerByUUID(playerUUID) : null;

        if (player != null) {
            provider.sync(player);
        }
    }

    /**
     * How much of the purchase the network can power, as upstream computes it.
     */
    private static long getAmountAfterPowerExpenditure(BigInteger maxEmc, BigInteger itemEmc, IEnergyService energy) {
        var rate = BigDecimal.valueOf(PowerMultiplier.CONFIG.multiplier)
            .multiply(BigDecimal.valueOf(AppliedEConfig.transmutationPowerMultiplier))
            .divide(BigDecimal.valueOf(Math.max(1, AppliedEConfig.emcPerOperation)), 4, RoundingMode.HALF_UP);

        if (rate.signum() <= 0) {
            return maxEmc.divide(itemEmc).longValue();
        }

        var toExpend = new BigDecimal(maxEmc).multiply(rate).min(BigDecimal.valueOf(Double.MAX_VALUE));
        var available = energy.extractAEPower(toExpend.doubleValue(), Actionable.SIMULATE, PowerMultiplier.ONE);
        var amount = BigDecimal.valueOf(available)
            .min(toExpend)
            .divide(rate, RoundingMode.HALF_UP)
            .toBigInteger()
            .divide(itemEmc)
            .longValue();

        if (amount > 0) {
            energy.extractAEPower(Math.min(available, toExpend.doubleValue()), Actionable.MODULATE, PowerMultiplier.ONE
            );
        }

        return amount;
    }

    private BigInteger totalEmc() {
        return service.getEmc().add(overflow);
    }

    private void deposit(BigInteger totalEmc, List<IKnowledgeProvider> providers) {
        if (providers.isEmpty()) {
            overflow = overflow.add(totalEmc);
            return;
        }

        var divisor = BigInteger.valueOf(providers.size());
        var quotient = totalEmc.divide(divisor);
        var remainder = totalEmc.remainder(divisor).longValue();
        var leftover = BigInteger.ZERO;

        for (var i = 0; i < providers.size(); i++) {
            var provider = providers.get(i);
            var added = quotient.add(BigInteger.valueOf(i < remainder ? 1 : 0));

            if (NoLimitsBridge.isAvailable()) {
                // No Limits owns the past-long reserve, so keep nothing on this side; two ledgers tracking the same
                // EMC would drift apart the moment the player spends outside this terminal.
                NoLimitsBridge.add(provider, added);
                continue;
            }

            var result = BigInteger.valueOf(provider.getEmc()).add(added);

            if (result.bitLength() > 63) {
                leftover = leftover.add(result.subtract(BigInteger.valueOf(Long.MAX_VALUE)));
                provider.setEmc(Long.MAX_VALUE);
            } else {
                provider.setEmc(result.longValue());
            }
        }

        overflow = overflow.add(leftover);
    }

    private BigInteger withdraw(BigInteger requested, List<IKnowledgeProvider> providers, Actionable mode) {
        var extracted = BigInteger.ZERO;
        var remaining = new ArrayList<>(providers);

        while (!remaining.isEmpty() && extracted.compareTo(requested) < 0) {
            var toExtract = requested.subtract(extracted);
            var divisor = BigInteger.valueOf(remaining.size());
            var quotient = toExtract.divide(divisor);
            var remainder = toExtract.remainder(divisor).longValue();

            var exhausted = new ArrayList<IKnowledgeProvider>();

            for (var i = 0; i < remaining.size(); i++) {
                var provider = remaining.get(i);
                var share = quotient.add(BigInteger.valueOf(i < remainder ? 1 : 0));

                if (NoLimitsBridge.isAvailable()) {
                    var held = NoLimitsBridge.getTotal(provider);
                    var taken = held.min(share);

                    if (taken.signum() <= 0) {
                        exhausted.add(provider);
                        continue;
                    }

                    if (mode == Actionable.MODULATE) {
                        NoLimitsBridge.remove(provider, taken);
                    }

                    extracted = extracted.add(taken);

                    if (taken.compareTo(share) < 0) {
                        exhausted.add(provider);
                    }

                    continue;
                }

                var current = BigInteger.valueOf(provider.getEmc());

                if (current.compareTo(share) <= 0) {
                    if (mode == Actionable.MODULATE) {
                        provider.setEmc(0);
                    }
                    extracted = extracted.add(current);
                    exhausted.add(provider);
                } else {
                    if (mode == Actionable.MODULATE) {
                        provider.setEmc(current.subtract(share).longValue());
                    }
                    extracted = extracted.add(share);
                }
            }

            if (exhausted.isEmpty()) {
                break;
            }

            remaining.removeAll(exhausted);
        }

        var stillMissing = requested.subtract(extracted);

        if (stillMissing.signum() > 0 && overflow.signum() > 0) {
            var fromOverflow = stillMissing.min(overflow);

            if (mode == Actionable.MODULATE) {
                overflow = overflow.subtract(fromOverflow);
            }

            extracted = extracted.add(fromOverflow);
        }

        return extracted;
    }

    @Override
    public void getAvailableStacks(KeyCounter out) {
        var emc = totalEmc();
        var currentTier = 1;

        while (emc.divide(AppliedE.TIER_LIMIT).signum() > 0) {
            out.add(EMCKey.of(currentTier), emc.remainder(AppliedE.TIER_LIMIT).longValue());
            emc = emc.divide(AppliedE.TIER_LIMIT);
            currentTier++;
        }

        out.add(EMCKey.of(currentTier), emc.longValue());

        if (highestTier != currentTier) {
            highestTier = currentTier;
            notifyListUpdate();
            // The downgrade patterns are built from highestTier, so a tier change has to refresh the advertised
            // pattern list right away, otherwise EMC^N entries appear and disappear without matching recipes.
            service.updatePatterns();
        }
    }

    @Override
    public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
        if (amount <= 0 || !(what instanceof EMCKey emc)) {
            return 0;
        }

        var providers = service.getProviders();
        if (providers.isEmpty()) {
            AppliedE.LOGGER.warn("[appliede] Refused EMC insert of {}x{}: no tracked knowledge provider is online",
                amount, what
            );
            return 0;
        }

        if (mode == Actionable.MODULATE) {
            var raw = BigInteger.valueOf(amount).multiply(AppliedE.TIER_LIMIT.pow(emc.getTier() - 1));
            deposit(raw, providers);
            service.syncEmc();
            notifyChange(what, amount);
        }

        return amount;
    }

    @Override
    public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
        if (amount <= 0 || service.getProviders().isEmpty()) {
            return 0;
        }

        // Upstream: a player pulling an item (terminal shift-click) buys it with EMC. extractItem refuses while the
        // network holds real stock of the item, so the cells keep serving those requests.
        if (what instanceof AEItemKey item && source.player().isPresent()) {
            return extractItem(item, amount, mode, source, false);
        }

        if (!(what instanceof EMCKey emc)) {
            return 0;
        }

        var multiplier = AppliedE.TIER_LIMIT.pow(emc.getTier() - 1);
        var raw = BigInteger.valueOf(amount).multiply(multiplier);
        var extracted = withdraw(raw, getProvidersForExtraction(source), mode);

        if (mode == Actionable.MODULATE && extracted.signum() > 0) {
            service.syncEmc();
            notifyChange(what, -extracted.divide(multiplier).longValue());
        }

        return extracted.divide(multiplier).longValue();
    }

    public long insertItem(AEItemKey what, long amount, Actionable mode, IActionSource source, boolean mayLearn) {
        if (amount <= 0) {
            return 0;
        }

        var providers = service.getProviders();
        if (providers.isEmpty() || !ProjectEAPI.getEMCProxy().hasValue(what.getReadOnlyStack())) {
            return 0;
        }

        var known = service.getKnownItems().contains(what);

        if (!mayLearn && !known) {
            return 0;
        }

        var player = source.player().orElse(null);
        var playerProvider = player != null ? service.getProvider(player.getUniqueID()) : null;
        // An import bus or an interface moves items on behalf of its owner, so that is who learns them (upstream).
        var machine = player == null ? source.machine().orElse(null) : null;
        var machineProvider = machine != null ? service.getProviderFor(machine) : null;

        // Upstream refuses the insert when learning was asked for but there is nobody to teach the item to, instead
        // of quietly storing EMC the network could never buy back.
        if (mayLearn) {
            if (player != null && playerProvider == null) {
                return 0;
            }

            if (machine != null && machineProvider == null) {
                return 0;
            }
        }

        if (mode == Actionable.MODULATE) {
            var stack = what.getReadOnlyStack();
            var itemEmc = BigInteger.valueOf(ProjectEAPI.getEMCProxy().getSellValue(stack));

            if (itemEmc.signum() <= 0) {
                return 0;
            }

            deposit(itemEmc.multiply(BigInteger.valueOf(amount)), providers);
            service.syncEmc();
            notifyListUpdate();

            if (mayLearn) {
                learn(player, playerProvider, machine, machineProvider, stack);
            }
        }

        return amount;
    }

    private void learn(@Nullable EntityPlayer player, @Nullable IKnowledgeProvider playerProvider,
        @Nullable IActionHost machine, @Nullable IKnowledgeProvider machineProvider, ItemStack stack
    ) {
        if (machine != null) {
            if (machineProvider != null && !machineProvider.hasKnowledge(stack)) {
                machineProvider.addKnowledge(stack);

                var node = machine.getActionableNode();
                if (node != null) {
                    syncKnowledge(machineProvider, node.getOwningPlayerProfileId());
                }

                service.invalidateKnownItems();
                notifyListUpdate();
            }
            return;
        }

        if (player != null && playerProvider != null && !playerProvider.hasKnowledge(stack)) {
            playerProvider.addKnowledge(stack);
            syncKnowledge(playerProvider, player.getUniqueID());
            service.invalidateKnownItems();
            notifyListUpdate();
        }
    }

    public long extractItem(AEItemKey what, long amount, Actionable mode, IActionSource source) {
        return extractItem(what, amount, mode, source, true);
    }

    /**
     * @param skipStored when false the purchase is refused while the network already stores the item, so that cells
     *                   keep serving those requests (upstream {@code skipStored}).
     */
    public long extractItem(AEItemKey what, long amount, Actionable mode, IActionSource source, boolean skipStored) {
        if (amount <= 0 || !service.getKnownItems().contains(what)) {
            return 0;
        }

        // Upstream: only the transmutation terminal buys with EMC. A plain ME terminal only serves what the network
        // stores, so nothing can be pulled out of the pool from there. Crafting is not a terminal purchase and keeps
        // working, which is why this checks for a storage terminal rather than for "not the transmutation terminal".
        var buyer = source.player().orElse(null);
        if (buyer != null &&
            !AppliedEConfig.terminalExtractFromAnyContainer &&
            buyer.openContainer instanceof ContainerMEStorage &&
            !(buyer.openContainer instanceof ContainerTransmutationTerminal)) {
            return 0;
        }

        if (!skipStored && service.grid.getStorageService().getCachedInventory().get(what) > 0) {
            return 0;
        }

        var stack = what.getReadOnlyStack();
        var itemEmc = BigInteger.valueOf(ProjectEAPI.getEMCProxy().getValue(stack));

        if (itemEmc.signum() <= 0) {
            return 0;
        }

        var providers = getProvidersForExtraction(source);

        if (providers.isEmpty()) {
            return 0;
        }

        // What the providers that are actually charged hold, plus the network overflow. Reading the aggregate here
        // instead would hand out items nobody pays for once extraction is limited to the player's own EMC.
        var availableEmc = overflow;

        for (var provider : providers) {
            availableEmc = availableEmc.add(NoLimitsBridge.getTotal(provider));
        }

        var totalEmc = itemEmc.multiply(BigInteger.valueOf(amount));
        amount = totalEmc.min(availableEmc).divide(itemEmc).longValue();

        if (amount <= 0) {
            return 0;
        }

        if (mode == Actionable.MODULATE) {
            // Buying with EMC costs AE power on top of the EMC, like upstream: transmutationPowerMultiplier per
            // emcPerOperation worth of EMC. Crafting pulls through a different path and only pays the idle power.
            var maxEmc = itemEmc.multiply(BigInteger.valueOf(amount));
            amount = getAmountAfterPowerExpenditure(maxEmc, itemEmc, service.grid.getEnergyService());

            if (amount <= 0) {
                return 0;
            }

            withdraw(itemEmc.multiply(BigInteger.valueOf(amount)), providers, Actionable.MODULATE);
            service.syncEmc();
            notifyListUpdate();
        }

        return amount;
    }

    private List<IKnowledgeProvider> getProvidersForExtraction(IActionSource source) {
        var providers = new ArrayList<IKnowledgeProvider>();
        var player = source.player().orElse(null);

        // Upstream default: the modules on the network form one pool, so whoever uses the terminal spends the pool.
        // The config turns that into "everyone pays for himself", which is also what a machine (a crafting CPU
        // pulling its inputs) always does.
        if (player != null && AppliedEConfig.terminalExtractFromOwnEmcOnly) {
            var provider = service.getProvider(player.getUniqueID());
            if (provider != null) {
                providers.add(provider);
            }
            return providers;
        }

        providers.addAll(service.getProviders());
        return providers;
    }

    private void notifyChange(AEKey what, long delta) {
        if (delta == 0) {
            return;
        }

        for (var registration : new ArrayList<>(listeners)) {
            if (registration.listener.isValid(registration.token)) {
                registration.listener.onStackChange(what, delta);
            } else {
                listeners.remove(registration);
            }
        }
    }

    private void notifyListUpdate() {
        for (var registration : new ArrayList<>(listeners)) {
            if (registration.listener.isValid(registration.token)) {
                registration.listener.onListUpdate();
            } else {
                listeners.remove(registration);
            }
        }
    }

    /**
     * Called when the aggregated EMC changed outside this storage, so mounted storage views report the new total.
     */
    void onEmcChanged() {
        notifyListUpdate();
    }

    @Override
    public void addListener(MEStorageChangeListener listener, Object verificationToken) {
        for (var registration : listeners) {
            if (registration.listener == listener) {
                throw new IllegalStateException("Listener already registered");
            }
        }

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

    int getHighestTier() {
        return highestTier;
    }

    private record ListenerRegistration(MEStorageChangeListener listener, Object token) { }

}
