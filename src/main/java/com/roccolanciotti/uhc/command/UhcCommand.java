package com.roccolanciotti.uhc.command;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameManager;
import com.roccolanciotti.uhc.game.GameState;
import com.roccolanciotti.uhc.game.WorldService;
import com.roccolanciotti.uhc.gui.ConfigMenu;
import com.roccolanciotti.uhc.gui.CraftMenu;
import com.roccolanciotti.uhc.gui.CustomRecipesMenu;
import com.roccolanciotti.uhc.gui.OptionFormat;
import com.roccolanciotti.uhc.gui.PresetsMenu;
import com.roccolanciotti.uhc.gui.RecipeEditorMenu;
import com.roccolanciotti.uhc.gui.ScenariosMenu;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.settings.GameSettings;
import com.roccolanciotti.uhc.settings.Option;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.staff.ReducedDebug;
import com.roccolanciotti.uhc.util.Durations;
import com.roccolanciotti.uhc.util.Messages;
import com.roccolanciotti.uhc.util.Text;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldType;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class UhcCommand implements CommandExecutor, TabCompleter {
   private static final Map<String, String> SECTIONS = Map.of(
      "partida",
      "partida",
      "game",
      "partida",
      "reglas",
      "reglas",
      "rules",
      "reglas",
      "mundo",
      "mundo",
      "world",
      "mundo",
      "jugadores",
      "jugadores",
      "players",
      "jugadores",
      "staff",
      "staff"
   );
   private static final List<String> SECTION_ORDER = List.of("partida", "reglas", "mundo", "jugadores", "staff");
   private static final List<String> SUBS = List.of(
      "game",
      "captains",
      "statsapi",
      "help",
      "panel",
      "start",
      "forcestart",
      "pause",
      "resume",
      "cancel",
      "status",
      "host",
      "pvp",
      "meetup",
      "config",
      "scenario",
      "preset",
      "world",
      "revive",
      "team",
      "whitelist",
      "vanish",
      "spectate",
      "salir",
      "invsee",
      "tp",
      "alertas",
      "kit",
      "ls",
      "discord",
      "finalizar",
      "win",
      "anuncios",
      "restart",
      "reload"
   );
   private static final List<String> TIME_HINTS = List.of("0s", "30s", "5m", "10m", "15m", "20m", "30m", "45m", "1h", "1h30m");
   private final UHCPlugin plugin;

   public UhcCommand(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   private Messages m() {
      return this.plugin.messages();
   }

   public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
      boolean admin = sender.hasPermission("uhc.admin");
      if (command.getName().equalsIgnoreCase("revive")) {
         if (!admin) {
            this.m().send(sender, "no-permission");
            return true;
         } else {
            this.revive(sender, args);
            return true;
         }
      } else if (args.length == 0) {
         if (admin && sender instanceof Player p) {
            new com.roccolanciotti.uhc.gui.HostMenu(this.plugin, p, null).open();
         } else {
            this.help(sender, null);
         }

         return true;
      } else {
         String sub = args[0].toLowerCase(Locale.ROOT);
         if (sub.equals("help") || sub.equals("ayuda") || sub.equals("?")) {
            this.help(sender, args.length > 1 ? args[1] : null);
            return true;
         } else if (sub.equals("alertas") || sub.equals("alerts")) {
            this.alerts(sender, Arrays.copyOfRange(args, 1, args.length), admin);
            return true;
         } else if (!admin
            && sub.equals("tp")
            && sender instanceof Player spec
            && !this.plugin.game().isAlive(spec.getUniqueId())
            && spec.getGameMode() == GameMode.SPECTATOR
            && args.length >= 4) {
            // Espectadores: click en una alerta de pelea para ir a esas coordenadas
            this.tpCoords(spec, Arrays.copyOfRange(args, 1, args.length), false);
            return true;
         } else if (!admin) {
            this.m().send(sender, "no-permission-help");
            return true;
         } else {
            String[] rest = Arrays.copyOfRange(args, 1, args.length);
            switch (sub) {
               case "panel":
                  if (sender instanceof Player p) {
                     new com.roccolanciotti.uhc.gui.HostMenu(this.plugin, p, null).open();
                  } else {
                     this.m().send(sender, "player-only");
                  }
                  break;
               case "start":
                  this.plugin.game().start(sender);
                  break;
               case "forcestart":
                  this.plugin.game().forceStart(sender);
                  break;
               case "pause":
                  this.plugin.game().pause(sender);
                  break;
               case "resume":
                  this.plugin.game().resume(sender);
                  break;
               case "cancel":
                  this.plugin.game().cancel(sender);
                  break;
               case "status":
                  this.status(sender);
                  break;
               case "host":
                  Player target = rest.length > 0 ? Bukkit.getPlayerExact(rest[0]) : (sender instanceof Player p ? p : null);
                  if (target == null) {
                     this.m().send(sender, "player-not-found");
                     return true;
                  }

                  this.plugin.game().setHost(target, sender);
                  break;
               case "pvp":
               case "meetup":
                  this.timer(sender, sub.equals("pvp"), rest);
                  break;
               case "config":
                  this.config(sender, rest);
                  break;
               case "scenario":
               case "scenarios":
                  this.scenario(sender, rest);
                  break;
               case "preset":
               case "presets":
                  this.preset(sender, rest);
                  break;
               case "world":
                  this.world(sender, rest);
                  break;
               case "setlobby":
                  this.setLobby(sender);
                  break;
               case "goto":
                  this.world(sender, prepend("tp", rest));
                  break;
               case "revive":
                  this.revive(sender, rest);
                  break;
               case "game":
                  // Como el otro plugin: /uhc game <host|start|end> ...
                  if (rest.length == 0 || !List.of("host", "start", "end").contains(rest[0].toLowerCase(Locale.ROOT))) {
                     sender.sendMessage(Text.parse(this.m().raw("prefix") + "<red>Uso: /uhc game <host|start|end [jugador|equipo]>"));
                  } else {
                     return this.onCommand(sender, command, label, rest);
                  }
                  break;
               case "team":
               case "teams":
                  String action = rest.length == 0 ? "list" : rest[0].toLowerCase(Locale.ROOT);
                  if (action.equals("size") || action.equals("tamaño")) {
                     // /uhc team size <n> (1 = FFA)
                     int n;
                     try {
                        n = rest.length > 1 ? Integer.parseInt(rest[1]) : -1;
                     } catch (NumberFormatException ex) {
                        n = -1;
                     }

                     if (n < 1) {
                        sender.sendMessage(Text.parse(this.m().raw("prefix") + "<red>Uso: /uhc team size <número> <gray>(1 = FFA)"));
                     } else if (n == 1) {
                        this.plugin.settings().change(Options.TEAM_MODE, sender, st -> st.set(Options.TEAM_MODE, "FFA"));
                     } else {
                        final int size = n;
                        if (this.plugin.game().settings().choice(Options.TEAM_MODE).equals("FFA")) {
                           this.plugin.settings().change(Options.TEAM_MODE, sender, st -> st.set(Options.TEAM_MODE, "RANDOM"));
                        }

                        this.plugin.settings().change(Options.TEAM_SIZE, sender, st -> {
                           st.set(Options.TEAM_SIZE, size);
                           return null;
                        });
                        sender.sendMessage(Text.parse(this.m().raw("prefix") + "Se ha cambiado el tamaño de equipos a <color:#93FF9E>" + size));
                     }
                  } else if (action.equals("fill")) {
                     TeamActions.randomizeRemaining(this.plugin, sender);
                  } else if (action.equals("toggleown")) {
                     boolean chosen = this.plugin.game().settings().choice(Options.TEAM_MODE).equals("CHOSEN");
                     this.plugin.settings().change(Options.TEAM_MODE, sender, st -> st.set(Options.TEAM_MODE, chosen ? "RANDOM" : "CHOSEN"));
                     sender.sendMessage(Text.parse(this.m().raw("prefix") + (chosen ? "Se han desactivado los equipos propios." : "Se han activado los equipos propios.")));
                  } else if (!action.equals("randomize") && !action.equals("random") && !action.equals("mezclar")) {
                     TeamActions.list(this.plugin, sender);
                  } else {
                     TeamActions.randomize(this.plugin, sender);
                  }
                  break;
               case "whitelist":
                  if (rest.length < 1) {
                     this.m().send(sender, Bukkit.hasWhitelist() ? "staff.whitelist-on" : "staff.whitelist-off");
                     return true;
                  }

                  boolean on = isOn(rest[0]);
                  Bukkit.setWhitelist(on);
                  this.m().send(sender, on ? "staff.whitelist-on" : "staff.whitelist-off");
                  this.plugin.game().logAdmin(on ? "whitelist-on" : "whitelist-off", sender.getName(), Map.of());
                  break;
               case "vanish":
                  if (sender instanceof Player p) {
                     this.plugin.vanish().toggle(p);
                  } else {
                     this.m().send(sender, "player-only");
                  }
                  break;
               case "spectate":
               case "spec":
               case "salir":
                  if (sender instanceof Player p) {
                     this.plugin.game().spectate(p);
                  } else {
                     this.m().send(sender, "player-only");
                  }
                  break;
               case "invsee":
                  if (!(sender instanceof Player p)) {
                     this.m().send(sender, "player-only");
                     return true;
                  }

                  Player invTarget = rest.length > 0 ? Bukkit.getPlayerExact(rest[0]) : null;
                  if (invTarget == null) {
                     this.m().send(sender, "player-not-found");
                     return true;
                  }

                  p.openInventory(invTarget.getInventory());
                  break;
               case "tp":
                  if (!(sender instanceof Player p)) {
                     this.m().send(sender, "player-only");
                     return true;
                  }

                  if (rest.length >= 3) {
                     this.tpCoords(p, rest, true);
                     return true;
                  }

                  Player tpTarget = rest.length > 0 ? Bukkit.getPlayerExact(rest[0]) : null;
                  if (tpTarget == null) {
                     this.m().send(sender, "player-not-found");
                     return true;
                  }

                  p.teleport(tpTarget);
                  break;
               case "craft":
               case "crafts":
               case "crafteos":
                  if (!(sender instanceof Player p)) {
                     this.m().send(sender, "player-only");
                     return true;
                  }

                  if (rest.length > 0) {
                     String subCraft = rest[0].toLowerCase(Locale.ROOT);
                     if (List.of("bench", "table", "mesa", "virtual", "abrir", "open").contains(subCraft)) {
                        p.openWorkbench(null, true);
                        return true;
                     }

                     if (List.of("editor", "recipes", "recetas", "admin").contains(subCraft)) {
                        new CustomRecipesMenu(this.plugin, p, null).open();
                        return true;
                     }

                     if (List.of("create", "new", "crear", "nueva").contains(subCraft)) {
                        new RecipeEditorMenu(this.plugin, p, null, null).open();
                        return true;
                     }
                  }

                  String filter = rest.length > 0 ? rest[0].toLowerCase(Locale.ROOT) : null;
                  new CraftMenu(this.plugin, p, null, filter).open();
                  break;
               case "recipes":
               case "customrecipes":
                  if (sender instanceof Player p) {
                     new CustomRecipesMenu(this.plugin, p, null).open();
                  } else {
                     this.m().send(sender, "player-only");
                  }
                  break;
               case "dev":
               case "devmode":
               case "developer-mode":
                  boolean cur = this.plugin.game().isDeveloperMode();
                  boolean newVal = rest.length > 0 ? isOn(rest[0]) : !cur;
                  this.plugin.game().setDeveloperMode(newVal);
                  this.m().send(sender, newVal ? "staff.devmode-on" : "staff.devmode-off");
                  break;
               case "discord":
               case "plantilla":
               case "template":
                  String dsub = rest.length > 0 ? rest[0].toLowerCase(Locale.ROOT) : "";
                  if (List.of("win", "ganador", "resultado", "result", "results").contains(dsub)) {
                     DiscordTemplate.sendWin(this.plugin, sender);
                  } else if (List.of("link", "vincular").contains(dsub)) {
                     if (rest.length < 3) {
                        this.m().send(sender, "discord.usage-link");
                     } else {
                        DiscordTemplate.link(this.plugin, sender, rest[1], rest[2]);
                     }
                  } else if (List.of("webhookwins", "webhook-wins", "wins-webhook").contains(dsub)) {
                     if (rest.length < 2) {
                        this.m().send(sender, "discord.usage-webhook");
                     } else {
                        DiscordTemplate.setWinsWebhook(this.plugin, sender, rest[1]);
                     }
                  } else if (dsub.equals("webhook")) {
                     if (rest.length < 2) {
                        this.m().send(sender, "discord.usage-webhook");
                     } else {
                        DiscordTemplate.setWebhook(this.plugin, sender, rest[1]);
                     }
                  } else if (List.of("test", "prueba").contains(dsub)) {
                     DiscordTemplate.test(this.plugin, sender);
                  } else if (List.of("numero", "número", "number").contains(dsub)) {
                     if (rest.length < 2) {
                        this.m().send(sender, "discord.usage-number", "number", String.valueOf(this.plugin.getConfig().getInt("discord-results.uhc-number", 1)));
                     } else {
                        DiscordTemplate.setNumber(this.plugin, sender, rest[1]);
                     }
                  } else {
                     // /uhc discord [30m | 1h | 22:00] = cuándo empieza (va como "Start En" en el anuncio)
                     DiscordTemplate.send(this.plugin, sender, rest.length > 0 ? rest[0] : null);
                  }
                  break;
               case "ls":
               case "latescatter":
               case "late-scatter":
                  Player lsTarget = rest.length > 0 ? Bukkit.getPlayerExact(rest[0]) : null;
                  if (lsTarget == null) {
                     this.m().send(sender, rest.length == 0 ? "usage.ls" : "player-not-found");
                  } else {
                     Player lsMate = rest.length > 1 ? Bukkit.getPlayerExact(rest[1]) : null;
                     if (rest.length > 1 && lsMate == null) {
                        this.m().send(sender, "player-not-found");
                     } else {
                        this.plugin.game().forceLateScatter(sender, lsTarget, lsMate);
                     }
                  }
                  break;
               case "kit":
               case "kits":
                  this.kit(sender, rest);
                  break;
               case "anuncios":
               case "announcements":
               case "mensajes":
                  if (sender instanceof Player ap) {
                     new com.roccolanciotti.uhc.gui.AnnouncementsMenu(this.plugin, ap, null, null).open();
                  } else {
                     this.m().send(sender, "player-only");
                  }
                  break;
               case "statsapi":
               case "api":
                  this.statsApiCommand(sender, rest);
                  break;
               case "captains":
               case "capitanes":
                  this.captainsCommand(sender, rest);
                  break;
               case "win":
               case "ganador":
                  // /uhc win <jugador|equipo>: lo hace ganador y termina la partida
                  if (rest.length == 0) {
                     sender.sendMessage(Text.parse(this.m().raw("prefix") + "<red>Uso: /uhc win <jugador|equipo>"));
                  } else {
                     this.plugin.game().forceWin(sender, String.join(" ", rest));
                  }
                  break;
               case "finalizar":
               case "terminar":
               case "end":
               case "lobby":
                  if (rest.length > 0 && !sub.equals("lobby")) {
                     // /uhc game end <jugador|equipo>: forzar el ganador
                     this.plugin.game().forceWin(sender, String.join(" ", rest));
                  } else {
                     com.roccolanciotti.uhc.game.EndGame.finishNow(sender);
                  }
                  break;
               case "restart":
               case "reiniciar":
                  if (rest.length == 0 || !rest[0].equalsIgnoreCase("confirm") && !rest[0].equalsIgnoreCase("confirmar")) {
                     this.m().send(sender, this.plugin.game().state().running() ? "restart.confirm-running" : "restart.confirm");
                  } else {
                     this.m().broadcast("restart.now", "player", sender.getName());
                     this.plugin.getLogger().info("Reinicio pedido por " + sender.getName() + " (/uhc restart).");
                     org.bukkit.Bukkit.getScheduler().runTaskLater(this.plugin, () -> org.bukkit.Bukkit.getServer().restart(), 60L);
                  }
                  break;
               case "reload":
                  this.plugin.reloadAll();
                  this.m().send(sender, "staff.reloaded");
                  break;
               default:
                  this.m().send(sender, "unknown-subcommand");
            }

            return true;
         }
      }
   }

   private static boolean isOn(String raw) {
      return List.of("on", "true", "si", "sí", "1", "activar", "enable").contains(raw.toLowerCase(Locale.ROOT));
   }

   private static String[] prepend(String first, String[] rest) {
      String[] out = new String[rest.length + 1];
      out[0] = first;
      System.arraycopy(rest, 0, out, 1, rest.length);
      return out;
   }

   /** /uhc tp <x> <y> <z> [mundo]. Los espectadores solo pueden ir a mundos de la partida. */
   private void tpCoords(Player p, String[] rest, boolean admin) {
      double x;
      double y;
      double z;
      try {
         x = Double.parseDouble(rest[0]) + 0.5;
         y = Double.parseDouble(rest[1]);
         z = Double.parseDouble(rest[2]) + 0.5;
      } catch (NumberFormatException ex) {
         this.m().send(p, "alerts.tp-usage");
         return;
      }

      World w = rest.length >= 4 ? Bukkit.getWorld(rest[3]) : p.getWorld();
      if (w != null && (admin || this.plugin.worlds().isUhcWorld(w))) {
         Location to = new Location(w, x, y, z, p.getLocation().getYaw(), p.getLocation().getPitch());
         if (p.getGameMode() != GameMode.SPECTATOR && !to.getBlock().isPassable()) {
            to.setY(w.getHighestBlockYAt(to.getBlockX(), to.getBlockZ()) + 1);
         }

         p.teleportAsync(to);
      } else {
         this.m().send(p, "alerts.tp-world");
      }
   }

   /** /uhc kit [lista|guardar|usar|cargar|borrar|clasico] [nombre] — kits del UHC Meetup. */
   private void kit(CommandSender sender, String[] rest) {
      com.roccolanciotti.uhc.kit.KitManager km = this.plugin.kits();
      com.roccolanciotti.uhc.scenario.impl.UhcMeetup meetup = this.plugin.scenarios().uhcMeetup();
      String action = rest.length == 0 ? "menu" : rest[0].toLowerCase(Locale.ROOT);
      String name = rest.length > 1 ? rest[1] : null;
      switch (action) {
         case "menu":
            if (sender instanceof Player p) {
               new com.roccolanciotti.uhc.gui.KitsMenu(this.plugin, p, null).open();
            } else {
               this.m().send(sender, "player-only");
            }
            break;
         case "lista":
         case "list":
            List<String> names = new ArrayList<>();
            for (com.roccolanciotti.uhc.kit.KitManager.Kit k : km.all()) {
               names.add(k.name().equalsIgnoreCase(meetup.selectedKitName()) ? "<green>" + k.name() + "</green>" : k.name());
            }

            this.m().send(sender, "kits.list", "kits", names.isEmpty() ? "-" : String.join("<gray>, </gray>", names));
            break;
         case "guardar":
         case "save":
            if (!(sender instanceof Player p)) {
               this.m().send(sender, "player-only");
            } else if (name == null) {
               this.m().send(sender, "kits.usage");
            } else {
               com.roccolanciotti.uhc.gui.KitsMenu.save(this.plugin, p, name);
            }
            break;
         case "usar":
         case "use":
         case "elegir":
            com.roccolanciotti.uhc.kit.KitManager.Kit chosen = km.get(name);
            if (chosen == null) {
               this.m().send(sender, "kits.not-found", "kit", name == null ? "-" : name);
            } else {
               meetup.selectKit(chosen.name());
               this.m().send(sender, "kits.selected", "kit", chosen.name());
            }
            break;
         case "clasico":
         case "clásico":
         case "classic":
            meetup.selectKit("");
            this.m().send(sender, "kits.selected-classic");
            break;
         case "cargar":
         case "load":
            com.roccolanciotti.uhc.kit.KitManager.Kit load = km.get(name);
            if (!(sender instanceof Player p)) {
               this.m().send(sender, "player-only");
            } else if (load == null) {
               this.m().send(sender, "kits.not-found", "kit", name == null ? "-" : name);
            } else if (this.plugin.game().state().running() && this.plugin.game().isAlive(p.getUniqueId())) {
               this.m().send(sender, "kits.cant-load-playing");
            } else {
               km.startEditing(p, true);
               km.apply(p, load);
               this.m().send(sender, "kits.loaded", "kit", load.name());
            }
            break;
         case "nuevo":
         case "new":
         case "crear":
            if (!(sender instanceof Player p)) {
               this.m().send(sender, "player-only");
            } else if (this.plugin.game().state().running() && this.plugin.game().isAlive(p.getUniqueId())) {
               this.m().send(sender, "kits.cant-load-playing");
            } else {
               km.startEditing(p, true);
               this.m().send(sender, "kits.new-started");
            }
            break;
         case "terminar":
         case "finish":
         case "salir":
            if (!(sender instanceof Player p)) {
               this.m().send(sender, "player-only");
            } else if (!km.editing(p)) {
               this.m().send(sender, "kits.not-editing");
            } else {
               km.stopEditing(p);
               this.m().send(sender, "kits.finished");
            }
            break;
         case "dar":
         case "give":
            // /uhc kit dar <jugador|todos> [kit]: para quien entra por late scatter o se quedó sin kit
            Player target = name == null ? null : Bukkit.getPlayerExact(name);
            boolean everyone = name != null && (name.equalsIgnoreCase("todos") || name.equalsIgnoreCase("all") || name.equalsIgnoreCase("@a"));
            if (target == null && !everyone) {
               this.m().send(sender, name == null ? "kits.usage-give" : "player-not-found");
               break;
            }

            com.roccolanciotti.uhc.kit.KitManager.Kit giveKit = rest.length > 2 ? km.get(rest[2]) : null;
            if (rest.length > 2 && giveKit == null) {
               this.m().send(sender, "kits.not-found", "kit", rest[2]);
               break;
            }

            List<Player> targets = new ArrayList<>();
            if (everyone) {
               for (Player online : Bukkit.getOnlinePlayers()) {
                  if (this.plugin.game().isAlive(online.getUniqueId())) {
                     targets.add(online);
                  }
               }
            } else {
               targets.add(target);
            }

            String kitLabel = giveKit != null ? giveKit.name() : (meetup.selectedKit() != null ? meetup.selectedKit().name() : this.m().raw("kits.classic-name"));
            for (Player t : targets) {
               if (giveKit != null) {
                  km.apply(t, giveKit);
               } else {
                  meetup.giveKit(t);
               }

               this.m().send(t, "kits.received", "kit", kitLabel);
            }

            this.m().send(sender, "kits.given", "kit", kitLabel, "count", String.valueOf(targets.size()), "player", everyone ? this.m().raw("kits.everyone") : target.getName());
            break;
         case "borrar":
         case "delete":
            if (name == null || !km.delete(name)) {
               this.m().send(sender, "kits.not-found", "kit", name == null ? "-" : name);
            } else {
               if (name.equalsIgnoreCase(meetup.selectedKitName())) {
                  meetup.selectKit("");
               }

               this.m().send(sender, "kits.deleted", "kit", name);
            }
            break;
         default:
            this.m().send(sender, "kits.usage");
      }
   }

   /** /uhc alertas [peleas|chat|todas] [on|off]: cada uno elige qué alertas recibe. */
   private void alerts(CommandSender sender, String[] rest, boolean admin) {
      if (!(sender instanceof Player p)) {
         this.m().send(sender, "player-only");
         return;
      }

      boolean fightsDefault = this.plugin.getConfig().getBoolean("alerts.fights-enabled-by-default", true);
      if (rest.length == 0) {
         String on = this.m().raw("alerts.state-on");
         String off = this.m().raw("alerts.state-off");
         this.m().send(p, "alerts.status-fights", "state", this.plugin.data().alert(p.getUniqueId(), "fights", fightsDefault) ? on : off);
         if (admin) {
            boolean chatDefault = this.plugin.getConfig().getBoolean("alerts.team-chat-enabled-by-default", false);
            this.m().send(p, "alerts.status-team-chat", "state", this.plugin.data().alert(p.getUniqueId(), "teamchat", chatDefault) ? on : off);
         }

         this.m().send(p, admin ? "alerts.usage-admin" : "alerts.usage");
         return;
      }

      String type = rest[0].toLowerCase(Locale.ROOT);
      boolean fights = type.equals("peleas") || type.equals("fights") || type.equals("pelea");
      boolean all = type.equals("todas") || type.equals("all");
      boolean teamChat = type.equals("chat") || type.equals("equipos") || type.equals("teamchat");
      if (teamChat && admin) {
         boolean chatDefault = this.plugin.getConfig().getBoolean("alerts.team-chat-enabled-by-default", false);
         boolean current = this.plugin.data().alert(p.getUniqueId(), "teamchat", chatDefault);
         boolean value = rest.length > 1 ? isOn(rest[1]) : !current;
         this.plugin.data().setAlert(p.getUniqueId(), "teamchat", value);
         this.m().send(p, value ? "alerts.team-chat-on" : "alerts.team-chat-off");
         return;
      }

      if (fights || all) {
         boolean currentFights = this.plugin.data().alert(p.getUniqueId(), "fights", fightsDefault);
         boolean value = rest.length > 1 ? isOn(rest[1]) : !currentFights;
         if (fights || all) {
            this.plugin.data().setAlert(p.getUniqueId(), "fights", value);
            this.m().send(p, value ? "alerts.fights-on" : "alerts.fights-off");
         }
      } else {
         this.m().send(p, admin ? "alerts.usage-admin" : "alerts.usage");
      }
   }

   private void help(CommandSender sender, String section) {
      Messages m = this.m();
      if (!sender.hasPermission("uhc.admin")) {
         m.rawList("help.player").forEach(line -> sender.sendMessage(Text.parse(line)));
      } else {
         String id = section == null ? null : SECTIONS.get(section.toLowerCase(Locale.ROOT));
         if (id != null) {
            sender.sendMessage(Text.parse(m.fill(m.raw("help.section-title"), "name", m.raw("help.sections." + id + ".name"))));
            m.rawList("help.sections." + id + ".lines").forEach(line -> sender.sendMessage(Text.parse(line)));
         } else {
            sender.sendMessage(Text.parse(m.raw("help.title")));

            for (String s : SECTION_ORDER) {
               sender.sendMessage(
                  Text.parse(
                     m.fill(m.raw("help.section-line"), "id", s, "name", m.raw("help.sections." + s + ".name"), "desc", m.raw("help.sections." + s + ".desc"))
                  )
               );
            }

            sender.sendMessage(Text.parse(m.raw("help.footer")));
         }
      }
   }

   private void timer(CommandSender sender, boolean pvp, String[] rest) {
      if (rest.length < 1) {
         GameSettings s = this.plugin.game().settings();
         this.m()
            .send(sender, "timer.current", "pvp", Durations.display(s.integer(Options.PVP_TIME)), "meetup", Durations.display(s.integer(Options.MEETUP_TIME)));
         this.m().send(sender, "usage.timer", "event", pvp ? "pvp" : "meetup");
      } else {
         int seconds;
         try {
            seconds = Durations.parse(String.join("", rest));
         } catch (ArithmeticException | IllegalArgumentException var6) {
            this.m().send(sender, "timer.invalid");
            return;
         }

         this.plugin.game().adjustTimer(sender, pvp, seconds);
      }
   }

   private void status(CommandSender sender) {
      Messages m = this.m();
      GameManager g = this.plugin.game();
      m.send(
         sender,
         "status.line",
         "state",
         m.raw("phase." + g.state().name().toLowerCase(Locale.ROOT)),
         "paused",
         m.raw(g.paused() ? "value.enabled" : "value.disabled"),
         "host",
         g.hostName() == null ? "-" : g.hostName(),
         "world",
         this.plugin.data().currentWorld() == null ? "-" : this.plugin.data().currentWorld(),
         "ready",
         m.raw(this.plugin.data().worldReady() ? "value.enabled" : "value.disabled"),
         "alive",
         String.valueOf(g.aliveCount()),
         "time",
         Text.time(g.elapsed()),
         "border",
         String.valueOf((int)this.plugin.border().diameter()),
         "scenarios",
         String.join(", ", this.plugin.scenarios().enabledIds())
      );
      m.send(
         sender,
         "status.extra",
         "restart",
         m.raw(this.plugin.getConfig().getBoolean("restart-after-game", true) ? "value.enabled" : "value.disabled"),
         "coords",
         m.raw(ReducedDebug.available() ? "status.coords-hidden" : "status.coords-visible"),
         "tps",
         String.format(Locale.ROOT, "%.1f", GameManager.currentTps())
      );
   }

   private void config(CommandSender sender, String[] rest) {
      Messages m = this.m();
      if (rest.length == 0) {
         if (sender instanceof Player p) {
            new com.roccolanciotti.uhc.gui.HostMenu(this.plugin, p, null).open();
            return;
         }

         rest = new String[]{"list"};
      }

      String p = rest[0].toLowerCase(Locale.ROOT);
      switch (p) {
         case "list":
            for (Option o : Options.all()) {
               m.send(sender, "config.line", "key", o.key(), "value", OptionFormat.value(m, this.plugin.game().settings(), o));
            }
            break;
         case "get":
            Option o = rest.length > 1 ? Options.byKey(rest[1].toLowerCase(Locale.ROOT)) : null;
            if (o == null) {
               m.send(sender, "config.unknown-key");
               return;
            }

            m.send(sender, "config.line", "key", o.key(), "value", OptionFormat.value(m, this.plugin.game().settings(), o));
            break;
         case "set":
            Option os = rest.length > 1 ? Options.byKey(rest[1].toLowerCase(Locale.ROOT)) : null;
            if (os == null || rest.length < 3) {
               m.send(sender, "usage.config-set");
               return;
            }

            String raw = String.join(" ", Arrays.copyOfRange(rest, 2, rest.length));
            String error = this.plugin.settings().change(os, sender, st -> st.set(os, raw));
            this.plugin.game().reportChange(sender, os, error, true);
            break;
         case "reset":
            if (this.plugin.game().state() != GameState.LOBBY) {
               m.send(sender, "config.reset-lobby-only");
               return;
            }

            this.plugin.settings().resetToDefaults();
            this.plugin.scenarios().resetToDefaults();
            this.plugin.game().afterChange(Options.BORDER_INITIAL, sender);
            m.broadcast("config.reset-done", "player", sender.getName());
            break;
         default:
            m.send(sender, "usage.config-set");
      }
   }

   private void scenario(CommandSender sender, String[] rest) {
      Messages m = this.m();
      if (rest.length == 0) {
         if (sender instanceof Player p) {
            new ScenariosMenu(this.plugin, p, null, true).open();
         } else {
            rest = new String[]{"list"};
         }
      }

      if (rest.length != 0) {
         if (rest[0].equalsIgnoreCase("list")) {
            for (Scenario s : this.plugin.scenarios().all()) {
               m.send(sender, s.enabled() ? "scenario.list-on" : "scenario.list-off", "id", s.id(), "scenario", m.plain("scenario." + s.id() + ".name"));
            }
         } else {
            String id = rest[0].toLowerCase(Locale.ROOT);
            Scenario s = this.plugin.scenarios().get(id);
            if (s == null) {
               m.send(sender, "scenario.unknown", "scenario", rest[0]);
            } else {
               boolean on = rest.length >= 2 && !rest[1].equalsIgnoreCase("toggle") ? isOn(rest[1]) : !s.enabled();
               this.plugin.scenarios().set(id, on, sender);
            }
         }
      }
   }

   private void preset(CommandSender sender, String[] rest) {
      Messages m = this.m();
      if (rest.length == 0) {
         if (sender instanceof Player p) {
            new PresetsMenu(this.plugin, p, null).open();
            return;
         }

         rest = new String[]{"list"};
      }

      String action = rest[0].toLowerCase(Locale.ROOT);
      if (action.equals("list")) {
         List<String> names = this.plugin.presets().names();
         m.send(sender, "preset.list", "presets", names.isEmpty() ? m.raw("value.none") : String.join(", ", names));
      } else if (rest.length < 2) {
         m.send(sender, "usage.preset");
      } else {
         switch (action) {
            case "load":
            case "cargar":
               PresetsMenu.load(this.plugin, sender, rest[1]);
               break;
            case "save":
            case "guardar":
               PresetsMenu.save(this.plugin, sender, rest[1]);
               break;
            case "delete":
            case "borrar":
               PresetsMenu.delete(this.plugin, sender, rest[1]);
               break;
            default:
               m.send(sender, "usage.preset");
         }
      }
   }

   public void world(CommandSender sender, String[] rest) {
      Messages m = this.m();
      String action = rest.length == 0 ? "" : rest[0].toLowerCase(Locale.ROOT);
      switch (action) {
         case "create":
            Long seed = null;
            boolean sameSeed = true;
            WorldType type = WorldType.NORMAL;
            if (rest.length == 2 && List.of("normal", "flat", "superflat", "amplified").contains(rest[1].toLowerCase(Locale.ROOT))) {
               type = WorldService.parseWorldType(rest[1]);
            } else {
               if (rest.length >= 2 && !rest[1].equalsIgnoreCase("random") && !rest[1].equals("-")) {
                  try {
                     seed = Long.parseLong(rest[1]);
                  } catch (NumberFormatException var11) {
                     seed = (long)rest[1].hashCode();
                  }
               }

               if (rest.length >= 3) {
                  if (List.of("normal", "flat", "superflat", "amplified").contains(rest[2].toLowerCase(Locale.ROOT))) {
                     type = WorldService.parseWorldType(rest[2]);
                  } else {
                     sameSeed = isOn(rest[2]);
                  }
               }

               if (rest.length >= 4) {
                  type = WorldService.parseWorldType(rest[3]);
                  if (type == null) {
                     m.send(sender, "world.invalid-type");
                     return;
                  }
               }
            }

            this.plugin.worlds().create(sender, seed, sameSeed, type);
            break;
         case "select":
            if (rest.length < 2) {
               m.send(sender, "usage.world-select");
               return;
            }

            this.plugin.worlds().select(sender, rest[1]);
            break;
         case "tp":
         case "goto":
            if (!(sender instanceof Player p)) {
               m.send(sender, "player-only");
               return;
            }

            if (rest.length < 2) {
               m.send(sender, "usage.goto");
               return;
            }

            this.plugin.game().gotoWorld(p, rest[1]);
            break;
         case "setlobby":
            this.setLobby(sender);
            break;
         case "lobby":
            if (!(sender instanceof Player lp)) {
               m.send(sender, "player-only");
               return;
            }

            if (rest.length < 2) {
               m.send(sender, "usage.world-lobby");
               return;
            }

            if (this.plugin.game().state().running()) {
               m.send(sender, "world.game-running");
               return;
            }

            com.roccolanciotti.uhc.game.LobbyDimension.go(this.plugin, lp, rest[1]);
            break;
         default:
            m.send(sender, "usage.world");
      }
   }

   private void setLobby(CommandSender sender) {
      if (sender instanceof Player p) {
         if (this.plugin.worlds().isUhcWorld(p.getWorld())) {
            this.m().send(sender, "lobby.not-in-uhc-world");
         } else {
            this.plugin.data().setLobby(p.getLocation());
            this.m().send(sender, "lobby.set");
         }
      } else {
         this.m().send(sender, "player-only");
      }
   }

   private static GameManager.ReviveLocation parseReviveLocation(String raw) {
      String var1 = raw.toLowerCase(Locale.ROOT);

      return switch (var1) {
         case "muerte", "death" -> GameManager.ReviveLocation.DEATH;
         case "equipo", "team" -> GameManager.ReviveLocation.TEAM;
         case "scatter", "latescatter", "late-scatter", "random" -> GameManager.ReviveLocation.SCATTER;
         default -> null;
      };
   }

   private void revive(CommandSender sender, String[] rest) {
      if (rest.length < 1) {
         this.m().send(sender, "usage.revive");
      } else {
         Player target = Bukkit.getPlayerExact(rest[0]);
         if (target == null) {
            this.m().send(sender, "player-not-found");
         } else {
            boolean withInventory = true;
            GameManager.ReviveLocation dest = GameManager.ReviveLocation.DEATH;
            if (rest.length >= 2) {
               String mode = rest[1].toLowerCase(Locale.ROOT);
               if (List.of("vacio", "vacío", "empty", "sin", "no", "false").contains(mode)) {
                  withInventory = false;
               } else if (List.of("inventario", "inventory", "con", "si", "sí", "true").contains(mode)) {
                  withInventory = true;
               } else {
                  GameManager.ReviveLocation parsed = parseReviveLocation(mode);
                  if (parsed == null) {
                     this.m().send(sender, "usage.revive");
                     return;
                  }

                  dest = parsed;
               }
            }

            if (rest.length >= 3) {
               GameManager.ReviveLocation parsed = parseReviveLocation(rest[2]);
               if (parsed == null) {
                  this.m().send(sender, "usage.revive");
                  return;
               }

               dest = parsed;
            }

            this.plugin.game().revive(sender, target, withInventory, dest);
         }
      }
   }

   public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
      if (command.getName().equalsIgnoreCase("revive")) {
         return !sender.hasPermission("uhc.admin") ? List.of() : this.tabCompleteArgs(sender, prepend("revive", args));
      } else {
         return this.tabCompleteArgs(sender, args);
      }
   }

   private List<String> tabCompleteArgs(CommandSender sender, String[] args) {
      if (!sender.hasPermission("uhc.admin")) {
         return args.length == 1 ? filter(List.of("help"), args[0]) : List.of();
      } else if (args.length == 1) {
         return filter(SUBS, args[0]);
      } else {
         String sub = args[0].toLowerCase(Locale.ROOT);
         List<String> players = Bukkit.getOnlinePlayers().stream().<String>map(Player::getName).toList();
         if (args.length == 2) {
            return switch (sub) {
               case "help" -> filter(SECTION_ORDER, args[1]);
               case "host", "invsee", "tp", "revive", "ls", "latescatter" -> filter(players, args[1]);
               case "config" -> filter(List.of("list", "get", "set", "reset"), args[1]);
               case "scenario", "scenarios" -> {
                  List<String> ids = new ArrayList<>(this.plugin.scenarios().all().stream().map(Scenario::id).toList());
                  ids.add(0, "list");
                  yield filter(ids, args[1]);
               }
               case "preset", "presets" -> filter(List.of("list", "load", "save", "delete"), args[1]);
               case "world" -> filter(List.of("create", "select", "tp", "lobby", "setlobby"), args[1]);
               case "goto" -> filter(worldTargets(), args[1]);
               case "team", "teams" -> filter(List.of("randomize", "fill", "size", "toggleown", "list"), args[1]);
            case "game" -> filter(List.of("host", "start", "end"), args[1]);
               case "whitelist", "dev", "devmode" -> filter(List.of("on", "off"), args[1]);
               case "alertas", "alerts" -> filter(List.of("peleas", "chat", "todas"), args[1]);
               case "statsapi", "api" -> filter(List.of("on", "off", "status", "token"), args[1]);
               case "captains", "capitanes" -> filter(List.of("menu", "add", "remove", "list", "clear", "start", "cancel"), args[1]);
               case "win", "ganador" -> {
                  List<String> names = new ArrayList<>();
                  for (java.util.UUID u : this.plugin.game().aliveUuids()) {
                     org.bukkit.entity.Player ap = org.bukkit.Bukkit.getPlayer(u);
                     if (ap != null) {
                        names.add(ap.getName());
                     }
                  }

                  yield filter(names, args[1]);
               }
               case "kit", "kits" -> filter(List.of("lista", "dar", "nuevo", "guardar", "terminar", "usar", "cargar", "borrar", "clasico"), args[1]);
               case "restart", "reiniciar" -> filter(List.of("confirm"), args[1]);
               case "discord", "plantilla" -> filter(List.of("win", "webhook", "webhookwins", "test", "link", "numero"), args[1]);
               case "pvp", "meetup" -> filter(TIME_HINTS, args[1]);
               case "craft", "crafts" -> filter(
                  List.of("bench", "table", "editor", "create", "recipes", "team-revive", "cristal", "golden-head", "cabeza", "krenzinator"), args[1]
               );
               default -> List.of();
            };
         } else {
            if (args.length == 3 && (sub.equals("ls") || sub.equals("latescatter"))) {
               return filter(Bukkit.getOnlinePlayers().stream().map(Player::getName).toList(), args[2]);
            }

            if (args.length == 3) {
               switch (sub) {
                  case "kit":
                  case "kits":
                     if (args[1].equalsIgnoreCase("dar") || args[1].equalsIgnoreCase("give")) {
                        List<String> who = new ArrayList<>(Bukkit.getOnlinePlayers().stream().map(Player::getName).toList());
                        who.add("todos");
                        return filter(who, args[2]);
                     }

                     if (!args[1].equalsIgnoreCase("guardar") && !args[1].equalsIgnoreCase("save")) {
                        return filter(this.plugin.kits().all().stream().map(com.roccolanciotti.uhc.kit.KitManager.Kit::name).toList(), args[2]);
                     }
                     break;
                  case "config":
                     if (args[1].equalsIgnoreCase("set") || args[1].equalsIgnoreCase("get")) {
                        return filter(Options.all().stream().map(Option::key).toList(), args[2]);
                     }
                     break;
                  case "scenario":
                  case "scenarios":
                     return filter(List.of("on", "off", "toggle"), args[2]);
                  case "preset":
                  case "presets":
                     if (!args[1].equalsIgnoreCase("save")) {
                        return filter(this.plugin.presets().names(), args[2]);
                     }
                     break;
                  case "world":
                     if (args[1].equalsIgnoreCase("tp")) {
                        return filter(worldTargets(), args[2]);
                     }

                     if (args[1].equalsIgnoreCase("lobby")) {
                        return filter(List.of("overworld", "nether", "end"), args[2]);
                     }

                     if (args[1].equalsIgnoreCase("create")) {
                        return filter(List.of("random", "normal", "flat", "amplified"), args[2]);
                     }

                     if (args[1].equalsIgnoreCase("select")) {
                        return filter(this.plugin.worlds().selectableWorlds(), args[2]);
                     }
                     break;
                  case "revive":
                     return filter(List.of("inventario", "vacio", "muerte", "equipo", "scatter"), args[2]);
                  case "discord":
                  case "plantilla":
                     if (args[1].equalsIgnoreCase("link") || args[1].equalsIgnoreCase("vincular")) {
                        return filter(Bukkit.getOnlinePlayers().stream().<String>map(Player::getName).toList(), args[2]);
                     }
                     break;
                  default:
                     return List.of();
               }
            }

            if (args.length == 4 && sub.equals("config") && args[1].equalsIgnoreCase("set")) {
               Option o = Options.byKey(args[2].toLowerCase(Locale.ROOT));
               if (o != null) {
                  List<String> hints = (List<String>)(switch (o.type()) {
                     case BOOL -> List.of("true", "false");
                     case CHOICE -> o.choices();
                     case DURATION -> TIME_HINTS;
                     default -> new ArrayList();
                  });
                  return filter(hints, args[3]);
               }
            }

            if (args.length == 4 && (sub.equals("kit") || sub.equals("kits")) && (args[1].equalsIgnoreCase("dar") || args[1].equalsIgnoreCase("give"))) {
               return filter(this.plugin.kits().all().stream().map(com.roccolanciotti.uhc.kit.KitManager.Kit::name).toList(), args[3]);
            }

            if (args.length == 4 && sub.equals("world") && args[1].equalsIgnoreCase("create")) {
               return filter(List.of("true", "false", "normal", "flat", "amplified"), args[3]);
            } else if (args.length == 4 && sub.equals("revive")) {
               return filter(List.of("muerte", "equipo", "scatter"), args[3]);
            } else {
               return args.length == 5 && sub.equals("world") && args[1].equalsIgnoreCase("create")
                  ? filter(List.of("normal", "flat", "amplified"), args[4])
                  : List.of();
            }
         }
      }
   }

   private static List<String> worldTargets() {
      List<String> worlds = new ArrayList<>(List.of("lobby", "uhc", "nether", "end"));
      Bukkit.getWorlds().forEach(w -> worlds.add(w.getName()));
      return worlds;
   }

   static List<String> filter(List<String> options, String prefix) {
      String p = prefix.toLowerCase(Locale.ROOT);
      return options.stream().filter(o -> o.toLowerCase(Locale.ROOT).startsWith(p)).collect(Collectors.toList());
   }

   /** /uhc captains [menu|add|remove|list|clear|start|cancel] */
   private void captainsCommand(CommandSender sender, String[] rest) {
      com.roccolanciotti.uhc.team.CaptainsDraft d = this.plugin.captains();
      String pre = this.m().raw("prefix");
      String op = rest.length > 0 ? rest[0].toLowerCase(Locale.ROOT) : "menu";
      switch (op) {
         case "menu" -> {
            if (sender instanceof Player p) {
               new com.roccolanciotti.uhc.team.CaptainsDraft.SetupMenu(this.plugin, p, null, d).open();
            } else {
               d.status(sender);
            }
         }
         case "add", "agregar", "remove", "quitar" -> {
            if (rest.length < 2) {
               sender.sendMessage(Text.parse(pre + "<red>Uso: /uhc captains " + op + " <jugador>"));
               return;
            }

            Player t = Bukkit.getPlayerExact(rest[1]);
            if (t == null) {
               sender.sendMessage(Text.parse(pre + "<red>Ese jugador no está conectado."));
               return;
            }

            boolean add = op.equals("add") || op.equals("agregar");
            boolean has = d.chosenCaptains().contains(t.getUniqueId());
            if (add && !has) {
               d.toggleChosen(t.getUniqueId());
            } else if (!add && has) {
               d.toggleChosen(t.getUniqueId());
            }

            sender.sendMessage(Text.parse(pre + (add ? "<green>" + t.getName() + " va a ser capitán." : "<yellow>" + t.getName() + " ya no es capitán.")));
         }
         case "list", "lista" -> d.status(sender);
         case "clear", "limpiar" -> {
            d.chosenCaptains().clear();
            sender.sendMessage(Text.parse(pre + "<yellow>Se quitaron los capitanes elegidos (se van a sortear)."));
         }
         case "start", "empezar" -> {
            if (!"CAPTAINS".equals(this.plugin.game().settings().choice(com.roccolanciotti.uhc.settings.Options.TEAM_MODE))) {
               sender.sendMessage(Text.parse(pre + "<red>El modo de equipos no es Capitanes. Activalo en /uhc panel o con /uhc config set team-mode CAPTAINS."));
            } else {
               this.plugin.game().start(sender);
            }
         }
         case "cancel", "cancelar" -> d.cancel(sender);
         default -> sender.sendMessage(Text.parse(pre + "<red>Uso: /uhc captains [menu|add|remove|list|clear|start|cancel]"));
      }
   }

   /** /uhc statsapi on <puerto> | off | status | token <clave|none> */
   private void statsApiCommand(CommandSender sender, String[] rest) {
      String pre = this.m().raw("prefix");
      var api = this.plugin.statsApi();
      String op = rest.length > 0 ? rest[0].toLowerCase(Locale.ROOT) : "status";
      switch (op) {
         case "on", "enable", "activar" -> {
            if (rest.length > 1) {
               try {
                  int port = Integer.parseInt(rest[1]);
                  if (port < 1 || port > 65535) {
                     throw new NumberFormatException();
                  }

                  this.plugin.getConfig().set("stats-api.port", port);
               } catch (NumberFormatException ex) {
                  sender.sendMessage(Text.parse(pre + "<red>Puerto inválido."));
                  return;
               }
            }

            this.plugin.getConfig().set("stats-api.enabled", true);
            this.plugin.saveConfig();
            api.restart();
            sender.sendMessage(Text.parse(pre + (api.running()
               ? "<green>API de estadísticas activa en el puerto <white>" + api.port() + "</white>. Probá <white>http://<ip>:" + api.port() + "/api</white>"
               : "<red>No se pudo abrir el puerto " + this.plugin.getConfig().getInt("stats-api.port") + " (mirá la consola).")));
         }
         case "off", "disable", "desactivar" -> {
            this.plugin.getConfig().set("stats-api.enabled", false);
            this.plugin.saveConfig();
            api.stop();
            sender.sendMessage(Text.parse(pre + "<yellow>API de estadísticas apagada."));
         }
         case "token" -> {
            if (rest.length < 2) {
               sender.sendMessage(Text.parse(pre + "<red>Uso: /uhc statsapi token <clave|none>"));
               return;
            }

            this.plugin.getConfig().set("stats-api.token", rest[1].equalsIgnoreCase("none") ? "" : rest[1]);
            this.plugin.saveConfig();
            sender.sendMessage(Text.parse(pre + (rest[1].equalsIgnoreCase("none") ? "<yellow>La API ya no pide token." : "<green>Token guardado.")));
         }
         default -> {
            String token = this.plugin.getConfig().getString("stats-api.token", "");
            sender.sendMessage(Text.parse(pre + "<gold>API de estadísticas:</gold> " + (api.running() ? "<green>activa en el puerto " + api.port() : "<red>apagada")
               + " <gray>| token: " + (token == null || token.isBlank() ? "no" : "sí") + "</gray>"));
         }
      }
   }
}
