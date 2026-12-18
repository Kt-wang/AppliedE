/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.client;

import ae2.api.parts.IPartHost;
import com.kleinblue.appliede.AppliedE;
import com.kleinblue.appliede.block.TileEMCInterface;
import com.kleinblue.appliede.container.ContainerEMCInterface;
import com.kleinblue.appliede.container.ContainerEMCSetStockAmount;
import com.kleinblue.appliede.container.ContainerTransmutationTerminal;
import com.kleinblue.appliede.me.misc.EMCInterfaceLogicHost;
import com.kleinblue.appliede.me.misc.TransmutationTerminalHost;
import com.kleinblue.appliede.part.EMCInterfacePart;
import com.kleinblue.appliede.part.TransmutationTerminalPart;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.IGuiHandler;

import javax.annotation.Nullable;

public class GuiHandler implements IGuiHandler {

    /**
     * The six cable faces plus {@code null}: a cable bus keeps its cable itself under the {@code null} side, and AE2's
     * own part locator resolves parts the same way. Missing {@code null} here made a part attached to a plain cable
     * invisible to this handler, so its GUI silently refused to open.
     */
    private static final EnumFacing[] PART_SIDES = {
        null,
        EnumFacing.DOWN,
        EnumFacing.UP,
        EnumFacing.NORTH,
        EnumFacing.SOUTH,
        EnumFacing.WEST,
        EnumFacing.EAST
    };

    @Nullable
    private static EMCInterfaceLogicHost findHost(World world, BlockPos pos) {
        TileEntity tile = world.getTileEntity(pos);

        if (tile instanceof TileEMCInterface emcInterface) {
            return emcInterface;
        }

        if (tile instanceof IPartHost partHost) {
            for (var side : PART_SIDES) {
                var part = partHost.getPart(side);

                if (part instanceof EMCInterfacePart interfacePart) {
                    return interfacePart;
                }
            }
        }

        return null;
    }

    @Nullable
    private static TransmutationTerminalHost findTerminal(World world, BlockPos pos) {
        TileEntity tile = world.getTileEntity(pos);

        if (tile instanceof IPartHost partHost) {
            for (var side : PART_SIDES) {
                var part = partHost.getPart(side);

                if (part instanceof TransmutationTerminalPart terminal) {
                    return terminal;
                }
            }
        }

        return null;
    }

    /**
     * A null container or screen is what makes a click look like "nothing happens" in game, so leave a trace naming the
     * block that the GUI id was resolved against.
     */
    private static void warnNoHost(int id, World world, BlockPos pos, String side) {
        TileEntity tile = world.getTileEntity(pos);

        AppliedE.LOGGER.warn("GUI {} could not find its host at {}{} (side {}, tile {})", id, pos,
            world.isRemote ? " on the client" : "", side, tile == null ? "null" : tile.getClass().getName()
        );
    }

    /**
     * AE2 resolves "open the crafting request screen" through the container's host locator, so a
     * terminal that never sets one swallows every click. Part hosts are located by their own part.
     */
    private static void bindLocator(ContainerTransmutationTerminal container, TransmutationTerminalHost host) {
        container.setReturnedFromSubScreen(
            ae2.container.GuiIds.isReturnedFromSubScreen(AppliedE.GUI_TRANSMUTATION_TERMINAL));
        container.setGuiTitle(new net.minecraft.util.text.TextComponentTranslation("gui.appliede.terminal"));

        if (host instanceof ae2.parts.AEBasePart part) {
            container.setLocator(ae2.core.gui.locator.GuiHostLocators.forPart(part));
        }
    }

    @Nullable
    @Override
    public Object getServerGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        var pos = new BlockPos(x, y, z);
        var host = findHost(world, pos);

        if (host != null && id == AppliedE.GUI_EMC_INTERFACE) {
            return new ContainerEMCInterface(player.inventory, host);
        }

        if (id == AppliedE.GUI_EMC_SET_STOCK && host != null) {
            var container = new ContainerEMCSetStockAmount(player.inventory, host);

            if (player instanceof net.minecraft.entity.player.EntityPlayerMP serverPlayer) {
                container.applyPending(serverPlayer);
            }

            return container;
        }

        if (id == AppliedE.GUI_TRANSMUTATION_TERMINAL) {
            var terminal = findTerminal(world, pos);
            if (terminal != null) {
                var container = new ContainerTransmutationTerminal(player.inventory, terminal);
                bindLocator(container, terminal);
                return container;
            }

            warnNoHost(id, world, pos, "server");
        } else if (host == null && (id == AppliedE.GUI_EMC_INTERFACE || id == AppliedE.GUI_EMC_SET_STOCK)) {
            warnNoHost(id, world, pos, "server");
        }

        return null;
    }

    @Nullable
    @Override
    public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        var pos = new BlockPos(x, y, z);
        var host = findHost(world, pos);

        if (host != null && id == AppliedE.GUI_EMC_INTERFACE) {
            return new GuiEMCInterface(new ContainerEMCInterface(player.inventory, host), player.inventory);
        }

        if (id == AppliedE.GUI_EMC_SET_STOCK && host != null) {
            return new GuiEMCSetStockAmount(new ContainerEMCSetStockAmount(player.inventory, host), player.inventory,
                ae2.client.gui.style.GuiStyleManager.loadStyleDoc("/screens/set_stock_amount.json")
            );
        }

        if (id == AppliedE.GUI_TRANSMUTATION_TERMINAL) {
            var terminal = findTerminal(world, pos);
            if (terminal != null) {
                var container = new ContainerTransmutationTerminal(player.inventory, terminal);
                bindLocator(container, terminal);
                return new GuiTransmutationTerminal(container, player.inventory);
            }

            warnNoHost(id, world, pos, "client");
        } else if (host == null && (id == AppliedE.GUI_EMC_INTERFACE || id == AppliedE.GUI_EMC_SET_STOCK)) {
            warnNoHost(id, world, pos, "client");
        }

        return null;
    }

}
