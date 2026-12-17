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
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;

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
            sender.sendMessage(Component.text("Only players can use this command", NamedTextColor.RED));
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
                sender.sendMessage(Component.text("Choose basic, flame, heart, rainbow, strobe, or off.", NamedTextColor.GRAY));
                yield null;
            }
        };

        if (type.equalsIgnoreCase("off"))
        {
            trailer.removeTrail(player.getUniqueId());
            sender.sendMessage(Component.text("Your trail has been disabled.", NamedTextColor.GRAY));
        }
        else if (trail != null)
        {
            trailer.addTrail(trail);
            sender.sendMessage(Component.text("Your " + type.toLowerCase(Locale.ROOT) + " trail is now active.", NamedTextColor.GREEN));
        }
    }
}
