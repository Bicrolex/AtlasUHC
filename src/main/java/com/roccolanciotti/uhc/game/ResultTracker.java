package com.roccolanciotti.uhc.game;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.team.Team;
import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Guarda lo que pasó en la partida para la plantilla de resultados de Discord (/uhc discord win):
 * primera muerte, primera sangre, orden de eliminación de equipos (para el runner up),
 * ganador, ironman, paperman y top killer. El resultado queda en plugins/UHC/results.yml,
 * así sigue disponible después de volver al lobby o de reiniciar.
 */
public final class ResultTracker {
   private static UUID firstDeath;
   private static UUID firstBloodVictim;
   private static UUID firstBloodKiller;
   /** Unidades eliminadas en orden (cada una: los jugadores de un equipo o un jugador solo). */
   private static final List<List<UUID>> eliminatedUnits = new ArrayList<>();

   private ResultTracker() {
   }

   private static UHCPlugin plugin() {
      return JavaPlugin.getPlugin(UHCPlugin.class);
   }

   public static void reset() {
      firstDeath = null;
      firstBloodVictim = null;
      firstBloodKiller = null;
      eliminatedUnits.clear();
   }

   /** Llamado (por bytecode) en GameManager.eliminate justo después de marcar al jugador como muerto. */
   public static void onEliminate(UUID victim, UUID killer, String cause) {
      try {
         UHCPlugin plugin = plugin();
         if (firstDeath == null) {
            firstDeath = victim;
         }

         if (plugin.stats() != null && plugin.stats().elo() != null) {
            plugin.stats().elo().onDeath(victim);
         }

         if (firstBloodVictim == null && killer != null && !killer.equals(victim) && plugin.game().data(killer) != null) {
            firstBloodVictim = victim;
            firstBloodKiller = killer;
         }

         Team t = plugin.teams().teamOf(victim);
         List<UUID> unit = new ArrayList<>();
         if (t != null) {
            for (UUID u : t.members()) {
               PlayerData d = plugin.game().data(u);
               if (d != null && d.alive()) {
                  return;
               }
            }

            unit.addAll(t.members());
         } else {
            unit.add(victim);
         }

         eliminatedUnits.removeIf(existing -> existing.containsAll(unit) && unit.containsAll(existing));
         eliminatedUnits.add(unit);
      } catch (Throwable ex) {
         plugin().getLogger().warning("ResultTracker.onEliminate: " + ex);
      }
   }

   /** Llamado (por bytecode) al principio de GameManager.finish. */
   public static void onFinish(Team winner) {
      try {
         EndGame.onFinish();
         UHCPlugin pl = plugin();
         if (pl.game().isDeveloperMode()) {
            // Modo pruebas: no cuenta en estadísticas, no suma número de UHC ni manda la win a Discord
            org.bukkit.Bukkit.broadcast(com.roccolanciotti.uhc.util.Text.parse(pl.messages().raw("prefix")
               + "<red><b>Partida de prueba:</b> <gray>no cuenta para las estadísticas ni se anuncia en Discord."));
            return;
         }

         if (pl.stats() != null && pl.ironman() != null) {
            if (pl.stats().elo() != null) {
               pl.stats().elo().apply(pl.game().participants(), winner, new ArrayList<>(eliminatedUnits), firstDeath, pl.ironman().papermanId(), pl.ironman().ironmanId());
            }

            pl.stats().recordGame(pl.game().participants(), pl.ironman().papermanId(), pl.ironman().ironmanId());
         }
      } catch (Throwable ex) {
         plugin().getLogger().warning("EndGame.onFinish: " + ex);
      }

      try {
         UHCPlugin plugin = plugin();
         GameManager g = plugin.game();
         List<UUID> winners = new ArrayList<>();
         if (winner != null) {
            winners.addAll(winner.members());
         } else {
            for (PlayerData d : g.participants()) {
               if (d.alive()) {
                  winners.add(d.uuid());
               }
            }
         }

         List<UUID> runnerUp = new ArrayList<>();
         for (int i = eliminatedUnits.size() - 1; i >= 0; i--) {
            List<UUID> unit = eliminatedUnits.get(i);
            if (!winners.containsAll(unit)) {
               runnerUp.addAll(unit);
               break;
            }
         }

         YamlConfiguration y = new YamlConfiguration();
         int number = plugin.getConfig().getInt("discord-results.uhc-number", 1);
         y.set("uhc-number", number);
         y.set("date", java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")));
         y.set("host", g.hostName());
         y.set("winner-team", winner != null && winner.size() > 1 ? winner.name() : null);
         y.set("winners", names(g, winners));
         y.set("runner-up", names(g, runnerUp));
         Team ru = runnerUp.isEmpty() ? null : plugin.teams().teamOf(runnerUp.get(0));
         y.set("runner-up-team", ru != null && ru.size() > 1 ? ru.name() : null);
         y.set("first-death", name(g, firstDeath));
         y.set("first-blood-victim", name(g, firstBloodVictim));
         y.set("first-blood-killer", name(g, firstBloodKiller));
         IronmanService iron = plugin.ironman();
         y.set("paperman", iron != null ? iron.papermanName() : null);
         y.set("ironman", iron != null ? iron.ironmanName() : null);
         List<PlayerData> top = g.topKills(1);
         y.set("top-killer", top.isEmpty() ? null : top.get(0).name());
         y.set("top-kills", top.isEmpty() ? 0 : top.get(0).kills());
         y.save(new File(plugin.getDataFolder(), "results.yml"));
         plugin.getConfig().set("discord-results.uhc-number", number + 1);
         // Resultados al canal de Discord (si hay webhook y discord.auto-results)
         org.bukkit.Bukkit.getScheduler().runTaskLater(plugin, () -> com.roccolanciotti.uhc.command.DiscordTemplate.autoResults(plugin), 40L);
         plugin.saveConfig();
      } catch (Throwable ex) {
         plugin().getLogger().warning("ResultTracker.onFinish: " + ex);
      }
   }

   private static String name(GameManager g, UUID u) {
      if (u == null) {
         return null;
      } else {
         PlayerData d = g.data(u);
         return d != null ? d.name() : null;
      }
   }

   private static List<String> names(GameManager g, List<UUID> list) {
      List<String> out = new ArrayList<>();
      for (UUID u : list) {
         String n = name(g, u);
         if (n != null) {
            out.add(n);
         }
      }

      return out;
   }

   /** Último resultado guardado (o null si todavía no terminó ninguna partida). */
   public static Map<String, Object> lastResult() {
      File f = new File(plugin().getDataFolder(), "results.yml");
      if (!f.exists()) {
         return null;
      } else {
         YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
         Map<String, Object> out = new LinkedHashMap<>();
         for (String k : y.getKeys(false)) {
            out.put(k, y.get(k));
         }

         return out;
      }
   }
}
