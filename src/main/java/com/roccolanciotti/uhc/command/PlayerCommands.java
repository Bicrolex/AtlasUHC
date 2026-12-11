package com.roccolanciotti.uhc.command;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameState;
import com.roccolanciotti.uhc.gui.ConfigMenu;
import com.roccolanciotti.uhc.gui.CraftMenu;
import com.roccolanciotti.uhc.gui.CustomRecipesMenu;
import com.roccolanciotti.uhc.gui.InventoryViewMenu;
import com.roccolanciotti.uhc.gui.ScenariosMenu;
import com.roccolanciotti.uhc.gui.TeamMenu;
import com.roccolanciotti.uhc.listener.ChatListener;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.team.Team;
import com.roccolanciotti.uhc.util.Messages;
import com.roccolanciotti.uhc.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class PlayerCommands implements CommandExecutor, TabCompleter {
   private final UHCPlugin plugin;
   private final ChatListener chat;

   public PlayerCommands(UHCPlugin plugin, ChatListener chat) {
      this.plugin = plugin;
      this.chat = chat;
   }

   public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
      Messages m = this.plugin.messages();
      String name = command.getName().toLowerCase(Locale.ROOT);
      if (name.equals("team") && args.length > 0 && List.of("randomize", "random", "mezclar").contains(args[0].toLowerCase(Locale.ROOT))) {
         if (args.length > 1 && List.of("faltan", "resto", "remaining", "rest").contains(args[1].toLowerCase(Locale.ROOT))) {
            TeamActions.randomizeRemaining(this.plugin, sender);
         } else {
            TeamActions.randomize(this.plugin, sender);
         }

         return true;
      } else if (sender instanceof Player p) {
         switch (name) {
            case "config":
               new ConfigMenu(this.plugin, p, null, false).open();
               break;
            case "scenarios":
               new ScenariosMenu(this.plugin, p, null, false).open();
               break;
            case "teammsg":
               // /teammsg <mensaje> · /teammsg chat [enabled|disabled] (cambia el chat por defecto)
               if (args.length == 0) {
                  m.send(p, "usage.tc");
               } else if (args[0].equalsIgnoreCase("chat")) {
                  String mode = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "";
                  this.channel(p, switch (mode) {
                     case "enabled", "on", "equipo", "team" -> new String[]{"equipo"};
                     case "disabled", "off", "general", "global" -> new String[]{"general"};
                     default -> new String[0];
                  });
               } else {
                  this.chat.sendTeam(p, String.join(" ", args));
               }
               break;
            case "team":
               this.team(p, args);
               break;
            case "ti":
               if (args.length > 0 && !args[0].equalsIgnoreCase(p.getName())) {
                  this.viewInventory(p, args[0], true);
               } else {
                  this.plugin.scenarios().backpacks().open(p);
               }
               break;
            case "kt":
               this.topKills(p, args.length > 0 ? args[0] : null);
               break;
            case "stats":
               if (this.plugin.stats() != null) {
                  this.plugin.stats().command(p, args);
               }
               break;
            case "c":
               // /c: cambia entre chat de equipo y chat general
               this.channel(p, new String[0]);
               break;
            case "coords":
               this.teamLocation(p, args);
               break;
            case "dis":
               this.plugin.disenchant().handle(p);
               break;
            case "jugar":
               this.plugin.game().playCommand(p);
               break;
            case "espectar":
               this.plugin.game().spectateCommand(p);
               break;
            case "inv":
               if (args.length == 0) {
                  m.send(p, "usage.inv");
               } else {
                  this.viewInventory(p, args[0], false);
               }
               break;
            case "arena":
            case "practice":
               this.plugin.arena().handleCommand(p, args);
               break;
            case "craft":
            case "crafts":
            case "crafteos":
               if (args.length > 0) {
                  String sub = args[0].toLowerCase(Locale.ROOT);
                  if (List.of("bench", "table", "mesa", "virtual", "abrir", "open").contains(sub)) {
                     p.openWorkbench(null, true);
                     return true;
                  }

                  if (List.of("editor", "recipes", "recetas", "admin").contains(sub) && p.hasPermission("uhc.admin")) {
                     new CustomRecipesMenu(this.plugin, p, null).open();
                     return true;
                  }
               }

               String filter = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : null;
               new CraftMenu(this.plugin, p, null, filter).open();
               break;
            default:
               return false;
         }

         return true;
      } else {
         if (name.equals("team")) {
            TeamActions.list(this.plugin, sender);
         } else {
            m.send(sender, "player-only");
         }

         return true;
      }
   }

   /** /kt: ranking de kills de la partida (KT = top kills). */
   private void topKills(Player p, String countArg) {
      Messages m = this.plugin.messages();
      int count = 10;
      if (countArg != null) {
         try {
            count = Math.max(1, Math.min(50, Integer.parseInt(countArg)));
         } catch (NumberFormatException ignored) {
         }
      }

      List<com.roccolanciotti.uhc.game.PlayerData> top = this.plugin.game().topKills(count);
      if (top.isEmpty()) {
         m.send(p, "kt.empty");
         return;
      }

      p.sendMessage(Text.parse(m.raw("kt.header")));
      boolean anon = this.plugin.scenarios().isEnabled("anonymous") && this.plugin.game().state().running();
      int pos = 1;
      for (com.roccolanciotti.uhc.game.PlayerData d : top) {
         String name = anon && !d.uuid().equals(p.getUniqueId()) ? this.plugin.scenarios().anonymous().disguiseName() : d.name();
         String medal = pos == 1 ? "<#FFD700>🥇" : (pos == 2 ? "<#C0C0C0>🥈" : (pos == 3 ? "<#CD7F32>🥉" : "<gray>#" + pos));
         p.sendMessage(Text.parse(m.fill(m.raw(d.alive() ? "kt.line" : "kt.line-dead"), "name", name, "kills", String.valueOf(d.kills())).replace("{pos}", medal)));
         pos++;
      }

      com.roccolanciotti.uhc.game.PlayerData own = this.plugin.game().data(p.getUniqueId());
      if (own != null) {
         p.sendMessage(Text.parse(m.fill(m.raw("kt.you"), "kills", String.valueOf(own.kills()))));
      }
   }

   /** /team estilo | color <color> | icono <ícono> | nombre <nombre> */
   private void teamStyle(Player p, String sub, String[] args) {
      Messages m = this.plugin.messages();
      Team t = this.plugin.teams().teamOf(p.getUniqueId());
      String deny = com.roccolanciotti.uhc.gui.TeamStyleMenu.denyReason(this.plugin, p, t);
      if (deny != null) {
         m.send(p, deny);
      } else if (sub.equals("estilo") || sub.equals("style") || sub.equals("personalizar") || args.length < 2) {
         new com.roccolanciotti.uhc.gui.TeamStyleMenu(this.plugin, p, null, t).open();
      } else {
         String value = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length));
         if (sub.equals("color")) {
            net.kyori.adventure.text.format.TextColor c = com.roccolanciotti.uhc.team.TeamManager.parseColor(value);
            if (c == null) {
               m.send(p, "team-style.bad-color");
            } else if (this.plugin.teams().colorUsed(c, t)) {
               m.send(p, "team-style.color-used");
            } else {
               this.plugin.teams().restyle(t, c, null, null);
               p.sendMessage(Text.parse(m.fill(m.raw("prefix"))).append(Text.parse(m.raw("team-style.changed").replace("{tag}", t.miniTag()))));
            }
         } else if (sub.equals("icono") || sub.equals("icon")) {
            String icon = value.trim();
            if (icon.isEmpty() || icon.codePointCount(0, icon.length()) > 2 || icon.matches(".*[<>&§].*")) {
               m.send(p, "team-style.bad-icon");
            } else if (this.plugin.teams().iconUsed(icon, t)) {
               m.send(p, "team-style.icon-used");
            } else if (!p.hasPermission("uhc.admin") && !this.plugin.teams().icons().contains(icon)) {
               m.send(p, "team-style.icon-not-allowed");
            } else {
               this.plugin.teams().restyle(t, null, icon, null);
               p.sendMessage(Text.parse(m.fill(m.raw("prefix"))).append(Text.parse(m.raw("team-style.changed").replace("{tag}", t.miniTag()))));
            }
         } else {
            String error = com.roccolanciotti.uhc.gui.TeamStyleMenu.rename(this.plugin, p, t, value);
            if (error != null) {
               m.send(p, error);
            } else {
               p.sendMessage(Text.parse(m.fill(m.raw("prefix"))).append(Text.parse(m.raw("team-style.changed").replace("{tag}", t.miniTag()))));
            }
         }
      }
   }

   private void viewInventory(Player p, String targetName, boolean backpack) {
      Player target = Bukkit.getPlayerExact(targetName);
      String deny = InventoryViewMenu.denyReason(this.plugin, p, target, backpack);
      if (deny != null) {
         this.plugin.messages().send(p, deny, "player", target != null ? target.getName() : targetName);
      } else {
         new InventoryViewMenu(this.plugin, p, target, backpack).open();
      }
   }

   private List<String> viewableNames(Player p) {
      List<String> out = new ArrayList<>();
      for (Player other : Bukkit.getOnlinePlayers()) {
         if (!other.equals(p) && InventoryViewMenu.denyReason(this.plugin, p, other, false) == null) {
            out.add(other.getName());
         }
      }
      return out;
   }

   private void channel(Player p, String[] args) {
      Messages m = this.plugin.messages();
      boolean wantTeam;
      if (args.length > 0) {
         String a = args[0].toLowerCase(Locale.ROOT);
         if (List.of("team", "equipo", "t", "e").contains(a)) {
            wantTeam = true;
         } else {
            if (!List.of("global", "general", "all", "g").contains(a)) {
               m.send(p, "usage.c");
               return;
            }

            wantTeam = false;
         }
      } else {
         wantTeam = !this.chat.inTeamChannel(p.getUniqueId());
      }

      if (wantTeam) {
         Team t = this.plugin.teams().teamOf(p.getUniqueId());
         if (t == null || t.size() < 2) {
            m.send(p, "team.no-team");
            return;
         }
      }

      this.chat.setTeamChannel(p, wantTeam);
      m.send(p, wantTeam ? "chat.now-team" : "chat.now-global");
   }

   private void team(Player p, String[] args) {
      Messages m = this.plugin.messages();
      String sub = args.length == 0 ? "menu" : args[0].toLowerCase(Locale.ROOT);
      if (sub.equals("modify") || sub.equals("modificar")) {
         // /team modify <name|prefix|color> <valor> (como el otro plugin)
         if (args.length < 2) {
            this.teamStyle(p, "estilo", new String[]{"estilo"});
            return;
         }

         String field = switch (args[1].toLowerCase(Locale.ROOT)) {
            case "name", "nombre" -> "nombre";
            case "prefix", "prefijo", "icon", "icono" -> "icono";
            case "color" -> "color";
            default -> "estilo";
         };
         String[] rest = new String[Math.max(1, args.length - 1)];
         rest[0] = field;
         System.arraycopy(args, 2, rest, 1, Math.max(0, args.length - 2));
         this.teamStyle(p, field, rest);
         return;
      }

      if (sub.equals("disband") || sub.equals("disolver")) {
         Team own = this.plugin.teams().teamOf(p.getUniqueId());
         if (own == null) {
            m.send(p, "team.no-team");
         } else if (!p.getUniqueId().equals(own.leader()) && !p.hasPermission("uhc.admin")) {
            p.sendMessage(Text.parse(m.raw("prefix") + "<red>No eres el lider del equipo."));
         } else if (this.plugin.game().state() != GameState.LOBBY) {
            p.sendMessage(Text.parse(m.raw("prefix") + "<red>La partida ya ha comenzado."));
         } else {
            this.plugin.teams().disband(own, false);
            p.sendMessage(Text.parse(m.raw("prefix") + "¡Tu equipo ha sido disuelto!"));
         }

         return;
      }

      if (sub.equals("menu") || sub.equals("gui")) {
         new TeamMenu(this.plugin, p, null).open();
      } else if (List.of("estilo", "style", "personalizar", "color", "icono", "icon", "nombre", "name").contains(sub)) {
         this.teamStyle(p, sub, args);
      } else if (sub.equals("list")) {
         boolean isDead = !this.plugin.game().isAlive(p.getUniqueId()) || p.getGameMode() == GameMode.SPECTATOR;
         if (!this.plugin.scenarios().isEnabled("secret-teams") || isDead && p.hasPermission("uhc.admin")) {
            TeamActions.list(this.plugin, p);
         } else {
            m.send(p, "secret-teams.team-list-disabled");
         }
      } else if (TeamAdmin.handles(sub)) {
         TeamAdmin.run(this.plugin, p, sub, args);
      } else if (sub.equals("info")) {
         Team t = this.plugin.teams().teamOf(p.getUniqueId());
         if (t == null) {
            m.send(p, "team.no-team");
            m.send(p, "usage.team");
         } else {
            String line = m.raw("team.list-line").replace("{tag}", t.miniTag());
            p.sendMessage(
               Text.parse(m.fill(m.raw("prefix"))).append(Text.parse(m.fill(line, "players", String.join(", ", this.plugin.teams().memberNames(t)))))
            );
         }
      } else {
         boolean chosen = this.plugin.game().settings().choice(Options.TEAM_MODE).equals("CHOSEN");
         boolean lobby = this.plugin.game().state() == GameState.LOBBY;
         if (chosen && lobby) {
            int maxSize = this.plugin.game().settings().integer(Options.TEAM_SIZE);
            switch (sub) {
               case "create":
                  Team t = this.plugin.teams().create(p.getUniqueId());
                  if (t == null) {
                     m.send(p, "team.already-in-team");
                  } else {
                     p.sendMessage(Text.parse(m.fill(m.raw("prefix"))).append(Text.parse(m.raw("team.created").replace("{tag}", t.miniTag()))));
                  }
                  break;
               case "invite":
                  Team tx = this.plugin.teams().teamOf(p.getUniqueId());
                  Player target = args.length > 1 ? Bukkit.getPlayerExact(args[1]) : null;
                  if (tx == null || !p.getUniqueId().equals(tx.leader())) {
                     m.send(p, "team.not-leader");
                  } else if (target != null && !target.equals(p)) {
                     if (tx.size() >= maxSize) {
                        m.send(p, "team.full");
                     } else if (this.plugin.teams().teamOf(target.getUniqueId()) != null) {
                        m.send(p, "team.target-has-team", "player", target.getName());
                     } else {
                        this.plugin.teams().invite(tx, target.getUniqueId());
                        m.send(p, "team.invited", "player", target.getName());
                        m.send(target, "team.invite-received", "player", p.getName(), "team", tx.name());
                        try {
                           target.playSound(target.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_PLING, 1.0F, 1.6F);
                        } catch (Throwable ignored) {
                        }
                     }
                  } else {
                     m.send(p, "player-not-found");
                  }
                  break;
               case "accept":
                  if (this.plugin.teams().teamOf(p.getUniqueId()) != null) {
                     m.send(p, "team.already-in-team");
                     return;
                  }

                  Team ta = this.plugin.teams().accept(p.getUniqueId(), maxSize);
                  if (ta == null) {
                     m.send(p, "team.no-invite");
                     return;
                  }

                  for (UUID u : new ArrayList<>(ta.members())) {
                     Player member = Bukkit.getPlayer(u);
                     if (member != null) {
                        m.send(member, "team.joined", "player", p.getName(), "team", ta.name());
                     }
                  }
                  break;
               case "deny":
               case "rechazar":
               case "decline":
                  if (!this.plugin.teams().hasInvite(p.getUniqueId())) {
                     m.send(p, "team.no-invite");
                     return;
                  }

                  Team from = this.plugin.teams().pendingInvite(p.getUniqueId());
                  this.plugin.teams().denyInvite(p.getUniqueId());
                  m.send(p, "team.invite-denied");
                  if (from != null && from.leader() != null && Bukkit.getPlayer(from.leader()) != null) {
                     m.send(Bukkit.getPlayer(from.leader()), "team.invite-denied-leader", "player", p.getName());
                  }
                  break;
               case "leave":
                  Team tl = this.plugin.teams().teamOf(p.getUniqueId());
                  if (tl == null) {
                     m.send(p, "team.no-team");
                     return;
                  }

                  this.plugin.teams().remove(p.getUniqueId());
                  this.chat.setTeamChannel(p, false);
                  m.send(p, "team.left", "team", tl.name());
                  break;
               default:
                  m.send(p, "usage.team");
            }
         } else {
            m.send(p, lobby ? "team.not-chosen-mode" : "team.locked");
         }
      }
   }

   /** /tl: manda tus coordenadas al equipo (con texto opcional al final). */
   private void teamLocation(Player p, String[] args) {
      org.bukkit.Location l = p.getLocation();
      Messages m = this.plugin.messages();
      String extra = args.length > 0 ? " <white>" + Text.escape(String.join(" ", args)) : "";
      String line = m.fill(m.raw("tl.format"),
         "x", String.valueOf(l.getBlockX()), "y", String.valueOf(l.getBlockY()), "z", String.valueOf(l.getBlockZ()),
         "world", p.getWorld().getName()) + extra;
      this.chat.sendTeamLine(p, line);
   }

   public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
      String name = command.getName().toLowerCase(Locale.ROOT);
      if (name.equals("c") && args.length == 1) {
         return UhcCommand.filter(List.of("equipo", "general"), args[0]);
      } else if ((name.equals("craft") || name.equals("crafts") || name.equals("crafteos")) && args.length == 1) {
         List<String> hints = new ArrayList<>(List.of("bench", "table", "mesa", "team-revive", "cristal", "golden-head", "cabeza"));
         if (sender.hasPermission("uhc.admin")) {
            hints.add("editor");
            hints.add("recipes");
         }

         return UhcCommand.filter(hints, args[0]);
      } else if ((name.equals("inv") || name.equals("ti")) && args.length == 1 && sender instanceof Player viewer) {
         return UhcCommand.filter(this.viewableNames(viewer), args[0]);
      } else if (name.equals("arena") && args.length == 1 && sender.hasPermission("uhc.admin")) {
         return UhcCommand.filter(List.of("pos1", "pos2", "set", "setspawn", "kit", "info", "borrar-area"), args[0]);
      } else if (name.equals("arena") && args.length == 2 && args[0].equalsIgnoreCase("kit") && sender.hasPermission("uhc.admin")) {
         List<String> kits = new ArrayList<>(this.plugin.kits().all().stream().map(com.roccolanciotti.uhc.kit.KitManager.Kit::name).toList());
         kits.add("clasico");
         return UhcCommand.filter(kits, args[1]);
      } else if (!name.equals("team")) {
         return List.of();
      } else if (args.length == 1) {
         List<String> subs = new ArrayList<>(List.of("create", "invite", "accept", "deny", "leave", "disband", "modify", "list", "estilo", "color", "icono", "nombre", "eliminar"));
         if (sender.hasPermission("uhc.admin")) {
            subs.add("randomize");
            subs.add("juntar");
            subs.add("mover");
         }

         return UhcCommand.filter(subs, args[0]);
      } else {
         if (TeamAdmin.handles(args[0].toLowerCase(Locale.ROOT)) && sender.hasPermission("uhc.admin")) {
            return TeamAdmin.complete(this.plugin, args);
         }

         if (args.length == 2 && args[0].equalsIgnoreCase("color")) {
            List<String> hints = new ArrayList<>();
            for (net.kyori.adventure.text.format.TextColor c : this.plugin.teams().colors()) {
               hints.add(c.asHexString());
            }

            return UhcCommand.filter(hints, args[1]);
         } else if (args.length == 2 && (args[0].equalsIgnoreCase("icono") || args[0].equalsIgnoreCase("icon"))) {
            return UhcCommand.filter(this.plugin.teams().icons(), args[1]);
         }

         return args.length == 2 && args[0].equalsIgnoreCase("invite")
            ? UhcCommand.filter(Bukkit.getOnlinePlayers().stream().<String>map(Player::getName).toList(), args[1])
            : List.of();
      }
   }
}
