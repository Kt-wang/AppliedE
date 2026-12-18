/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.client;

import ae2.client.gui.Icon;
import ae2.client.gui.me.common.GuiMEStorage;
import ae2.client.gui.style.GuiStyleManager;
import ae2.client.gui.widgets.ToggleButton;
import com.kleinblue.appliede.container.ContainerTransmutationTerminal;

import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;

import java.util.List;

/**
 * Reuses AE2's ME terminal screen with the terminal look shipped by AppliedE itself
 * ({@code ae2:screens/appliede/transmutation_terminal.json} + {@code guis/appliede/terminal.png}),
 * and adds the two toggle buttons the original mod puts above the player inventory.
 */
public class GuiTransmutationTerminal extends GuiMEStorage<ContainerTransmutationTerminal> {

    private static final String STYLE = "/screens/appliede/transmutation_terminal.json";
    private static final String WIRELESS_STYLE = "/screens/appliede/wireless_transmutation_terminal.json";

    private static final ITextComponent SHIFT_STORING = guiString("shift_storing");
    private static final ITextComponent SHIFT_TRANSMUTING = guiString("shift_transmuting");
    private static final ITextComponent TOGGLE_STORING = guiString("toggle_storage");
    private static final ITextComponent TOGGLE_TRANSMUTING = guiString("toggle_transmutation");
    private static final ITextComponent LEARN_ALL = guiString("learn_all");
    private static final ITextComponent ARE_YOU_SURE = guiString("are_you_sure");

    private final ToggleButton toggleShiftButton;
    private final ToggleButton learnAllButton;

    private boolean attemptingToLearn;

    public GuiTransmutationTerminal(ContainerTransmutationTerminal container, InventoryPlayer playerInventory) {
        this(container, playerInventory, STYLE);
    }

    public GuiTransmutationTerminal(ContainerTransmutationTerminal container, InventoryPlayer playerInventory,
        String stylePath
    ) {
        super(container, playerInventory, null, GuiStyleManager.loadStyleDoc(stylePath));

        toggleShiftButton = new ToggleButton(Icon.ARROW_LEFT, Icon.ARROW_UP, container::setShiftToTransmute);
        toggleShiftButton.setTooltipOn(List.of(SHIFT_TRANSMUTING, TOGGLE_STORING));
        toggleShiftButton.setTooltipOff(List.of(SHIFT_STORING, TOGGLE_TRANSMUTING));
        this.widgets.add("toggleShiftToTransmute", toggleShiftButton);

        Icon learnIcon = Icon.CONDENSER_OUTPUT_SINGULARITY;
        learnAllButton = new ToggleButton(learnIcon, learnIcon, this::learnAll);
        learnAllButton.setTooltipOff(List.of(LEARN_ALL));
        learnAllButton.setTooltipOn(List.of(LEARN_ALL, ARE_YOU_SURE));
        this.widgets.add("learnAllItems", learnAllButton);
    }

    public static GuiTransmutationTerminal wireless(ContainerTransmutationTerminal container,
        InventoryPlayer playerInventory
    ) {
        return new GuiTransmutationTerminal(container, playerInventory, WIRELESS_STYLE);
    }

    private static ITextComponent guiString(String key) {
        return new TextComponentTranslation("gui.appliede." + key);
    }

    @Override
    public void updateScreen() {
        super.updateScreen();

        toggleShiftButton.setState(this.container.shiftToTransmute);
        learnAllButton.setState(attemptingToLearn);
        setTextHidden("learned", this.container.learnedLabelTicks <= 0);
        setTextHidden("unlearned", this.container.unlearnedLabelTicks <= 0);

        if (this.container.learnedLabelTicks > 0) {
            this.container.decrementLearnedTicks();
        }

        if (this.container.unlearnedLabelTicks > 0) {
            this.container.decrementUnlearnedTicks();
        }
    }

    private void learnAll(boolean learned) {
        attemptingToLearn = learned;

        if (!learned) {
            this.container.requestLearnAll();
        }
    }

}
