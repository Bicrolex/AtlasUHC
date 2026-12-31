package com.roccolanciotti.uhc.command;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameState;
import com.roccolanciotti.uhc.settings.GameSettings;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.team.Team;
import com.roccolanciotti.uhc.util.Messages;
import com.roccolanciotti.uhc.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.audience.Audience;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class TeamActions {
   private TeamActions() {
   }

   /**
    * Randomizador (solo desde la brújula / Host Menu): reparte en equipos nuevos a los que no tienen equipo.
    * Nunca desarma ni completa equipos que ya existen.
    */
   public static void randomize(UHCPlugin plugin, CommandSender sender) {
      Messages m = plugin.messages();
      if (!sender.hasPermission("uhc.admin")) {
         m.send(sender, "no-permission");
      } else if (plugin.game().state() != GameState.LOBBY) {
         m.send(sender, "team.randomize-lobby-only");
      } else if ("CAPTAINS".equals(plugin.game().settings().choice(Options.TEAM_MODE))) {
         sender.sendMessage(Text.parse(m.raw("prefix") + "<red>En modo Capitanes los equipos se arman con la elección de capitanes."));
      } else {
         GameSettings s = plugin.game().settings();
         List<UUID> ids = new ArrayList<>();
         for (Player p : Bukkit.getOnlinePlayers()) {
            if (!plugin.game().isStaffSpectator(p.getUniqueId()) && !plugin.vanish().isVanished(p)) {
               ids.add(p.getUniqueId());
            }
         }

         int n = plugin.teams().randomizeFree(s.choice(Options.TEAM_MODE), s.integer(Options.TEAM_SIZE), ids);
         if (n == 0) {
            m.send(sender, "team.randomize-remaining-none");
         } else {
            m.broadcast("team.randomized-remaining", "count", String.valueOf(n), "player", sender.getName());
            list(plugin, Bukkit.getServer());
         }
      }
   }

   /** Mezcla solo a los conectados que no tienen equipo (los equipos ya armados se mantienen). */
   public static void randomizeRemaining(UHCPlugin plugin, CommandSender sender) {
      Messages m = plugin.messages();
      if (!sender.hasPermission("uhc.admin")) {
         m.send(sender, "no-permission");
      } else if (plugin.game().state() != GameState.LOBBY) {
         m.send(sender, "team.randomize-lobby-only");
      } else {
         GameSettings s = plugin.game().settings();
         List<UUID> ids = new ArrayList<>();
         for (Player p : Bukkit.getOnlinePlayers()) {
            if (!plugin.game().isStaffSpectator(p.getUniqueId()) && !plugin.vanish().isVanished(p)) {
               ids.add(p.getUniqueId());
            }
         }

         int n = plugin.teams().fillRemaining(s.choice(Options.TEAM_MODE), s.integer(Options.TEAM_SIZE), ids);
         if (n == 0) {
            m.send(sender, "team.randomize-remaining-none");
         } else {
            m.broadcast("team.randomized-remaining", "count", String.valueOf(n), "player", sender.getName());
            list(plugin, Bukkit.getServer());
         }
      }
   }

   public static void list(UHCPlugin plugin, Audience to) {
      Messages m = plugin.messages();
      if (plugin.teams().teams().isEmpty()) {
         to.sendMessage(m.prefixed("team.list-empty"));
      } else {
         to.sendMessage(m.prefixed("team.list-header", "count", String.valueOf(plugin.teams().teams().size())));

         for (Team t : plugin.teams().teams()) {
            String line = m.raw("team.list-line").replace("{tag}", t.miniTag());
            to.sendMessage(Text.parse(m.fill(line, "players", String.join(", ", plugin.teams().memberNames(t)))));
         }
      }
   }
}
