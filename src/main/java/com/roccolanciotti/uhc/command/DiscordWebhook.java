package com.roccolanciotti.uhc.command;

import com.roccolanciotti.uhc.UHCPlugin;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;

/**
 * Publica mensajes en un canal de Discord por webhook (no hace falta un bot prendido).
 * config.yml » discord.webhook-url (o /uhc discord webhook <url>).
 * Los textos de más de 2000 caracteres se mandan en varios mensajes.
 */
public final class DiscordWebhook {
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

   private DiscordWebhook() {
   }

   public static String url(UHCPlugin plugin) {
      String u = plugin.getConfig().getString("discord.webhook-url", "");
      return u == null ? "" : u.trim();
   }

   /** Webhook del canal de wins (discord.wins-webhook-url). Si no está puesto, se usa el de los host. */
   public static String winsUrl(UHCPlugin plugin) {
      String u = plugin.getConfig().getString("discord.wins-webhook-url", "");
      u = u == null ? "" : u.trim();
      return valid(u) ? u : url(plugin);
   }

   public static boolean configured(UHCPlugin plugin) {
      return valid(url(plugin));
   }

   public static boolean winsConfigured(UHCPlugin plugin) {
      return valid(winsUrl(plugin));
   }

   private static boolean valid(String u) {
      return u.startsWith("https://discord.com/api/webhooks/") || u.startsWith("https://discordapp.com/api/webhooks/")
         || u.startsWith("https://ptb.discord.com/api/webhooks/") || u.startsWith("https://canary.discord.com/api/webhooks/");
   }

   /** Manda el texto al canal. Avisa a "sender" (en el hilo principal) si salió bien o mal. */
   public static void post(UHCPlugin plugin, CommandSender sender, String text) {
      post(plugin, sender, text, url(plugin), plugin.getConfig().getString("discord.ping-role", ""));
   }

   /** Resultados / wins: van al canal de wins (si está configurado) y con su propio rol a mencionar. */
   public static void postWins(UHCPlugin plugin, CommandSender sender, String text) {
      post(plugin, sender, text, winsUrl(plugin), plugin.getConfig().getString("discord.wins-ping-role", ""));
   }

   private static void post(UHCPlugin plugin, CommandSender sender, String text, String url, String role) {
      if (!valid(url)) {
         if (sender != null) {
            plugin.messages().send(sender, "discord.no-webhook");
         }

         return;
      }

      String content = role != null && !role.isBlank() ? (role.equalsIgnoreCase("everyone") ? "@everyone" : "<@&" + role.trim() + ">") + "\n" + text : text;
      List<String> parts = split(content, 1990);
      CompletableFuture<Integer> chain = CompletableFuture.completedFuture(204);
      for (String part : parts) {
         chain = chain.thenCompose(prev -> prev >= 300 ? CompletableFuture.completedFuture(prev) : send(url, part));
      }

      chain.whenComplete((status, err) -> Bukkit.getScheduler().runTask(plugin, () -> {
         if (sender == null) {
            if (err != null || status == null || status >= 300) {
               plugin.getLogger().warning("No se pudo mandar el mensaje a Discord: " + (err != null ? err.getMessage() : "HTTP " + status));
            }

            return;
         }

         if (err != null || status == null || status >= 300) {
            plugin.messages().send(sender, "discord.webhook-error", "error", err != null ? String.valueOf(err.getMessage()) : "HTTP " + status);
         } else {
            plugin.messages().send(sender, "discord.webhook-sent", "parts", String.valueOf(parts.size()));
         }
      }));
   }

   private static CompletableFuture<Integer> send(String url, String content) {
      String json = "{\"content\":\"" + escape(content) + "\",\"allowed_mentions\":{\"parse\":[\"roles\",\"users\",\"everyone\"]}}";
      HttpRequest req = HttpRequest.newBuilder(URI.create(url))
         .timeout(Duration.ofSeconds(15))
         .header("Content-Type", "application/json")
         .POST(HttpRequest.BodyPublishers.ofString(json))
         .build();
      return HTTP.sendAsync(req, HttpResponse.BodyHandlers.discarding()).thenApply(HttpResponse::statusCode);
   }

   private static List<String> split(String text, int max) {
      List<String> out = new ArrayList<>();
      String rest = text;
      while (rest.length() > max) {
         int cut = rest.lastIndexOf('\n', max);
         if (cut < max / 2) {
            cut = max;
         }

         out.add(rest.substring(0, cut));
         rest = rest.substring(cut).replaceFirst("^\n", "");
      }

      if (!rest.isBlank()) {
         out.add(rest);
      }

      return out;
   }

   private static String escape(String s) {
      StringBuilder b = new StringBuilder(s.length() + 16);
      for (char c : s.toCharArray()) {
         switch (c) {
            case '"' -> b.append("\\\"");
            case '\\' -> b.append("\\\\");
            case '\n' -> b.append("\\n");
            case '\r' -> {
            }
            case '\t' -> b.append("\\t");
            default -> {
               if (c < 0x20) {
                  b.append(String.format("\\u%04x", (int)c));
               } else {
                  b.append(c);
               }
            }
         }
      }

      return b.toString();
   }
}
