/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede;

import ae2.api.networking.GridServices;
import ae2.api.parts.PartModels;
import ae2.api.stacks.AEKeyTypes;
import ae2.api.upgrades.Upgrades;
import ae2.core.definitions.AEItems;
import ae2.core.localization.GuiText;
import ae2.items.parts.PartModelsHelper;
import com.kleinblue.appliede.block.EMCInterfaceBlock;
import com.kleinblue.appliede.block.TileEMCInterface;
import com.kleinblue.appliede.client.GuiHandler;
import com.kleinblue.appliede.item.LearningCardItem;
import com.kleinblue.appliede.item.WirelessTransmutationTerminalItem;
import com.kleinblue.appliede.me.key.EMCKeyType;
import com.kleinblue.appliede.me.service.KnowledgeService;
import com.kleinblue.appliede.part.EMCExportBusPart;
import com.kleinblue.appliede.part.EMCImportBusPart;
import com.kleinblue.appliede.part.EMCInterfacePart;
import com.kleinblue.appliede.part.EMCModulePart;
import com.kleinblue.appliede.part.TransmutationTerminalPart;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.registry.GameRegistry;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.io.File;

@Mod(modid = AppliedE.MOD_ID, name = AppliedE.MOD_NAME, version = AppliedE.MOD_VERSION,
    dependencies = "required-after:ae2;required-after:projecte", acceptableRemoteVersions = "*"
)
public class AppliedE {

    public static final String MOD_ID = "@{MOD_ID}";
    public static final String MOD_NAME = "@{MOD_NAME}";
    public static final String MOD_VERSION = "@{MOD_VERSION}";

    public static final Logger LOGGER = LogManager.getLogger(MOD_ID);

    @Mod.Instance(MOD_ID) public static AppliedE INSTANCE;

