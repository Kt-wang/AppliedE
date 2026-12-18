/*
 * Original AppliedE by 90 (62832) and contributors https://github.com/62832/AppliedE
 * Minecraft 1.12.2 port and modifications Copyright (c) 2026 KleinBlue_
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.kleinblue.appliede.team;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.event.ClickEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;

/**
 * The {@code /appliede team} command. Everyone can use the player part, the owner of a team the owner part and
 * operators the {@code admin} part.
 *
 * <p>Everything this command prints starts with {@link #PREFIX_KEY}, errors in red and help in yellow and gray.
 * A command that is typed wrongly shows the usage of the part that is wrong, {@code /appliede team help} lists
 * every part and {@code /appliede team help <sub-command>} explains one of them.</p>
 */
public class TeamCommand extends CommandBase {

    private static final String USAGE_KEY = "commands.appliede.team.usage";
    private static final String USAGE_PREFIX = USAGE_KEY + ".";
    /** What the arguments of a sub-command are, without the command itself. */
    private static final String ARGUMENTS_PREFIX = "command.appliede.team.arguments.";
    private static final String HELP_PREFIX = "command.appliede.team.help.";
    private static final String ERROR_PREFIX = "command.appliede.team.error.";
    private static final String PREFIX_KEY = "command.appliede.team.prefix";

    private static final String COMMAND = "/appliede team ";
    private static final String ADMIN_COMMAND = COMMAND + "admin ";
    /** What {@code admin} is called in the keys of the help and the usage. */
    static final String ADMIN = "admin";

    /** The sub-commands every player can use. */
    static final String[] ACTIONS = {
        "invite",
        "accept",
        "decline",
        "members",
        "leave",
        "kick",
        "transfer_ownership",
        "settings",
        "help"
    };
    /** The sub-commands of {@code /appliede team admin}. */
    static final String[] ADMIN_ACTIONS = { "list", "info", "kick", "disband" };
    private static final String[] SETTINGS = { "share_emc", "share_knowledge" };
    private static final String[] BOOLEANS = { "true", "false" };
    /** The permission level of an operator, the same as the one of the vanilla {@code /give}. */
    private static final int OP_LEVEL = 2;

    @Nullable
    private static EntityPlayerMP onlinePlayer(UUID player) {
        var server = net.minecraftforge.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance();
        return server != null ? server.getPlayerList().getPlayerByUUID(player) : null;
    }

    private static List<String> idsOf(Iterable<UUID> uuids) {
        var ids = new ArrayList<String>();
        for (UUID uuid : uuids) {
            ids.add(uuid.toString());
        }
        return ids;
    }

