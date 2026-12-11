package com.roccolanciotti.uhc.command;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.settings.GameSettings;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.util.Durations;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;

/**
 * Anuncio de la partida con la plantilla de ATLAS (plugins/UHC/discord-anuncio.md).
 * Se completa solo: host, IP, hora de inicio (timestamp de Discord), teams, pacto, meetup,
 * borde, bioma del 0 0, modalidad y la lista de scenarios activos con su emoji y sus valores.
 * Los emojis de cada scenario se cambian en config.yml » discord.emojis.
 */
public final class DiscordAnnounce {
   /** Emojis de fábrica (los del server de ATLAS); config.yml » discord.emojis los reemplaza. */
   private static final Map<String, String> DEFAULT_EMOJIS = Map.ofEntries(
      Map.entry("golden-heads", "<:goldenapple:1498129935661797506>"),
      Map.entry("apple-rate", "<:applerate:1521034484294615180>"),
      Map.entry("backpacks", "<:Takooo:1544822809295986778>"),
      Map.entry("cutclean", "<:cutclean:1521042245820747826>"),
      Map.entry("light-anvil", "<:ironblock:1468928198527029394>"),
      Map.entry("banned-enchants", "<:xx:1521034812323004446>"),
      Map.entry("sculk-nerf", "<:LevelXpOrb:1498130305700069377>"),
      Map.entry("death-chest", "<:Checksito:1521034784808239145>"),
      Map.entry("cobweb-limit", "<:AldeanoDuda:1498130828956532787>"),
      Map.entry("timber", "<:Vek:1520921354650779678>"),
      Map.entry("hasty-boys", "<:HasteBoys:1521034906480934983>"),
      Map.entry("no-fall", "⬆️")
   );

   private DiscordAnnounce() {
   }

   public static String build(UHCPlugin plugin, String startArg) throws java.io.IOException {
      File f = new File(plugin.getDataFolder(), "discord-anuncio.md");
      if (!f.exists()) {
         plugin.saveResource("discord-anuncio.md", false);
      }

      String text = Files.readString(f.toPath(), StandardCharsets.UTF_8);
      // Aviso de testeo: va donde esté {testeo}; si la plantilla es vieja y no lo tiene, debajo del título
      String notice = plugin.getConfig().getBoolean("discord.testeo", true)
         ? cfg(plugin, "testeo-texto", "> ⚠️ **PARTIDA DE TESTEO** — el plugin está en pruebas, puede haber errores.")
         : "";
      if (text.contains("{testeo}")) {
         text = text.replace("{testeo}\n", notice.isEmpty() ? "" : notice + "\n").replace("{testeo}", notice);
      } else if (!notice.isEmpty()) {
         int title = text.indexOf("╚");
         int eol = title >= 0 ? text.indexOf('\n', title) : -1;
         text = eol >= 0 ? text.substring(0, eol + 1) + "\n" + notice + "\n" + text.substring(eol + 1) : notice + "\n\n" + text;
      }

      // El título de arriba usa {titulo} ("UHC"); en plantillas viejas el título tenía {mode-name}
      StringBuilder fixed = new StringBuilder();
      for (String line : text.split("\n", -1)) {
         fixed.append(line.startsWith("# ") ? line.replace("{mode-name}", "{titulo}") : line).append('\n');
      }

      text = fixed.substring(0, fixed.length() - 1);
      for (Map.Entry<String, String> e : placeholders(plugin, startArg).entrySet()) {
         text = text.replace("{" + e.getKey() + "}", e.getValue());
      }

      // También sirven los datos de la plantilla vieja ({pvp}, {border-final}, ...)
      for (Map.Entry<String, String> e : DiscordTemplate.placeholders(plugin).entrySet()) {
         text = text.replace("{" + e.getKey() + "}", e.getValue());
      }

      return text.strip();
   }

   private static String cfg(UHCPlugin plugin, String key, String def) {
      String v = plugin.getConfig().getString("discord." + key, def);
      return v == null ? def : v;
   }

