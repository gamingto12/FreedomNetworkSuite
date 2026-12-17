/*
 * This file is part of FreedomNetworkSuite - https://github.com/SimplexDevelopment/FreedomNetworkSuite
 * Copyright (C) 2023 Simplex Development and contributors
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package fns.cladis.command;

import fns.cladis.Cladis;
import fns.cladis.LuckPermsLink;
import fns.patchwork.base.Shortcuts;
import fns.patchwork.command.Commander;
import fns.patchwork.command.annotation.Base;
import fns.patchwork.command.annotation.Completion;
import fns.patchwork.command.annotation.Info;
import fns.patchwork.command.annotation.Permissive;
import fns.patchwork.command.annotation.Subcommand;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.luckperms.api.model.group.Group;
import net.luckperms.api.model.user.User;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

@Info(
    name = "modstaff",
    description = "Mod a player.",
    usage = """
            /modstaff
            /modstaff info <player>
            /modstaff <add | remove> <player> <group>
            /modstaff <promote | demote> <player>
            """,
    aliases = {"ms", "saconfig", "adminlist", "al"}
)
@Permissive(perm = "cladis.modstaff")
@Completion(index = 0, args = {"info", "add", "remove", "promote", "demote"})
@Completion(index = 1, args = {"%player%"})
@Completion(index = 2, args = {"<group>"})
public class ModStaffCommand extends Commander
{

    public static final Component USER_NOT_FOUND = Component.text("That user does not exist!", NamedTextColor.RED);

    /**
     * Initializes this command object. The provided {@link JavaPlugin} should be the plugin which contains the
     * command.
     * <p>
     * This constructor will automatically register all subcommands and completions for this command. It will also
     * automatically infer all required information from the provided {@link Info} and {@link Permissive} annotations.
     *
     * @param plugin The plugin which contains this command.
     */
    public ModStaffCommand(@NotNull final JavaPlugin plugin)
    {
        super(plugin);
    }

    @Base
    public void base(final CommandSender sender)
    {
        final LuckPermsLink luckPerms = getLuckPermsLink();
        final List<String> staff = getPlugin().getServer().getOnlinePlayers()
                                              .stream()
                                              .filter(player -> luckPerms.isAdmin(player.getUniqueId()))
                                              .map(player -> luckPerms.getPrimaryGroup(player.getUniqueId())
                                                                      .map(Group::getName)
                                                                      .map(name -> "[" + name + "] " + player.getName())
                                                                      .orElse(player.getName()))
                                              .toList();

        sender.sendMessage(Component.text(staff.isEmpty() ? "No staff are online." : String.join(", ", staff), NamedTextColor.GOLD));
    }

    @Subcommand(permission = "cladis.modstaff.info", args = {String.class, Player.class},
        literalIndex = 0, literals = {"info"})
    public void info(final CommandSender sender, final String info, final Player player)
    {
        if (!info.equalsIgnoreCase("info"))
            return;

        final LuckPermsLink luckPerms = getLuckPermsLink();
        final Optional<User> user = luckPerms.getUser(player.getUniqueId());
        final Optional<Group> primaryGroup = luckPerms.getPrimaryGroup(player.getUniqueId());

        if (user.isEmpty() || primaryGroup.isEmpty())
        {
            sender.sendMessage(USER_NOT_FOUND);
            return;
        }

        sender.sendMessage(Component.text("Player: " + player.getName()
            + "\nUUID: " + user.get().getUniqueId()
            + "\nRank: " + primaryGroup.get().getName(), NamedTextColor.GRAY));
    }

    @Subcommand(permission = "cladis.modstaff.modify", args = {String.class, Player.class, String.class},
        literalIndex = 0, literals = {"add", "remove"})
    public void modify(final CommandSender sender, final String arg, final Player target, final String group)
    {
        if (!arg.equalsIgnoreCase("add") && !arg.equalsIgnoreCase("remove"))
        {
            sender.sendMessage(Component.text("Invalid argument!", NamedTextColor.RED));
            return;
        }

        final LuckPermsLink luckPerms = getLuckPermsLink();
        final Group targetGroup = luckPerms.getGroup(group).orElse(null);
        if (targetGroup == null)
        {
            sender.sendMessage(Component.text("That group does not exist!", NamedTextColor.RED));
            return;
        }

        if (!canModifyTo(sender, targetGroup, luckPerms))
            return;

        final UUID playerUUID = target.getUniqueId();
        final boolean adding = arg.equalsIgnoreCase("add");
        final var update = adding
            ? luckPerms.addGroup(playerUUID, targetGroup)
            : luckPerms.removeGroup(playerUUID, targetGroup);

        luckPerms.respondWhenComplete(update, sender, () ->
            sender.sendMessage(Component.text((adding ? "Added " : "Removed ") + target.getName() + " " + (adding ? "to " : "from ")
                + targetGroup.getName(), NamedTextColor.GREEN)));
    }

    @Subcommand(permission = "cladis.modstaff.track", args = {String.class, Player.class},
        literalIndex = 0, literals = {"promote", "demote"})
    public void track(final CommandSender sender, final String arg, final Player target)
    {
        if (!arg.equalsIgnoreCase("promote") && !arg.equalsIgnoreCase("demote"))
            return;

        final LuckPermsLink luckPerms = getLuckPermsLink();
        final UUID playerUUID = target.getUniqueId();
        final Group primary = luckPerms.getPrimaryGroup(playerUUID).orElse(null);
        if (primary == null)
        {
            sender.sendMessage(USER_NOT_FOUND);
            return;
        }

        final List<Group> rankedGroups = luckPerms.getRankedGroups();
        final int currentIndex = IntStream.range(0, rankedGroups.size())
            .filter(index -> rankedGroups.get(index).getName().equalsIgnoreCase(primary.getName()))
            .findFirst()
            .orElse(-1);
        if (currentIndex < 0)
        {
            sender.sendMessage(Component.text("The player's rank has no configured LuckPerms weight.", NamedTextColor.RED));
            return;
        }

        final int nextIndex = currentIndex + (arg.equalsIgnoreCase("promote") ? 1 : -1);
        if (nextIndex < 0 || nextIndex >= rankedGroups.size())
        {
            sender.sendMessage(Component.text((arg.equalsIgnoreCase("promote")
                ? "That user is already at the highest rank!"
                : "That user is already at the lowest rank!"), NamedTextColor.RED));
            return;
        }

        final Group nextGroup = rankedGroups.get(nextIndex);
        if (!canModifyTo(sender, nextGroup, luckPerms))
            return;

        luckPerms.respondWhenComplete(luckPerms.changePrimaryGroup(playerUUID, nextGroup), sender, () ->
            sender.sendMessage(Component.text(((arg.equalsIgnoreCase("promote") ? "Promoted " : "Demoted ")
                + target.getName() + " to " + nextGroup.getName()), NamedTextColor.GREEN)));
    }

    private boolean canModifyTo(final CommandSender sender, final Group targetGroup, final LuckPermsLink luckPerms)
    {
        if (!(sender instanceof Player staffMember))
            return true;

        final Optional<Group> staffGroup = luckPerms.getPrimaryGroup(staffMember.getUniqueId());
        if (staffGroup.isEmpty())
        {
            sender.sendMessage(Component.text("Unable to determine your LuckPerms rank.", NamedTextColor.GRAY));
            return false;
        }

        final var staffWeight = luckPerms.getRankWeight(staffGroup.get());
        final var targetWeight = luckPerms.getRankWeight(targetGroup);
        if (staffWeight.isEmpty() || targetWeight.isEmpty())
        {
            sender.sendMessage(Component.text("Configure a LuckPerms weight for every rank except the default group.", NamedTextColor.RED));
            return false;
        }

        if (staffWeight.getAsInt() <= targetWeight.getAsInt())
        {
            sender.sendMessage(Component.text("You cannot modify a player to a rank equal to or higher than yourself!", NamedTextColor.RED));
            return false;
        }

        return true;
    }

    private LuckPermsLink getLuckPermsLink()
    {
        return Shortcuts.provideModule(Cladis.class).getLuckPermsLink();
    }
}
