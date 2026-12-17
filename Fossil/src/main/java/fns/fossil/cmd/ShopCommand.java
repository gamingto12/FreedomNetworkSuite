package fns.fossil.cmd;

import fns.fossil.shop.Shoppe;
import fns.patchwork.base.Shortcuts;
import fns.patchwork.command.Commander;
import fns.patchwork.command.annotation.Base;
import fns.patchwork.command.annotation.Completion;
import fns.patchwork.command.annotation.Info;
import fns.patchwork.command.annotation.Permissive;
import fns.patchwork.command.annotation.Subcommand;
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
            sender.sendPlainMessage("Only players can use the shop.");
            return;
        }

        final Shoppe shop = Shortcuts.provideModule(fns.fossil.Fossil.class).getShop();
        sender.sendPlainMessage(shop.buyTrail(player, item));
    }

    @Base
    public void showShop(final CommandSender sender)
    {
        sender.sendPlainMessage("Trails cost " + Shoppe.TRAIL_PRICE
            + " coins. Use /shop buy <basic|flame|heart|rainbow|strobe>.");
    }
}