   public static Map<String, String> placeholders(UHCPlugin plugin, String startArg) {
      GameSettings s = plugin.game().settings();
      Map<String, String> ph = new LinkedHashMap<>();
      String host = plugin.game().hostName();
      ph.put("host-mention", host == null ? "Sin host" : mention(plugin, host));
      String ip = plugin.customScoreboard() != null ? plugin.customScoreboard().ip() : "";
      ph.put("ip", ip == null || ip.isBlank() ? cfg(plugin, "ip", "atlasmc.kinetic.host") : ip);
      String versions = cfg(plugin, "versions", "1.21.11 - 26.3");
      if (versions.equals("1.21.11 - 26.2")) {
         // valor viejo por defecto: se actualiza solo
         versions = "1.21.11 - 26.3";
         plugin.getConfig().set("discord.versions", versions);
         plugin.saveConfig();
      }

      ph.put("versions", versions);
      String modeName = cfg(plugin, "modalidad", "UHC");
      if (modeName.equals("UHC RUN")) {
         // valor viejo por defecto: se actualiza solo
         modeName = "UHC";
         plugin.getConfig().set("discord.modalidad", modeName);
         plugin.saveConfig();
      }

      ph.put("mode-name", modeName);
      ph.put("titulo", cfg(plugin, "titulo", "UHC"));
      ph.put("start", start(plugin, startArg));
      String mode = s.choice(Options.TEAM_MODE);
      int size = s.integer(Options.TEAM_SIZE);
      ph.put("teams", switch (mode) {
         case "FFA" -> "FFA";
         case "CHOSEN" -> "CTo" + size;
         case "RED_VS_BLUE" -> "Rojo vs Azul";
         default -> "RTo" + size;
      });
      ph.put("pvp", s.integer(Options.PVP_TIME) <= 0 ? "Desde el inicio" : Durations.display(s.integer(Options.PVP_TIME)));
      ph.put("meetup", Durations.display(s.integer(Options.MEETUP_TIME)));
      int b = s.integer(Options.BORDER_INITIAL);
      ph.put("border", b + "x" + b);
      ph.put("center-biome", centerBiome(plugin, s));
      ph.put("scenario-lines", scenarioLines(plugin));
      return ph;
   }

   /** "&lt;t:...:R&gt;" de Discord: cada uno lo ve en su hora. Acepta "30m", "1h", "22:00" o nada. */
   private static String start(UHCPlugin plugin, String arg) {
      ZoneId zone;
      try {
         zone = ZoneId.of(cfg(plugin, "timezone", "America/New_York"));
      } catch (Exception ex) {
         zone = ZoneId.systemDefault();
      }

      ZonedDateTime now = ZonedDateTime.now(zone);
      ZonedDateTime at = null;
      if (arg != null && !arg.isBlank()) {
         String a = arg.trim().toLowerCase(Locale.ROOT);
         if (a.matches("\\d{1,2}:\\d{2}")) {
            LocalTime t = LocalTime.parse(a.length() == 4 ? "0" + a : a);
            at = ZonedDateTime.of(LocalDate.now(zone), t, zone);
            if (at.isBefore(now)) {
               at = at.plusDays(1);
            }
         } else {
            long secs = com.roccolanciotti.uhc.gui.ChatInput.parseTime(a.matches("\\d+") ? a + "m" : a);
            if (secs > 0) {
               at = now.plusSeconds(secs);
            }
         }
      }

      if (at == null) {
         at = now.plusMinutes(plugin.getConfig().getInt("discord.start-in-minutes", 15));
      }

      return "<t:" + at.toEpochSecond() + ":R>";
   }

