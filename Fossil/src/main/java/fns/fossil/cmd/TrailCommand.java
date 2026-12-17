package fns.fossil.cmd;

import fns.fossil.Fossil;
import fns.fossil.trail.types.BasicTrail;
import fns.fossil.trail.types.FlameTrail;
import fns.fossil.trail.types.HeartTrail;
import fns.fossil.trail.types.RainbowTrail;
import fns.fossil.trail.types.StrobeTrail;
import fns.patchwork.base.Shortcuts;
import fns.patchwork.command.Commander;
import fns.patchwork.command.annotation.Completion;
import fns.patchwork.command.annotation.Info;
import fns.patchwork.command.annotation.Permissive;
import fns.patchwork.command.annotation.Subcommand;
import org.bukkit.Color;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

@Info(name = "trail", description = "Choose or disable your particle trail.",
    usage = "/trail <basic|flame|heart|rainbow|strobe|off>")
@Permissive(perm = "fossil.trail")
@Completion(index = 0, args = {"basic", "flame", "heart", "rainbow", "strobe", "off"})
public final class TrailCommand extends Commander
{
    public TrailCommand(@NotNull final JavaPlugin plugin)
    {
        super(plugin);
    }

    @Subcommand(permission = "fossil.trail", args = {String.class})
    public void setTrail(final CommandSender sender, final String type)
    {
        if (!(sender instanceof Player player))
        {
            sender.sendPlainMessage("Only players can use trails.");
            return;
        }

        final Fossil fossil = Shortcuts.provideModule(Fossil.class);
        final var trailer = fossil.getTrailer();
        final var trail = switch (type.toLowerCase(java.util.Locale.ROOT))
        {
            case "basic" -> new BasicTrail(player);
            case "flame" -> new FlameTrail(player);
            case "heart" -> new HeartTrail(player);
            case "rainbow" -> new RainbowTrail(player);
            case "strobe" -> new StrobeTrail(player, Color.AQUA, Color.FUCHSIA);
            case "off" -> null;
            default -> {
                sender.sendPlainMessage("Choose basic, flame, heart, rainbow, strobe, or off.");
                yield null;
            }
        };

        if (type.equalsIgnoreCase("off"))
        {
            trailer.removeTrail(player.getUniqueId());
            sender.sendPlainMessage("Your trail has been disabled.");
        }
        else if (trail != null)
        {
            trailer.addTrail(trail);
            sender.sendPlainMessage("Your " + type.toLowerCase(java.util.Locale.ROOT) + " trail is now active.");
        }
    }
}