    public AppliedE() {
        // Must happen before AE2 builds its part capability registry during common setup.
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new com.kleinblue.appliede.integration.PartCapabilityHandler()
        );
    }

    /** Amount of EMC represented by a single tier, i.e. how much fits into one long-valued key. */
    public static final java.math.BigInteger TIER_LIMIT = java.math.BigInteger.valueOf(1_000_000_000_000L);

    public static final int GUI_EMC_INTERFACE = 0;
    public static final int GUI_TRANSMUTATION_TERMINAL = 1;
    public static final int GUI_EMC_SET_STOCK = 2;

    public static Block emcInterfaceBlock;
    public static Item emcInterfaceItem;
    public static Item cableEmcInterface;
    public static Item emcModule;
    public static Item emcImportBus;
    public static Item emcExportBus;
    public static Item transmutationTerminal;
    public static Item wirelessTerminal;
    public static Item learningCard;
    public static Item dummyEmcItem;

    public static final CreativeTabs CREATIVE_TAB = new CreativeTabs(MOD_ID) {

        @Override
        @SideOnly(Side.CLIENT)
        public ItemStack createIcon() {
            return new ItemStack(emcInterfaceItem);
        }

    };

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MOD_ID, path);
    }

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        AppliedEConfig.load(new File(event.getModConfigurationDirectory(), MOD_ID + ".cfg"));

        AEKeyTypes.register(EMCKeyType.TYPE);
        ae2.api.crafting.PatternDetailsHelper.registerDecoder(com.kleinblue.appliede.me.crafting.TransmutationPatternDecoder.INSTANCE
        );
        GridServices.register(KnowledgeService.class, KnowledgeService.class);

        PartModels.registerModels(PartModelsHelper.createModels(EMCInterfacePart.class));
        PartModels.registerModels(PartModelsHelper.createModels(EMCModulePart.class));
        PartModels.registerModels(PartModelsHelper.createModels(EMCImportBusPart.class));
        PartModels.registerModels(PartModelsHelper.createModels(EMCExportBusPart.class));
        PartModels.registerModels(PartModelsHelper.createModels(TransmutationTerminalPart.class));

        NetworkRegistry.INSTANCE.registerGuiHandler(this, new GuiHandler());
        GameRegistry.registerTileEntity(TileEMCInterface.class, id("emc_interface"));

        LOGGER.info("{} {} loading", MOD_NAME, MOD_VERSION);
    }

    @Mod.EventHandler
    public void onServerStarted(net.minecraftforge.fml.common.event.FMLServerStartedEvent event) {
        com.kleinblue.appliede.emc.AppliedEMCMappings.applyMappings();
    }

    /** Registers the team command, unless another mod already ties ProjectE to teams. */
    @Mod.EventHandler
    public void onServerStarting(net.minecraftforge.fml.common.event.FMLServerStartingEvent event) {
        if (com.kleinblue.appliede.team.TeamManager.isEnabled()) {
            event.registerServerCommand(new com.kleinblue.appliede.team.TeamCommand());
        }
    }

    /** Invitations belong to one server session only. */
    @Mod.EventHandler
    public void onServerStopped(net.minecraftforge.fml.common.event.FMLServerStoppedEvent event) {
        com.kleinblue.appliede.team.Teams.clearInvitations();
        com.kleinblue.appliede.team.TeamSync.clear();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        registerUpgrades();
        LOGGER.info("{} initialized", MOD_NAME);
    }

    /** Mirrors the upgrade registrations upstream performs for its own parts and interface block. */
    private static void registerUpgrades() {
        String busesGroup = GuiText.IOBuses.getTranslationKey();

        Upgrades.add(AEItems.REDSTONE_CARD.item(), emcExportBus, 1, busesGroup);
        Upgrades.add(AEItems.CAPACITY_CARD.item(), emcExportBus, 5, busesGroup);
        Upgrades.add(AEItems.SPEED_CARD.item(), emcExportBus, 4, busesGroup);
        Upgrades.add(AEItems.REDSTONE_CARD.item(), emcImportBus, 1, busesGroup);
        Upgrades.add(AEItems.CAPACITY_CARD.item(), emcImportBus, 5, busesGroup);
        Upgrades.add(AEItems.SPEED_CARD.item(), emcImportBus, 4, busesGroup);
        Upgrades.add(AEItems.INVERTER_CARD.item(), emcImportBus, 1, busesGroup);

        String interfaceGroup = emcInterfaceItem.getTranslationKey();
        Upgrades.add(learningCard, emcInterfaceItem, 1, interfaceGroup);
        Upgrades.add(learningCard, cableEmcInterface, 1, interfaceGroup);
        Upgrades.add(learningCard, emcImportBus, 1);
    }

    /**
     * Item whose name titles the screen of the given container host, or {@code null} for hosts owned by AE2 itself.
     */
    public static ItemStack getGuiTitleIcon(Object part, Object tile) {
        if (part instanceof EMCImportBusPart) {
            return new ItemStack(emcImportBus);
        }

        if (part instanceof EMCExportBusPart) {
            return new ItemStack(emcExportBus);
        }

        if (part instanceof EMCInterfacePart) {
            return new ItemStack(cableEmcInterface);
        }

        if (tile instanceof TileEMCInterface) {
            return new ItemStack(emcInterfaceItem);
        }

        return null;
    }

    @Mod.EventBusSubscriber(modid = MOD_ID)
    public static final class Registration {

        private Registration() { }

        @SubscribeEvent
        public static void registerBlocks(RegistryEvent.Register<Block> event) {
            emcInterfaceBlock = new EMCInterfaceBlock();
            emcInterfaceBlock.setRegistryName(id("emc_interface"));
            emcInterfaceBlock.setTranslationKey(MOD_ID + ".emc_interface");
            emcInterfaceBlock.setCreativeTab(CREATIVE_TAB);
            event.getRegistry().register(emcInterfaceBlock);
        }

        @SubscribeEvent
        public static void registerItems(RegistryEvent.Register<Item> event) {
            emcInterfaceItem = new ItemBlock(emcInterfaceBlock).setRegistryName(id("emc_interface"));
            emcInterfaceItem.setTranslationKey(MOD_ID + ".emc_interface");
            emcInterfaceItem.setCreativeTab(CREATIVE_TAB);
            event.getRegistry().register(emcInterfaceItem);

            cableEmcInterface = new ae2.items.parts.PartItem<>(EMCInterfacePart.class, EMCInterfacePart::new)
                .setRegistryName(id("cable_emc_interface"))
                .setTranslationKey(MOD_ID + ".cable_emc_interface")
                .setCreativeTab(CREATIVE_TAB);
            event.getRegistry().register(cableEmcInterface);

            emcModule = new ae2.items.parts.PartItem<>(EMCModulePart.class, EMCModulePart::new)
                .setRegistryName(id("emc_module"))
                .setTranslationKey(MOD_ID + ".emc_module")
                .setCreativeTab(CREATIVE_TAB);
            event.getRegistry().register(emcModule);

            emcImportBus = new ae2.items.parts.PartItem<>(EMCImportBusPart.class, EMCImportBusPart::new)
                .setRegistryName(id("emc_import_bus"))
                .setTranslationKey(MOD_ID + ".emc_import_bus")
                .setCreativeTab(CREATIVE_TAB);
            event.getRegistry().register(emcImportBus);

            emcExportBus = new ae2.items.parts.PartItem<>(EMCExportBusPart.class, EMCExportBusPart::new)
                .setRegistryName(id("emc_export_bus"))
                .setTranslationKey(MOD_ID + ".emc_export_bus")
                .setCreativeTab(CREATIVE_TAB);
            event.getRegistry().register(emcExportBus);

            transmutationTerminal = new ae2.items.parts.PartItem<>(TransmutationTerminalPart.class,
                TransmutationTerminalPart::new
            )
                .setRegistryName(id("transmutation_terminal"))
                .setTranslationKey(MOD_ID + ".transmutation_terminal")
                .setCreativeTab(CREATIVE_TAB);
            event.getRegistry().register(transmutationTerminal);

            wirelessTerminal = new WirelessTransmutationTerminalItem()
                .setRegistryName(id("wireless_transmutation_terminal"))
                .setTranslationKey(MOD_ID + ".wireless_transmutation_terminal")
                .setCreativeTab(CREATIVE_TAB);
            event.getRegistry().register(wirelessTerminal);

            learningCard = new LearningCardItem()
                .setRegistryName(id("learning_card"))
                .setTranslationKey(MOD_ID + ".learning_card")
                .setCreativeTab(CREATIVE_TAB);
            event.getRegistry().register(learningCard);

            dummyEmcItem = new Item()
                .setRegistryName(id("dummy_emc_item"))
                .setTranslationKey(MOD_ID + ".dummy_emc_item");
            event.getRegistry().register(dummyEmcItem);
        }

    }

}
