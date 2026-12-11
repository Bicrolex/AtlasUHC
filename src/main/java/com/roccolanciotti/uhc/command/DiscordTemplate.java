package com.roccolanciotti.uhc.command;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.gui.OptionFormat;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.settings.GameSettings;
import com.roccolanciotti.uhc.settings.Option;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.util.Durations;
import com.roccolanciotti.uhc.util.Messages;
import com.roccolanciotti.uhc.util.Text;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * /uhc discord: arma un anuncio del UHC (host, modo, tiempos, borde, reglas y scenarios)
 * listo para copiar y pegar en Discord. El formato se edita en plugins/UHC/discord-template.md.
 */
public final class DiscordTemplate {
   private DiscordTemplate() {
   }

   /**
    * Saca de la descripción las frases que son para el staff (opciones, comandos, "clic derecho"...).
    * Las frases a ocultar se configuran en config.yml » discord.hide-description-with.
    */
   static String publicDescription(UHCPlugin plugin, String text) {
      List<String> hide = plugin.getConfig().getStringList("discord.hide-description-with");
      if (hide.isEmpty()) {
         hide = List.of("Opcional", "Optional", "/uhc", "clic derecho", "right click", "click derecho");
      }

      StringBuilder out = new StringBuilder();
      for (String sentence : text.split("(?<=[.!?])\\s+")) {
         String low = sentence.toLowerCase(java.util.Locale.ROOT);
         boolean skip = false;
         for (String h : hide) {
            if (!h.isBlank() && low.contains(h.toLowerCase(java.util.Locale.ROOT))) {
               skip = true;
               break;
            }
         }

         if (!skip && !sentence.isBlank()) {
            if (out.length() > 0) {
               out.append(' ');
            }

            out.append(sentence.trim());
         }
      }

      return out.toString();
   }

   static String plain(String mini) {
      return PlainTextComponentSerializer.plainText().serialize(Text.parse(mini));
   }

   private static String value(UHCPlugin plugin, Option o) {
      return plain(OptionFormat.value(plugin.messages(), plugin.game().settings(), o));
   }

   private static String yesNo(UHCPlugin plugin, boolean v) {
      return plain(plugin.messages().raw(v ? "discord.word-yes" : "discord.word-no"));
   }

