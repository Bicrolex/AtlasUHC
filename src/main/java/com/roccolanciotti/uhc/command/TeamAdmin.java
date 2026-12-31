package com.roccolanciotti.uhc.command;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameState;
import com.roccolanciotti.uhc.game.PlayerData;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.team.Team;
import com.roccolanciotti.uhc.team.TeamManager;
import com.roccolanciotti.uhc.util.Messages;
import com.roccolanciotti.uhc.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/**
 * Borrar equipos y armar/mover equipos (también con la partida empezada).
 * /team eliminar [equipo|jugador]  — el líder borra el suyo en el lobby; el staff cualquiera, cuando sea.
 * /team juntar <j1> <j2> ...       — staff: si alguno ya tiene equipo, los demás entran a ese; si no, arma uno nuevo.
 * /team mover <jugador> <equipo|jugador> — staff: pasa a un jugador a otro equipo.
 */
public final class TeamAdmin {
   public static final List<String> DELETE = List.of("eliminar", "borrar", "disolver", "delete", "disband");
   public static final List<String> GROUP = List.of("juntar", "unir", "armar", "group");
   public static final List<String> MOVE = List.of("mover", "move");

   private TeamAdmin() {
   }

   public static boolean handles(String sub) {
      return DELETE.contains(sub) || GROUP.contains(sub) || MOVE.contains(sub);
   }

   public static void run(UHCPlugin plugin, Player p, String sub, String[] args) {
      if (DELETE.contains(sub)) {
         delete(plugin, p, args.length > 1 ? args[1] : null);
      } else if (!p.hasPermission("uhc.admin")) {
         plugin.messages().send(p, "no-permission");
      } else if (GROUP.contains(sub)) {
         group(plugin, p, args);
      } else {
         move(plugin, p, args);
      }
   }

   private static boolean lobby(UHCPlugin plugin) {
      return plugin.game().state() == GameState.LOBBY;
   }

   /** Equipo por id, nombre de equipo o nombre de un jugador del equipo. */
   public static Team resolve(UHCPlugin plugin, String raw) {
      if (raw == null) {
         return null;
      }

      TeamManager tm = plugin.teams();
      try {
         Team byId = tm.byId(Integer.parseInt(raw));
         if (byId != null) {
            return byId;
         }
      } catch (NumberFormatException ignored) {
      }

      for (Team t : tm.teams()) {
         if (t.name().equalsIgnoreCase(raw)) {
            return t;
         }
      }

      UUID u = player(plugin, raw);
      return u == null ? null : tm.teamOf(u);
   }

   public static UUID player(UHCPlugin plugin, String name) {
      Player online = Bukkit.getPlayerExact(name);
      if (online != null) {
         return online.getUniqueId();
      }

      for (PlayerData d : plugin.game().participants()) {
         if (d.name().equalsIgnoreCase(name)) {
            return d.uuid();
         }
      }

      for (OfflinePlayer op : Bukkit.getOfflinePlayers()) {
         if (name.equalsIgnoreCase(op.getName())) {
            return op.getUniqueId();
         }
      }

      return null;
   }

   /** null = puede borrar; si no, clave del mensaje de error. */
   public static String deleteDeny(UHCPlugin plugin, Player p, Team t) {
      if (t == null) {
         return "team.no-team";
      } else if (p.hasPermission("uhc.admin")) {
         return null;
      } else if (!p.getUniqueId().equals(t.leader())) {
         return "team.not-leader";
      } else {
         return lobby(plugin) ? null : "team.locked";
      }
   }

   public static void delete(UHCPlugin plugin, Player p, String target) {
      Messages m = plugin.messages();
      Team t = target == null ? plugin.teams().teamOf(p.getUniqueId()) : resolve(plugin, target);
      if (target != null && !p.hasPermission("uhc.admin")) {
         m.send(p, "no-permission");
         return;
      }

      if (target != null && t == null) {
         m.send(p, "team.admin-not-found", "team", target);
         return;
      }

      String deny = deleteDeny(plugin, p, t);
      if (deny != null) {
         m.send(p, deny);
         return;
      }

      doDelete(plugin, p, t);
   }

   public static void doDelete(UHCPlugin plugin, Player by, Team t) {
      Messages m = plugin.messages();
      String tag = t.miniTag();
      List<UUID> members = new ArrayList<>(t.members());
      plugin.teams().disband(t, !lobby(plugin));
      for (UUID u : members) {
         Player member = Bukkit.getPlayer(u);
         if (member != null) {
            member.sendMessage(Text.parse(m.fill(m.raw("prefix"))).append(Text.parse(m.raw("team.deleted-member").replace("{tag}", tag).replace("{player}", by.getName()))));
         }
      }

      if (!members.contains(by.getUniqueId())) {
         by.sendMessage(Text.parse(m.fill(m.raw("prefix"))).append(Text.parse(m.raw("team.deleted").replace("{tag}", tag))));
      }
   }