    @Override
    public String getName() {
        return "appliede";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return USAGE_KEY;
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    @Override
    public boolean checkPermission(MinecraftServer server, ICommandSender sender) {
        return true;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        try {
            run(server, sender, args);
        } catch (CommandException e) {
            // Every failure is shown the same way, with the name of the mod in front of it.
            fail(sender, e.getMessage(), e.getErrorObjects());
        }
    }

    private void run(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        boolean team = args.length > 0 && "team".equals(args[0]);
        boolean help = args.length > 1 && "help".equals(args[1]);
        // "/appliede help" is what players type first, so it must read as help and not as an unknown sub-command.
        boolean bareHelp = args.length == 1 && "help".equals(args[0]);
        if (args.length == 0 || bareHelp || team && (args.length == 1 || help && args.length == 2)) {
            sendHelp(sender, null);
            return;
        }
        if (team && help && args.length == 3) {
            if (isAction(args[2])) {
                sendHelp(sender, args[2]);
            } else {
                unknownAction(sender, args[2]);
            }
            return;
        }
        if (!team) {
            unknownAction(sender, args[0]);
            return;
        }

        if (ADMIN.equals(args[1])) {
            executeAdmin(server, sender, args);
            return;
        }

        if (!(sender instanceof EntityPlayerMP player)) {
            throw new CommandException("command.appliede.team.not_player");
        }

        switch (args[1]) {
            case "invite" -> invite(server, sender, player, args);
            case "accept" -> accept(player, args);
            case "decline" -> decline(player, args);
            case "members" -> members(sender, player);
            case "leave" -> leave(sender, player);
            case "kick" -> kick(server, sender, player, args);
            case "transfer_ownership" -> transferOwnership(server, sender, player, args);
            case "settings" -> settings(sender, player, args);
            case "help" -> sendHelp(sender, null);
            default -> unknownAction(sender, args[1]);
        }
    }

    private void invite(MinecraftServer server, ICommandSender sender, EntityPlayerMP player, String[] args)
        throws CommandException {
        if (args.length < 3) {
            missingArgument(sender, "invite");
            return;
        }

        List<EntityPlayerMP> targets = new ArrayList<>();
        for (var i = 2; i < args.length; i++) {
            targets.add(getPlayer(server, sender, args[i]));
        }

        int invited = Teams.invite(player, targets);
        if (invited == 0) {
            throw new CommandException("command.appliede.team.players_not_found");
        }
        notifyCommandListener(sender, this, "command.appliede.team.invite.success", invited);
    }

    private void accept(EntityPlayerMP player, String[] args) throws CommandException {
        if (args.length < 3) {
            missingArgument(player, "accept");
            return;
        }
        UUID teamId = parseTeamId(args);
        if (Teams.accept(player, teamId) == null) {
            throw new CommandException("command.appliede.team.invitation.not_found");
        }
        notifyCommandListener(player, this, "command.appliede.team.invitation.accepted");
    }

    private void decline(EntityPlayerMP player, String[] args) throws CommandException {
        if (args.length < 3) {
            missingArgument(player, "decline");
            return;
        }
        UUID teamId = parseTeamId(args);
        if (!Teams.decline(player, teamId)) {
            throw new CommandException("command.appliede.team.invitation.not_found");
        }
        notifyCommandListener(player, this, "command.appliede.team.invitation.declined");
    }

    private void members(ICommandSender sender, EntityPlayerMP player) throws CommandException {
        Team team = requireTeam(player);
        sender.sendMessage(new TextComponentTranslation("command.appliede.team.members", nameOf(team.getOwner()),
            memberList(team.getMembers())
        ));
    }

    /** The names of the members, separated by commas; members who are online are shown in green. */
    private ITextComponent memberList(List<UUID> members) {
        var list = new TextComponentString("");
        var separator = "";
        for (UUID member : members) {
            var name = new TextComponentString(nameOf(member));
            if (onlinePlayer(member) != null) {
                name.getStyle().setColor(TextFormatting.GREEN);
            }
            list.appendSibling(new TextComponentString(separator));
            list.appendSibling(name);
            separator = ", ";
        }
        return members.isEmpty() ? new TextComponentTranslation("command.appliede.team.members.none") : list;
    }

    private void leave(ICommandSender sender, EntityPlayerMP player) throws CommandException {
        requireTeam(player);
        Teams.leave(player);
        notifyCommandListener(sender, this, "command.appliede.team.left_team");
    }

    private void kick(MinecraftServer server, ICommandSender sender, EntityPlayerMP player, String[] args)
        throws CommandException {
        Team team = requireTeam(player);
        if (!team.isOwner(player.getUniqueID())) {
            throw new CommandException("command.appliede.team.not_owner");
        }
        if (args.length < 3) {
            missingArgument(sender, "kick");
            return;
        }

        int kicked = 0;
        for (var i = 2; i < args.length; i++) {
            UUID target = getPlayer(server, sender, args[i]).getUniqueID();
            if (!target.equals(player.getUniqueID()) && team.isMember(target)) {
                Teams.kick(target);
                kicked++;
            }
        }
        if (kicked == 0) {
            throw new CommandException("command.appliede.team.players_not_found");
        }
        notifyCommandListener(sender, this, "command.appliede.team.kick.success", kicked);
    }

    private void transferOwnership(MinecraftServer server, ICommandSender sender, EntityPlayerMP player, String[] args)
        throws CommandException {
        Team team = requireTeam(player);
        if (!team.isOwner(player.getUniqueID())) {
            throw new CommandException("command.appliede.team.not_owner");
        }
        if (args.length < 3) {
            missingArgument(sender, "transfer_ownership");
            return;
        }

        EntityPlayerMP target = getPlayer(server, sender, args[2]);
        if (target.getUniqueID().equals(player.getUniqueID())) {
            throw new CommandException("command.appliede.team.transfer_ownership.already_owner");
        }
        if (!Teams.transferOwnership(team, target.getUniqueID())) {
            throw new CommandException("command.appliede.team.transfer_ownership.not_in_team");
        }
    }

    private void settings(ICommandSender sender, EntityPlayerMP player, String[] args) throws CommandException {
        Team team = requireTeam(player);
        if (args.length < 3) {
            missingArgument(sender, "settings");
            return;
        }

        boolean emc;
        switch (args[2]) {
            case "share_emc" -> emc = true;
            case "share_knowledge" -> emc = false;
            default -> {
                fail(sender, ERROR_PREFIX + "unknown_setting", args[2]);
                sendUsage(sender, "settings");
                return;
            }
        }
        String what = "command.appliede.team.settings." + args[2];

        if (args.length < 4) {
            boolean sharing = emc ? team.isSharingEmc() : team.isSharingKnowledge();
            sender.sendMessage(new TextComponentTranslation(what + (sharing ? ".sharing" : ".individual")));
            return;
        }

        if (!team.isOwner(player.getUniqueID())) {
            throw new CommandException("command.appliede.team.not_owner");
        }

        boolean share = parseBoolean(args[3]);
        if ((emc ? team.isSharingEmc() : team.isSharingKnowledge()) == share) {
            throw new CommandException(what + (share ? ".already_sharing" : ".already_individual"));
        }

        Teams.setSharing(team, emc, share);
        notifyCommandListener(sender, this, what + (share ? ".set.sharing" : ".set.individual"));
    }

    private void executeAdmin(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (!sender.canUseCommand(OP_LEVEL, getName())) {
            throw new CommandException("command.appliede.team.no_permission");
        }
        if (args.length < 3) {
            sendHelp(sender, ADMIN);
            return;
        }

        switch (args[2]) {
            case "list" -> adminList(sender);
            case "info" -> adminInfo(server, sender, args);
            case "kick" -> adminKick(server, sender, args);
            case "disband" -> adminDisband(server, sender, args);
            default -> {
                fail(sender, ERROR_PREFIX + "unknown_action", args[2]);
                sendHelp(sender, ADMIN);
            }
        }
    }

    private void adminList(ICommandSender sender) {
        var manager = TeamManager.get();
        if (manager == null) {
            return;
        }

        sender.sendMessage(new TextComponentTranslation("command.appliede.team.admin.list.header"));
        for (Team team : manager.getTeams()) {
            sender.sendMessage(new TextComponentTranslation("command.appliede.team.admin.list.entry", team.getId(),
                nameOf(team.getOwner()), team.getAll().size()
            ));
        }
    }

    private void adminInfo(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length < 4) {
            missingArgument(sender, ADMIN + ".info");
            return;
        }

        Team team = findTeam(server, sender, args[3]);
        sender.sendMessage(new TextComponentTranslation("command.appliede.team.admin.info.format", team.getId(),
            nameOf(team.getOwner()), memberList(team.getMembers()),
            new TextComponentTranslation("command.appliede.team.settings.share_emc." +
                    (team.isSharingEmc() ? "sharing" : "individual")
            ),
            new TextComponentTranslation("command.appliede.team.settings.share_knowledge." +
                    (team.isSharingKnowledge() ? "sharing" : "individual")
            ),
            team.getEmc(team.getOwner())
        ));
    }