   public static Map<String, String> placeholders(UHCPlugin plugin) {
      GameSettings s = plugin.game().settings();
      Messages m = plugin.messages();
      Map<String, String> ph = new LinkedHashMap<>();
      String ip = plugin.customScoreboard() != null ? plugin.customScoreboard().ip() : "";
      ph.put("ip", ip == null ? "" : ip);
      ph.put("server", plain(plugin.getConfig().getString("server-name", "UHC")));
      ph.put("date", LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
      ph.put("host", plugin.game().hostName() != null ? plugin.game().hostName() : plain(m.raw("hud.no-host")));
      String mode = s.choice(Options.TEAM_MODE);
      String modeText = plain(m.raw("value.choice." + mode.toLowerCase(Locale.ROOT)));
      if (mode.equals("CHOSEN") || mode.equals("RANDOM")) {
         modeText = "To" + s.integer(Options.TEAM_SIZE) + " · " + modeText;
      }

      ph.put("team-mode", modeText);
      ph.put("team-size", String.valueOf(s.integer(Options.TEAM_SIZE)));
      ph.put("pvp", s.integer(Options.PVP_TIME) <= 0 ? plain(m.raw("discord.from-start")) : Durations.display(s.integer(Options.PVP_TIME)));
      ph.put("meetup", Durations.display(s.integer(Options.MEETUP_TIME)));
      ph.put("final-heal", s.bool(Options.FINAL_HEAL) ? Durations.display(s.integer(Options.FINAL_HEAL_TIME)) : yesNo(plugin, false));
      ph.put("late-scatter", value(plugin, Options.LATE_SCATTER_TIME));
      int initial = s.integer(Options.BORDER_INITIAL);
      int fin = s.integer(Options.BORDER_FINAL);
      ph.put("border-initial", initial + "x" + initial + " (±" + initial / 2 + ")");
      ph.put("border-final", fin + "x" + fin + " (±" + fin / 2 + ")");
      String meetupMode = s.choice(Options.MEETUP_MODE);
      String detail;
      switch (meetupMode) {
         case "JUMPS": {
            List<String> jumps = new ArrayList<>();
            for (String j : s.list(Options.BORDER_JUMPS)) {
               String[] p = j.split(":");
               if (p.length == 2) {
                  jumps.add("+" + p[0].trim() + "m → " + p[1].trim());
               }
            }

            detail = String.join(", ", jumps);
            break;
         }
         case "TP_CENTER":
            detail = plain(m.raw("discord.tp-center"));
            break;
         default:
            double speed = com.roccolanciotti.uhc.game.BorderService.gradualSpeed(s);
            detail = speed + " " + plain(m.raw("discord.blocks-per-second"));
      }

      ph.put("meetup-mode", plain(m.raw("value.choice." + meetupMode.toLowerCase(Locale.ROOT))) + " (" + detail + ")");
      ph.put("border-outside", s.bool(Options.BORDER_TELEPORT) ? plain(m.raw("discord.border-tp")) : value(plugin, Options.BORDER_DAMAGE));
      ph.put("nether", dimension(plugin, Options.NETHER, Options.NETHER_CLOSE_TIME, Options.NETHER_CLOSE_BORDER));
      ph.put("end", dimension(plugin, Options.END, Options.END_CLOSE_TIME, Options.END_CLOSE_BORDER));
      ph.put("final-dimension", plain(m.raw("value.choice." + s.choice(Options.FINAL_DIMENSION).toLowerCase(Locale.ROOT))));
      ph.put("apple-rate", value(plugin, Options.APPLE_RATE) + (s.bool(Options.APPLE_ALL_LEAVES) ? " " + plain(m.raw("discord.all-leaves")) : ""));
      ph.put("flint-rate", plugin.scenarios().isEnabled("cutclean") ? "100% (CutClean)" : "Vanilla");
      ph.put("golden-heads", yesNo(plugin, s.bool(Options.GOLDEN_HEADS)));
      ph.put("notch-apples", yesNo(plugin, !plugin.scenarios().isEnabled("notchless")));
      ph.put("natural-regen", yesNo(plugin, s.bool(Options.NATURAL_REGEN)));
      ph.put("potions", yesNo(plugin, true));
      ph.put("strength", plugin.scenarios().isEnabled("no-strength-2") ? "Sin Fuerza II" : "Vanilla");
      ph.put("pearl-damage", value(plugin, Options.PEARL_DAMAGE));
      ph.put("friendly-fire", yesNo(plugin, s.bool(Options.FRIENDLY_FIRE)));
      ph.put("anti-dig-down", yesNo(plugin, s.bool(Options.ANTI_DIG_DOWN)));
      ph.put("mace", yesNo(plugin, s.bool(Options.MACE)));
      ph.put("version", s.choice(Options.GAME_VERSION));
      List<Scenario> enabled = plugin.scenarios().enabledScenarios();
      List<String> names = new ArrayList<>();
      StringBuilder list = new StringBuilder();
      for (Scenario sc : enabled) {
         String name = plain(m.raw("scenario." + sc.id() + ".name"));
         names.add(name);
         List<String> desc = new ArrayList<>();
         for (String line : m.rawList("scenario." + sc.id() + ".desc")) {
            desc.add(plain(line).trim());
         }

         if (list.length() > 0) {
            list.append('\n');
         }

         list.append("> **").append(name).append("**");
         String text = publicDescription(plugin, String.join(" ", desc));
         if (!text.isEmpty()) {
            list.append(" — ").append(text);
         }
      }

      ph.put("scenario-count", String.valueOf(enabled.size()));
      ph.put("scenario-names", enabled.isEmpty() ? plain(m.raw("discord.vanilla")) : String.join(", ", names));
      ph.put("scenarios", enabled.isEmpty() ? "> " + plain(m.raw("discord.vanilla")) : list.toString());
      ph.put("players", String.valueOf(plugin.getServer().getOnlinePlayers().size()));
      return ph;
   }

   private static String dimension(UHCPlugin plugin, Option on, Option closeTime, Option closeBorder) {
      GameSettings s = plugin.game().settings();
      if (!s.bool(on)) {
         return yesNo(plugin, false);
      } else {
         List<String> parts = new ArrayList<>();
         if (s.integer(closeTime) >= 0) {
            parts.add(plain(plugin.messages().raw("discord.closes-at")) + " " + Durations.display(s.integer(closeTime)));
         }

         if (s.integer(closeBorder) > 0) {
            parts.add(plain(plugin.messages().raw("discord.closes-border")) + " " + s.integer(closeBorder));
         }

         return yesNo(plugin, true) + (parts.isEmpty() ? "" : " (" + String.join(", ", parts) + ")");
      }
   }

   public static String build(UHCPlugin plugin) throws java.io.IOException {
      File f = new File(plugin.getDataFolder(), "discord-template.md");
      if (!f.exists()) {
         plugin.saveResource("discord-template.md", false);
      }

      String text = Files.readString(f.toPath(), StandardCharsets.UTF_8);
      for (Map.Entry<String, String> e : placeholders(plugin).entrySet()) {
         text = text.replace("{" + e.getKey() + "}", e.getValue());
      }

      return text.strip();
   }

   public static void send(UHCPlugin plugin, CommandSender sender) {
      send(plugin, sender, null);
   }

   public static void send(UHCPlugin plugin, CommandSender sender, String start) {
      Messages m = plugin.messages();
      String text;
      try {
         text = DiscordAnnounce.build(plugin, start);
         Files.writeString(new File(plugin.getDataFolder(), "discord-uhc.md").toPath(), text, StandardCharsets.UTF_8);
      } catch (Exception ex) {
         m.send(sender, "discord.error", "error", String.valueOf(ex.getMessage()));
         return;
      }

      if (DiscordWebhook.configured(plugin)) {
         DiscordWebhook.post(plugin, sender, text);
         return;
      }

      if (sender instanceof Player p) {
         Component button = m.get("discord.copy-button")
            .clickEvent(ClickEvent.copyToClipboard(text))
            .hoverEvent(HoverEvent.showText(Component.text(text.length() > 600 ? text.substring(0, 600) + "…" : text)));
         p.sendMessage(m.prefixed("discord.ready", "chars", String.valueOf(text.length())));
         p.sendMessage(button);
      } else {
         sender.sendMessage(text);
      }

      m.send(sender, "discord.saved");
      m.send(sender, "discord.no-webhook");
   }

   /** /uhc discord webhook <url>: guarda el webhook del canal de anuncios. */
   public static void setWebhook(UHCPlugin plugin, CommandSender sender, String url) {
      plugin.getConfig().set("discord.webhook-url", url.trim());
      plugin.saveConfig();
      if (DiscordWebhook.configured(plugin)) {
         plugin.messages().send(sender, "discord.webhook-set");
      } else {
         plugin.messages().send(sender, "discord.webhook-invalid");
      }
   }

   /** /uhc discord webhookwins <url>: guarda el webhook del canal de wins/resultados. */
   public static void setWinsWebhook(UHCPlugin plugin, CommandSender sender, String url) {
      plugin.getConfig().set("discord.wins-webhook-url", url.trim());
      plugin.saveConfig();
      String u = url.trim();
      if (u.startsWith("https://discord.com/api/webhooks/") || u.startsWith("https://discordapp.com/api/webhooks/")
         || u.startsWith("https://ptb.discord.com/api/webhooks/") || u.startsWith("https://canary.discord.com/api/webhooks/")) {
         plugin.messages().send(sender, "discord.webhook-set");
      } else {
         plugin.messages().send(sender, "discord.webhook-invalid");
      }
   }

   /** /uhc discord test: mensaje corto para probar el webhook. */
   public static void test(UHCPlugin plugin, CommandSender sender) {
      DiscordWebhook.post(plugin, sender, "✅ Prueba del plugin UHC: el webhook funciona.");
   }

   /** Al terminar la partida: manda los resultados solo si discord.auto-results está activo. */
   public static void autoResults(UHCPlugin plugin) {
      if (plugin.getConfig().getBoolean("discord.auto-results", true) && DiscordWebhook.winsConfigured(plugin)) {
         sendWin(plugin, null);
      }
   }

   // ------------------------------------------------ resultados (/uhc discord win)

   /** Mención de Discord: &lt;@id&gt; si el jugador está vinculado con /uhc discord link, si no @Nombre. */
   private static String mention(UHCPlugin plugin, String name) {
      if (name == null || name.isBlank()) {
         return "N/A";
      } else {
         String id = plugin.getConfig().getString("discord-results.users." + name.toLowerCase(Locale.ROOT));
         return id != null && !id.isBlank() ? "<@" + id + ">" : "@" + name;
      }
   }

   private static String mentions(UHCPlugin plugin, Object raw) {
      List<String> out = new ArrayList<>();
      if (raw instanceof List<?> list) {
         for (Object o : list) {
            out.add(mention(plugin, String.valueOf(o)));
         }
      }

      return out.isEmpty() ? "N/A" : String.join(" ", out);
   }

   public static void sendWin(UHCPlugin plugin, CommandSender sender) {
      Messages m = plugin.messages();
      Map<String, Object> r = com.roccolanciotti.uhc.game.ResultTracker.lastResult();
      if (r == null) {
         if (sender != null) {
            m.send(sender, "discord.no-result");
         }

         return;
      }

      String text;
      try {
         File f = new File(plugin.getDataFolder(), "discord-win-template.md");
         if (!f.exists()) {
            plugin.saveResource("discord-win-template.md", false);
         }

         text = Files.readString(f.toPath(), StandardCharsets.UTF_8);
         Map<String, String> ph = new LinkedHashMap<>();
         ph.put("uhc-number", String.valueOf(r.getOrDefault("uhc-number", "?")));
         ph.put("date", String.valueOf(r.getOrDefault("date", "")));
         ph.put("host", mention(plugin, (String)r.get("host")));
         ph.put("paperman", mention(plugin, (String)r.get("paperman")));
         ph.put("ironman", mention(plugin, (String)r.get("ironman")));
         ph.put("first-death", mention(plugin, (String)r.get("first-death")));
         ph.put("first-blood-victim", mention(plugin, (String)r.get("first-blood-victim")));
         ph.put("first-blood-killer", mention(plugin, (String)r.get("first-blood-killer")));
         ph.put("top-killer", mention(plugin, (String)r.get("top-killer")));
         ph.put("top-kills", String.valueOf(r.getOrDefault("top-kills", 0)));
         ph.put("winners", mentions(plugin, r.get("winners")));
         ph.put("winner-team", r.get("winner-team") != null ? String.valueOf(r.get("winner-team")) : "");
         ph.put("runner-up", mentions(plugin, r.get("runner-up")));
         ph.put("runner-up-team", r.get("runner-up-team") != null ? String.valueOf(r.get("runner-up-team")) : "");
         for (Map.Entry<String, String> e : ph.entrySet()) {
            text = text.replace("{" + e.getKey() + "}", e.getValue());
         }

         text = text.strip();
         Files.writeString(new File(plugin.getDataFolder(), "discord-win.md").toPath(), text, StandardCharsets.UTF_8);
      } catch (Exception ex) {
         if (sender != null) {
            m.send(sender, "discord.error", "error", String.valueOf(ex.getMessage()));
         } else {
            plugin.getLogger().warning("No se pudo armar los resultados para Discord: " + ex.getMessage());
         }

         return;
      }

      if (DiscordWebhook.winsConfigured(plugin)) {
         DiscordWebhook.postWins(plugin, sender, text);
         return;
      }

      if (sender == null) {
         return;
      }

      if (sender instanceof Player p) {
         Component button = m.get("discord.copy-button")
            .clickEvent(ClickEvent.copyToClipboard(text))
            .hoverEvent(HoverEvent.showText(Component.text(text.length() > 600 ? text.substring(0, 600) + "…" : text)));
         p.sendMessage(m.prefixed("discord.win-ready", "number", String.valueOf(r.getOrDefault("uhc-number", "?"))));
         p.sendMessage(button);
      } else {
         sender.sendMessage(text);
      }

      m.send(sender, "discord.win-saved");
   }

   /** /uhc discord link <jugador> <id de Discord> — para que la plantilla mencione a la persona. */
   public static void link(UHCPlugin plugin, CommandSender sender, String player, String id) {
      if (!id.matches("\\d{15,21}") && !id.equalsIgnoreCase("borrar") && !id.equalsIgnoreCase("remove")) {
         plugin.messages().send(sender, "discord.bad-id");
         return;
      }

      String path = "discord-results.users." + player.toLowerCase(Locale.ROOT);
      boolean remove = !id.matches("\\d{15,21}");
      plugin.getConfig().set(path, remove ? null : id);
      plugin.saveConfig();
      plugin.messages().send(sender, remove ? "discord.unlinked" : "discord.linked", "player", player, "id", id);
   }

   /** /uhc discord numero <n> — número de la próxima partida (UHC 52, 53...). */
   public static void setNumber(UHCPlugin plugin, CommandSender sender, String raw) {
      try {
         int n = Math.max(1, Integer.parseInt(raw.trim()));
         plugin.getConfig().set("discord-results.uhc-number", n);
         plugin.saveConfig();
         plugin.messages().send(sender, "discord.number-set", "number", String.valueOf(n));
      } catch (NumberFormatException ex) {
         plugin.messages().send(sender, "discord.bad-number");
      }
   }
}
