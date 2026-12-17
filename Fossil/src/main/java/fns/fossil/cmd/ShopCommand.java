package fns.fossil.cmd;

import fns.fossil.Fossil;
import fns.fossil.shop.Shoppe;
import fns.patchwork.base.Shortcuts;
import fns.patchwork.command.Commander;
import fns.patchwork.command.annotation.Base;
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

@Info(name = "shop", description = "Browse and buy cosmetic trails.",
    usage = "/shop [buy <trail>]", aliases = {"fossilshop"})
@Permissive(perm = "fossil.shop")
@Completion(index = 0, args = {"buy"})
@Completion(index = 1, args = {"basic", "flame", "heart", "rainbow", "strobe"})
public final class ShopCommand extends Commander
{
    public ShopCommand(@NotNull final JavaPlugin plugin)
    {
        super(plugin);
    }

    @Subcommand(permission = "fossil.shop", args = {String.class, String.class},
        literalIndex = 0, literals = {"buy"})
    public void buy(final CommandSender sender, final String action, final String item)
    {
        if (!(sender instanceof Player player))
        {
            sender.sendMessage(Component.text("Only players can use the shop.", NamedTextColor.RED));
            return;
        }

        final Shoppe shop = Shortcuts.provideModule(Fossil.class).getShop();
        sender.sendMessage(shop.buyTrail(player, item));
    }

    @Base
    public void showShop(final CommandSender sender)
    {
        sender.sendMessage(Component.text("Trails cost " + Shoppe.TRAIL_PRICE
            + " coins. Use /shop buy <basic|flame|heart|rainbow|strobe>.", NamedTextColor.GREEN));
    }
}