    private void adminKick(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length < 4) {
            missingArgument(sender, ADMIN + ".kick");
            return;
        }

        EntityPlayerMP target = getPlayer(server, sender, args[3]);
        if (!Teams.isInTeam(target.getUniqueID())) {
            throw new CommandException("command.appliede.team.admin.kick.not_in_team");
        }
        Teams.leave(target);
        notifyCommandListener(sender, this, "command.appliede.team.admin.kick.success", args[3]);
    }

    private void adminDisband(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length < 4) {
            missingArgument(sender, ADMIN + ".disband");
            return;
        }

        Team team = findTeam(server, sender, args[3]);
        if (!Teams.disband(team.getId())) {
            throw new CommandException("command.appliede.team.admin.disband.refused");
        }
        notifyCommandListener(sender, this, "command.appliede.team.admin.disband.success", team.getId());
    }

    /** The team given by its id, or else the team of the player given by his name. */
    private Team findTeam(MinecraftServer server, ICommandSender sender, String arg) throws CommandException {
        var manager = TeamManager.get();
        Team team = null;
        try {
            team = manager != null ? manager.getTeam(UUID.fromString(arg)) : null;
        } catch (IllegalArgumentException ignored) {
            // Not an id, so it has to be the name of a player.
        }
        if (team == null) {
            EntityPlayerMP player = getPlayer(server, sender, arg);
            team = TeamManager.teamOf(player.getUniqueID());
            if (team == null) {
                throw new CommandException("command.appliede.team.admin.team_not_found");
            }
        }
        return team;
    }

    /** The id of the team that was asked for, which has to be the id of an invitation. */
    private UUID parseTeamId(String[] args) throws CommandException {
        try {
            return UUID.fromString(args[2]);
        } catch (IllegalArgumentException e) {
            throw new CommandException("command.appliede.team.invitation.invalid_id", args[2]);
        }
    }

    private Team requireTeam(EntityPlayerMP player) throws CommandException {
        if (!Teams.isInTeam(player.getUniqueID())) {
            throw new CommandException("command.appliede.team.not_in_team");
        }
        return TeamManager.teamOf(player.getUniqueID());
    }

    private String nameOf(UUID player) {
        var online = onlinePlayer(player);
        return online != null ? online.getName() : Teams.nameOf(player);
    }

    /* What the command prints */

    /** The name of the mod in gold, a space and the text in the given colour. */
    private static ITextComponent line(TextFormatting colour, String key, Object... args) {
        var line = new TextComponentString("");
        line.appendSibling(new TextComponentTranslation(PREFIX_KEY).setStyle(style(TextFormatting.GOLD)));
        line.appendSibling(new TextComponentString(" "));
        line.appendSibling(new TextComponentTranslation(key, args).setStyle(style(colour)));
        return line;
    }

    private static Style style(TextFormatting colour) {
        return new Style().setColor(colour);
    }

    /** A message in red that tells the sender why nothing happened. */
    private void fail(ICommandSender sender, String key, Object... args) {
        sender.sendMessage(line(TextFormatting.RED, key, args));
    }

    /** An unknown sub-command, followed by the list of all of them. */
    private void unknownAction(ICommandSender sender, String action) {
        fail(sender, ERROR_PREFIX + "unknown_action", action);
        sendHelp(sender, null);
    }

    /** A sub-command that is missing an argument, followed by how it is used. */
    private void missingArgument(ICommandSender sender, String name) {
        fail(sender, ERROR_PREFIX + "missing_argument");
        sendUsage(sender, name);
    }

    private void sendUsage(ICommandSender sender, String name) {
        sender.sendMessage(line(TextFormatting.GRAY, ERROR_PREFIX + "usage",
            new TextComponentTranslation(USAGE_PREFIX + name).setStyle(style(TextFormatting.YELLOW))
        ));
    }

    /** Whether there is help for the sub-command, which {@code admin} is one of. */
    private static boolean isAction(String name) {
        return ADMIN.equals(name) || Arrays.asList(ACTIONS).contains(name);
    }

    /** The list of all sub-commands, or the help of one of them. */
    private void sendHelp(ICommandSender sender, @Nullable String action) {
        if (action == null) {
            var title = line(TextFormatting.YELLOW, HELP_PREFIX + "title");
            title.appendSibling(new TextComponentTranslation(HELP_PREFIX + "hint").setStyle(style(TextFormatting.GRAY
            )));
            sender.sendMessage(title);
            for (String name : ACTIONS) {
                sender.sendMessage(entry(COMMAND, name));
            }
        } else if (ADMIN.equals(action)) {
            if (!sender.canUseCommand(OP_LEVEL, getName())) {
                fail(sender, "command.appliede.team.no_permission");
                return;
            }
            sender.sendMessage(line(TextFormatting.YELLOW, USAGE_KEY + "." + ADMIN));
            for (String name : ADMIN_ACTIONS) {
                sender.sendMessage(entry(ADMIN_COMMAND, ADMIN + "." + name));
            }
        } else {
            sender.sendMessage(line(TextFormatting.YELLOW, USAGE_PREFIX + action));
            sender.sendMessage(detail(new TextComponentTranslation(HELP_PREFIX + action)));
            for (String note : notes(action)) {
                sender.sendMessage(detail(new TextComponentTranslation(note).setStyle(style(TextFormatting.ITALIC))));
            }
        }
    }

    /** A line of the list of the sub-commands: the name to click, its arguments and what it does. */
    private static ITextComponent entry(String command, String name) {
        String action = name.substring(name.lastIndexOf('.') + 1);
        boolean arguments = takesArguments(name);
        String whole = command + action + (arguments ? " " : "");

        var line = new TextComponentString("  ");
        var clickable = new TextComponentString(action);
        clickable.setStyle(style(TextFormatting.YELLOW).setClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,
                whole
            ))
        );
        line.appendSibling(clickable);
        if (arguments) {
            line.appendSibling(new TextComponentString(" "));
            line.appendSibling(new TextComponentTranslation(ARGUMENTS_PREFIX + name).setStyle(style(TextFormatting.AQUA
            )));
        }
        line.appendSibling(new TextComponentString(" - ").setStyle(style(TextFormatting.GRAY)));
        line.appendSibling(new TextComponentTranslation(HELP_PREFIX + name).setStyle(style(TextFormatting.GRAY)));
        return line;
    }

    /** The given text in gray, indented below the line it belongs to; the rest of its style is kept. */
    private static ITextComponent detail(ITextComponent text) {
        text.getStyle().setColor(TextFormatting.GRAY);
        return new TextComponentString("  ").appendSibling(text);
    }

    /** What else there is to know about a sub-command, beyond what the list says. */
    private static String[] notes(String action) {
        return switch (action) {
            case "invite" -> new String[] { HELP_PREFIX + "invite.note" };
            case "accept", "decline" -> new String[] { HELP_PREFIX + action + ".note" };
            case "members" -> new String[] { HELP_PREFIX + "members.note" };
            case "leave" -> new String[] { HELP_PREFIX + "leave.note" };
            case "kick" -> new String[] { HELP_PREFIX + "kick.note" };
            case "transfer_ownership" -> new String[] { HELP_PREFIX + "transfer_ownership.note" };
            case "settings" -> new String[] { HELP_PREFIX + "settings.note", HELP_PREFIX + "settings.note2" };
            default -> new String[0];
        };
    }

    private static boolean takesArguments(String name) {
        String action = name.substring(name.lastIndexOf('.') + 1);
        return !"members".equals(action) && !"leave".equals(action) && !"list".equals(action);
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args,
        @Nullable BlockPos pos
    ) {
        if (args.length == 1) {
            return getListOfStringsMatchingLastWord(args, "team");
        }
        if (!"team".equals(args[0])) {
            return Collections.emptyList();
        }
        if (args.length == 2) {
            var actions = new ArrayList<>(Arrays.asList(ACTIONS));
            if (sender.canUseCommand(OP_LEVEL, getName())) {
                actions.add(ADMIN);
            }
            return getListOfStringsMatchingLastWord(args, actions);
        }

        switch (args[1]) {
            case "help" -> {
                return args.length == 3 ? getListOfStringsMatchingLastWord(args, ACTIONS) : Collections.emptyList();
            }
            case "invite" -> {
                return args.length == 3
                    ? getListOfStringsMatchingLastWord(args, server.getOnlinePlayerNames())
                    : Collections.emptyList();
            }
            case "kick" -> {
                return args.length == 3
                    ? getListOfStringsMatchingLastWord(args, membersOf(sender))
                    : Collections.emptyList();
            }
            case "accept", "decline" -> {
                return args.length == 3 && sender instanceof EntityPlayerMP player
                    ? getListOfStringsMatchingLastWord(args, idsOf(Teams.invitationsOf(player.getUniqueID())))
                    : Collections.emptyList();
            }
            case "transfer_ownership" -> {
                return args.length == 3
                    ? getListOfStringsMatchingLastWord(args, membersOf(sender))
                    : Collections.emptyList();
            }
            case "settings" -> {
                if (args.length == 3) {
                    return getListOfStringsMatchingLastWord(args, SETTINGS);
                }
                return args.length == 4 ? getListOfStringsMatchingLastWord(args, BOOLEANS) : Collections.emptyList();
            }
            case ADMIN -> {
                if (!sender.canUseCommand(OP_LEVEL, getName())) {
                    return Collections.emptyList();
                }
                if (args.length == 3) {
                    return getListOfStringsMatchingLastWord(args, ADMIN_ACTIONS);
                }
                return args.length == 4
                    ? getListOfStringsMatchingLastWord(args, server.getOnlinePlayerNames())
                    : Collections.emptyList();
            }
            default -> {
                return Collections.emptyList();
            }
        }
    }

    /** The names of the members of the team of the sender, which is what {@code kick} and the handover take. */
    private List<String> membersOf(ICommandSender sender) {
        if (!(sender instanceof EntityPlayerMP player)) {
            return Collections.emptyList();
        }
        Team team = TeamManager.teamOf(player.getUniqueID());
        if (team == null) {
            return Collections.emptyList();
        }
        var names = new ArrayList<String>();
        for (UUID member : team.getMembers()) {
            names.add(nameOf(member));
        }
        return names;
    }

}
