package com.roccolanciotti.uhc.command;

import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.jetbrains.annotations.NotNull;

public final class WorldCommand implements CommandExecutor, TabCompleter {
   private final UhcCommand uhc;

   public WorldCommand(UhcCommand uhc) {
      this.uhc = uhc;
   }

   public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
      if (!sender.hasPermission("uhc.admin")) {
         return this.uhc.onCommand(sender, command, label, new String[]{"world"});
      } else {
         String[] full = new String[args.length + 1];
         full[0] = "world";
         System.arraycopy(args, 0, full, 1, args.length);
         return this.uhc.onCommand(sender, command, label, full);
      }
   }

   public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
      String[] full = new String[args.length + 1];
      full[0] = "world";
      System.arraycopy(args, 0, full, 1, args.length);
      return this.uhc.onTabComplete(sender, command, alias, full);
   }
}
