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
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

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
            sender.sendPlainMessage("Only players can use jump pads.");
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
            sender.sendPlainMessage("Velocity must be greater than 0 and no more than 10.");
            return;
        }

        final PadType padType;
        try
        {
            padType = PadType.valueOf(type.toUpperCase(java.util.Locale.ROOT));
        }
        catch (IllegalArgumentException exception)
        {
            sender.sendPlainMessage("Choose normal, sides, all, extreme, space_cadet, or off.");
            return;
        }

        fossil.getPadHolder().addPad(player, new BouncyPad(velocity, padType));
        sender.sendPlainMessage("Your " + type.toLowerCase(java.util.Locale.ROOT) + " jump pad is active.");
    }
}