   private static String centerBiome(UHCPlugin plugin, GameSettings s) {
      String fixed = cfg(plugin, "cero-cero", "");
      if (!fixed.isBlank()) {
         return fixed;
      }

      try {
         World w = plugin.worlds().overworld();
         if (w != null) {
            int x = s.integer(Options.BORDER_CENTER_X);
            int z = s.integer(Options.BORDER_CENTER_Z);
            String key = w.getBiome(x, w.getHighestBlockYAt(x, z), z).getKey().getKey();
            StringBuilder out = new StringBuilder();
            for (String part : key.split("_")) {
               if (!part.isEmpty()) {
                  out.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1)).append(' ');
               }
            }

            return out.toString().trim();
         }
      } catch (Throwable ignored) {
      }

      return "?";
   }

   private static String mention(UHCPlugin plugin, String name) {
      String id = plugin.getConfig().getString("discord-results.users." + name.toLowerCase(Locale.ROOT));
      return id != null && !id.isBlank() ? "<@" + id + ">" : "@" + name;
   }

   private static String scenarioLines(UHCPlugin plugin) {
      ConfigurationSection emojis = plugin.getConfig().getConfigurationSection("discord.emojis");
      String def = cfg(plugin, "default-emoji", "✦");
      List<String> out = new ArrayList<>();
      for (Scenario sc : plugin.scenarios().enabledScenarios()) {
         String id = sc.id();
         // Los que vienen activos de fábrica no son "scenarios" para el anuncio
         if (List.of("mace", "combat-log").contains(id)) {
            continue;
         }

         String emoji = emojis != null && emojis.contains(id) ? emojis.getString(id, def) : DEFAULT_EMOJIS.getOrDefault(id, def);
         out.add("> *⟡  " + emoji + "  " + detail(plugin, sc) + "*");
         String desc = shortDesc(plugin, id);
         if (!desc.isEmpty() && plugin.getConfig().getBoolean("discord.scenario-descriptions", true)) {
            out.add("> -# " + desc);
         }
      }

      return out.isEmpty() ? "> *⟡  Vanilla+*" : String.join("\n", out);
   }

   /** Primera oración "pública" de la descripción del scenario (máx. ~150 caracteres). */
   private static String shortDesc(UHCPlugin plugin, String id) {
      List<String> lines = new ArrayList<>();
      for (String line : plugin.messages().rawList("scenario." + id + ".desc")) {
         lines.add(DiscordTemplate.plain(line).trim());
      }

      String text = DiscordTemplate.publicDescription(plugin, String.join(" ", lines)).replaceAll("\\s+", " ").trim();
      if (text.isEmpty()) {
         return "";
      }

      String[] sentences = text.split("(?<=[.!?])\\s+");
      String first = sentences[0];
      if (first.length() < 60 && sentences.length > 1) {
         first = first + " " + sentences[1];
      }

      if (first.length() > 160) {
         first = first.substring(0, 157).trim() + "...";
      }

      return first.replace("*", "\\*").replace("_", "\\_");
   }

   private static String name(UHCPlugin plugin, String id) {
      return plugin.messages().plain("scenario." + id + ".name");
   }

   /** Nombre del scenario con sus valores más importantes. */
   private static String detail(UHCPlugin plugin, Scenario sc) {
      GameSettings s = plugin.game().settings();
      String id = sc.id();
      ConfigurationSection st = sc.settings();
      String n = name(plugin, id);
      try {
         switch (id) {
            case "apple-rate": {
               double r = s.decimal(Options.APPLE_RATE);
               String rate = r < 0 ? "vanilla" : (r == Math.rint(r) ? String.valueOf((long)r) : String.valueOf(r)) + "%";
               String extra = s.bool(Options.APPLE_ALL_LEAVES) ? " (Todos los árboles dropean)" : "";
               return n + " " + rate + extra;
            }
            case "sculk-nerf":
               return n + " - " + s.integer(Options.SCULK_XP_PERCENT) + "% de XP";
            case "cobweb-limit":
               return n + " " + st.getInt("limit", 8);
            case "death-chest":
               return st.getBoolean("explode", false) ? n + " y TimeBomb de " + st.getInt("seconds", 30) + " seg" : n;
            case "hasty-boys": {
               List<String> parts = new ArrayList<>();
               if (st.getInt("efficiency", 3) > 0) {
                  parts.add("Effy " + st.getInt("efficiency", 3));
               }

               if (st.getInt("unbreaking", 3) > 0) {
                  parts.add("Unbreaking " + st.getInt("unbreaking", 3));
               }

               if (st.getInt("fortune", 0) > 0) {
                  parts.add("Fortuna " + st.getInt("fortune", 0));
               }

               return parts.isEmpty() ? n : n + " - " + String.join(" y ", parts);
            }
            case "backpacks":
               return n + " (" + st.getInt("rows", 3) * 9 + " slots)";
            case "golden-heads":
               return s.bool(Options.HEAD_POLE) ? n + " + cabeza en valla" : n;
            case "banned-enchants": {
               ConfigurationSection lim = st.getConfigurationSection("limits");
               if (lim == null || lim.getKeys(false).isEmpty()) {
                  return n;
               }

               List<String> parts = new ArrayList<>();
               for (String k : lim.getKeys(false)) {
                  int v = lim.getInt(k);
                  String pretty = Character.toUpperCase(k.charAt(0)) + k.substring(1).replace('_', ' ');
                  parts.add(v <= 0 ? pretty : pretty + " " + v);
               }

               return n + " - " + String.join(", ", parts);
            }
            default:
               return n;
         }
      } catch (Throwable ex) {
         return n;
      }
   }
}