   private static void group(UHCPlugin plugin, Player p, String[] args) {
      Messages m = plugin.messages();
      if (args.length < 3) {
         m.send(p, "usage.team-group");
         return;
      }

      List<UUID> ids = new ArrayList<>();
      Team named = null;
      for (int i = 1; i < args.length; i++) {
         UUID u = player(plugin, args[i]);
         if (u == null) {
            // también se puede nombrar un equipo (id o nombre): /team juntar <jugador> <equipo>
            Team t = resolve(plugin, args[i]);
            if (t != null) {
               named = t;
               continue;
            }

            m.send(p, "team.admin-player-not-found", "player", args[i]);
            return;
         }

         if (!ids.contains(u)) {
            ids.add(u);
         }
      }

      if (!lobby(plugin)) {
         for (UUID u : ids) {
            if (plugin.game().data(u) == null) {
               m.send(p, "team.admin-not-playing", "player", Bukkit.getOfflinePlayer(u).getName());
               return;
            }
         }
      }

      ensureTeamMode(plugin, p);
      // Si alguno ya tiene equipo (o se nombró uno), los demás se pasan a ESE equipo: no se crea uno nuevo.
      Team target = named;
      if (target == null) {
         for (UUID u : ids) {
            Team t = plugin.teams().teamOf(u);
            if (t != null && (target == null || t.size() > target.size())) {
               target = t;
            }
         }
      }

      if (target != null) {
         for (UUID u : ids) {
            if (!target.members().contains(u)) {
               plugin.teams().move(u, target);
            }
         }

         // equipo armado de nuevo: color nuevo al azar que no use ningún otro equipo
         target.setColor(plugin.teams().freeColor(target));
         plugin.teams().touch();
         announce(plugin, target, "team.moved", p);
         return;
      }

      if (ids.size() < 2) {
         m.send(p, "usage.team-group");
         return;
      }

      Team t = plugin.teams().group(ids);
      announce(plugin, t, "team.grouped", p);
   }

   private static void move(UHCPlugin plugin, Player p, String[] args) {
      Messages m = plugin.messages();
      if (args.length < 3) {
         m.send(p, "usage.team-move");
         return;
      }

      UUID who = player(plugin, args[1]);
      if (who == null) {
         m.send(p, "team.admin-player-not-found", "player", args[1]);
         return;
      }

      if (!lobby(plugin) && plugin.game().data(who) == null) {
         m.send(p, "team.admin-not-playing", "player", args[1]);
         return;
      }

      Team to = resolve(plugin, args[2]);
      if (to == null) {
         m.send(p, "team.admin-not-found", "team", args[2]);
         return;
      }

      ensureTeamMode(plugin, p);
      plugin.teams().move(who, to);
      announce(plugin, to, "team.moved", p);
   }

   /** En FFA (o RANDOM sin mezclar) armar equipos a mano pasa el modo a CHOSEN (si no, al empezar se borrarían). */
   private static void ensureTeamMode(UHCPlugin plugin, Player by) {
      String mode = plugin.game().settings().choice(Options.TEAM_MODE);
      if (lobby(plugin) && (mode.equals("FFA") || mode.equals("RANDOM") && !plugin.teams().randomized())) {
         plugin.settings().change(Options.TEAM_MODE, by, st -> st.set(Options.TEAM_MODE, "CHOSEN"));
         plugin.messages().send(by, "team.mode-to-chosen");
      }
   }

   private static void announce(UHCPlugin plugin, Team t, String key, Player by) {
      Messages m = plugin.messages();
      String line = m.raw(key).replace("{tag}", t.miniTag());
      line = m.fill(line, "players", String.join(", ", plugin.teams().memberNames(t)), "player", by.getName());
      by.sendMessage(Text.parse(m.fill(m.raw("prefix"))).append(Text.parse(line)));
      for (UUID u : t.members()) {
         Player member = Bukkit.getPlayer(u);
         if (member != null && !member.equals(by)) {
            member.sendMessage(Text.parse(m.fill(m.raw("prefix"))).append(Text.parse(line)));
         }
      }
   }

   public static List<String> complete(UHCPlugin plugin, String[] args) {
      String sub = args[0].toLowerCase(Locale.ROOT);
      List<String> names = new ArrayList<>(Bukkit.getOnlinePlayers().stream().map(Player::getName).toList());
      if (DELETE.contains(sub) && args.length == 2) {
         List<String> out = new ArrayList<>();
         for (Team t : plugin.teams().teams()) {
            out.add(t.name().replace(' ', '_').contains("_") ? String.valueOf(t.id()) : t.name());
         }

         out.addAll(names);
         return UhcCommand.filter(out, args[1]);
      } else if (GROUP.contains(sub) || MOVE.contains(sub)) {
         return UhcCommand.filter(names, args[args.length - 1]);
      } else {
         return List.of();
      }
   }
}
