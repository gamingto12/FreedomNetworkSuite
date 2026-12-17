package fns.fossil.cmd;

import fns.fossil.Fossil;
import fns.fossil.bouncypads.BouncyPad;
import fns.fossil.bouncypads.PadType;
import fns.patchwork.base.Shortcuts;
import fns.patchwork.command.Commander;
import fns.patchwork.command.annotation.Completion;
import fns.patchwork.command.annotation.Info;
import fns.patchwork.command.annotation.Permissive;
import fns.patchwork.command.annotation.Subcommand;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;

@Info(name = "jumppad", description = "Enable or disable your wool jump pad.",
    usage = "/jumppad <normal|sides|all|extreme|space_cadet|off> [velocity]")
@Permissive(perm = "fossil.jumppad")
@Completion(index = 0, args = {"normal", "sides", "all", "extreme", "space_cadet", "off"})
public final class JumpPadCommand extends Commander
{
    public JumpPadCommand(@NotNull final JavaPlugin plugin)
    {
        super(plugin);
    }

    @Subcommand(permission = "fossil.jumppad", args = {String.class})
    public void configure(final CommandSender sender, final String type)
    {
        configure(sender, type, 1.1);
    }

    @Subcommand(permission = "fossil.jumppad", args = {String.class, Double.class})
    public void configure(final CommandSender sender, final String type, final double velocity)
    {
        if (!(sender instanceof Player player))
        {
            sender.sendMessage(Component.text("Only players can use this command", NamedTextColor.RED));
            return;
        }

        final Fossil fossil = Shortcuts.provideModule(Fossil.class);
        if (type.equalsIgnoreCase("off"))
        {
            fossil.getPadHolder().removePad(player);
            sender.sendPlainMessage("Your jump pad has been disabled.");
            return;
        }
        if (!Double.isFinite(velocity) || velocity <= 0 || velocity > 10)
        {
            sender.sendMessage(Component.text("Velocity must be greater than 0 and no more than 10.", NamedTextColor.GRAY));
            return;
        }

        final PadType padType;
        try
        {
            padType = PadType.valueOf(type.toUpperCase(java.util.Locale.ROOT));
        }
        catch (IllegalArgumentException exception)
        {
            sender.sendMessage(Component.text("Choose normal, sides, all, extreme, space_cadet, or off.", NamedTextColor.GRAY));
            return;
        }

        fossil.getPadHolder().addPad(player, new BouncyPad(velocity, padType));
        sender.sendMessage(Component.text("Your " + type.toLowerCase(Locale.ROOT) + " jump pad is active.", NamedTextColor.GREEN));
    }
}
