package com.roccolanciotti.uhc.stats;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.roccolanciotti.uhc.UHCPlugin;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * API web (HTTP, JSON, solo lectura) de las estadísticas del UHC.
 *
 * <pre>
 * GET /api                         índice con los endpoints
 * GET /api/player/{nombre|uuid}    estadísticas de un jugador
 * GET /api/players                 lista de jugadores registrados
 * GET /api/top?by=kills&limit=10   ranking (kills, deaths, games, ironmans, papermans, gapples, best-game, kd)
 * GET /api/general                 totales del servidor, mejor dúo y récord
 * </pre>
 *
 * Config (config.yml → stats-api): enabled, port, bind, token, cors.
 * Con token, se pasa como ?token=... o con el header "Authorization: Bearer ...".
 */
public final class StatsApi {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
   private static final List<String> TOP_KEYS = List.of("elo", "pvp-damage", "best-damage", "kills", "deaths", "games", "ironmans", "papermans", "gapples", "best-game", "kd");
   private final UHCPlugin plugin;
   private final StatsService stats;
   private HttpServer server;

   public StatsApi(UHCPlugin plugin, StatsService stats) {
      this.plugin = plugin;
      this.stats = stats;
   }

   public void start() {
      if (!this.plugin.getConfig().getBoolean("stats-api.enabled", false)) {
         return;
      }

      int port = this.plugin.getConfig().getInt("stats-api.port", 8085);
      String bind = this.plugin.getConfig().getString("stats-api.bind", "0.0.0.0");
      try {
         this.server = HttpServer.create(new InetSocketAddress(bind, port), 0);
         this.server.createContext("/api", this::handle);
         this.server.setExecutor(Executors.newFixedThreadPool(2, r -> {
            Thread t = new Thread(r, "UHC-StatsApi");
            t.setDaemon(true);
            return t;
         }));
         this.server.start();
         this.plugin.getLogger().info("API de estadísticas activa en el puerto " + port + " (http://<ip>:" + port + "/api)");
      } catch (IOException | RuntimeException ex) {
         this.server = null;
         this.plugin.getLogger().warning("No se pudo abrir la API de estadísticas en el puerto " + port + ": " + ex.getMessage());
      }
   }

   public boolean running() {
      return this.server != null;
   }

   public int port() {
      return this.server != null ? this.server.getAddress().getPort() : -1;
   }

   public void restart() {
      this.stop();
      this.start();
   }

   public void stop() {
      if (this.server != null) {
         this.server.stop(0);
         this.server = null;
      }
   }

   // ------------------------------------------------------------------ HTTP

   private void handle(HttpExchange ex) throws IOException {
      try {
         if (this.plugin.getConfig().getBoolean("stats-api.cors", true)) {
            ex.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
            ex.getResponseHeaders().add("Access-Control-Allow-Headers", "Authorization");
         }

         if ("OPTIONS".equalsIgnoreCase(ex.getRequestMethod())) {
            ex.sendResponseHeaders(204, -1L);
            return;
         }

         if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            this.send(ex, 405, error("Solo se permite GET"));
            return;
         }

         Map<String, String> q = query(ex.getRequestURI().getRawQuery());
         String token = this.plugin.getConfig().getString("stats-api.token", "");
         if (token != null && !token.isBlank()) {
            String auth = ex.getRequestHeaders().getFirst("Authorization");
            String given = auth != null && auth.startsWith("Bearer ") ? auth.substring(7).trim() : q.get("token");
            if (!token.equals(given)) {
               this.send(ex, 401, error("Token inválido o ausente"));
               return;
            }
         }

         String path = ex.getRequestURI().getPath().replaceAll("/+$", "");
         String[] parts = path.split("/");
         // parts: ["", "api", ...]
         JsonObject body;
         int code = 200;
         if (parts.length <= 2) {
            body = this.index();
         } else {
            String what = parts[2].toLowerCase(Locale.ROOT);
            switch (what) {
               case "player" -> {
                  if (parts.length < 4) {
                     code = 400;
                     body = error("Falta el jugador: /api/player/{nombre|uuid}");
                  } else {
                     String who = URLDecoder.decode(parts[3], StandardCharsets.UTF_8);
                     body = this.sync(() -> this.player(who));
                     if (body == null) {
                        code = 404;
                        body = error("Jugador no encontrado (no jugó ninguna partida)");
                     }
                  }
               }
               case "players" -> body = this.sync(this::players);
               case "top" -> {
                  String by = q.getOrDefault("by", "kills").toLowerCase(Locale.ROOT);
                  int limit = parseInt(q.get("limit"), 10);
                  if (!TOP_KEYS.contains(by)) {
                     code = 400;
                     body = error("'by' tiene que ser uno de " + TOP_KEYS);
                  } else {
                     body = this.sync(() -> this.top(by, Math.max(1, Math.min(100, limit))));
                  }
               }
               case "general" -> body = this.sync(this::general);
               case "ranks" -> body = this.sync(this::ranks);
               default -> {
                  code = 404;
                  body = error("Endpoint desconocido. Mirá /api");
               }
            }
         }

         this.send(ex, code, body);
      } catch (Throwable t) {
         this.send(ex, 500, error("Error interno: " + t.getClass().getSimpleName()));
      } finally {
         ex.close();
      }
   }

   private void send(HttpExchange ex, int code, JsonObject body) throws IOException {
      byte[] data = GSON.toJson(body).getBytes(StandardCharsets.UTF_8);
      ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
      ex.sendResponseHeaders(code, data.length);
      try (OutputStream os = ex.getResponseBody()) {
         os.write(data);
      }
   }

   /** Los datos se leen en el hilo principal del server (stats.yml no es thread-safe). */
   private JsonObject sync(Supplier<JsonObject> s) throws Exception {
      Future<JsonObject> f = Bukkit.getScheduler().callSyncMethod(this.plugin, s::get);
      return f.get(5L, TimeUnit.SECONDS);
   }

   private static JsonObject error(String msg) {
      JsonObject o = new JsonObject();
      o.addProperty("error", msg);
      return o;
   }

   private static Map<String, String> query(String raw) {
      Map<String, String> m = new HashMap<>();
      if (raw != null) {
         for (String kv : raw.split("&")) {
            int i = kv.indexOf('=');
            if (i > 0) {
               m.put(URLDecoder.decode(kv.substring(0, i), StandardCharsets.UTF_8), URLDecoder.decode(kv.substring(i + 1), StandardCharsets.UTF_8));
            }
         }
      }

      return m;
   }

   private static int parseInt(String s, int def) {
      try {
         return s == null ? def : Integer.parseInt(s.trim());
      } catch (NumberFormatException ex) {
         return def;
      }
   }

   // ------------------------------------------------------------------ datos

   private YamlConfiguration yaml() {
      return this.stats.yaml();
   }

   private JsonObject index() {
      JsonObject o = new JsonObject();
      o.addProperty("plugin", "AtlasUHC");
      String ver = "?";
      try {
         ver = this.plugin.getPluginMeta().getVersion();
      } catch (Throwable ignored) {
      }

      o.addProperty("version", ver);
      JsonArray eps = new JsonArray();
      eps.add("GET /api/player/{nombre|uuid}");
      eps.add("GET /api/players");
      eps.add("GET /api/top?by=kills&limit=10  (by: " + String.join(", ", TOP_KEYS) + ")");
      eps.add("GET /api/general");
      eps.add("GET /api/ranks  (rangos de ELO y su ELO mínimo)");
      o.add("endpoints", eps);
      return o;
   }

   private ConfigurationSection all() {
      return this.yaml().getConfigurationSection("players");
   }

   private String findUuid(String who) {
      ConfigurationSection all = this.all();
      if (all == null) {
         return null;
      }

      try {
         String u = UUID.fromString(who).toString();
         return all.isConfigurationSection(u) ? u : null;
      } catch (IllegalArgumentException ignored) {
      }

      for (String k : all.getKeys(false)) {
         if (who.equalsIgnoreCase(all.getString(k + ".name", ""))) {
            return k;
         }
      }

      return null;
   }

   private static double kd(ConfigurationSection s) {
      return Math.round(s.getInt("kills") / (double)Math.max(1, s.getInt("deaths")) * 100.0) / 100.0;
   }

   /** {clave, cantidad, porcentaje} de la entrada más alta de una sección numérica. */
   private static JsonObject topEntry(ConfigurationSection sec, boolean weapon) {
      if (sec == null) {
         return null;
      }

      String best = null;
      int max = 0;
      int total = 0;
      for (String k : sec.getKeys(false)) {
         int v = sec.getInt(k);
         total += v;
         if (v > max) {
            max = v;
            best = k;
         }
      }

      if (best == null) {
         return null;
      }

      JsonObject o = new JsonObject();
      o.addProperty("id", best);
      if (weapon) {
         o.addProperty("name", StatsService.weaponName(best));
      }

      o.addProperty("count", max);
      o.addProperty("percent", Math.round(max * 1000.0 / Math.max(1, total)) / 10.0);
      return o;
   }

   private static JsonObject section(ConfigurationSection sec) {
      JsonObject o = new JsonObject();
      if (sec != null) {
         for (String k : sec.getKeys(false)) {
            o.addProperty(k, sec.getInt(k));
         }
      }

      return o;
   }

   private JsonObject player(String who) {
      String uuid = this.findUuid(who);
      if (uuid == null) {
         return null;
      }

      ConfigurationSection s = this.all().getConfigurationSection(uuid);
      JsonObject o = new JsonObject();
      o.addProperty("uuid", uuid);
      o.addProperty("name", s.getString("name", "?"));
      int elo = s.getInt("elo", EloService.START);
      o.addProperty("elo", elo);
      if (this.stats.elo() != null) {
         o.addProperty("rank", this.stats.elo().rankOf(elo).name());
      }

      o.addProperty("eloLastChange", s.getInt("elo-last", 0));
      o.addProperty("eloPeak", s.getInt("elo-peak", elo));
      o.addProperty("games", s.getInt("games"));
      o.addProperty("pvpDamage", s.getInt("pvp-damage"));
      o.addProperty("bestDamage", s.getInt("best-damage"));
      o.addProperty("kills", s.getInt("kills"));
      o.addProperty("deaths", s.getInt("deaths"));
      o.addProperty("kd", kd(s));
      o.addProperty("ironmans", s.getInt("ironmans"));
      o.addProperty("papermans", s.getInt("papermans"));
      o.addProperty("goldenApples", s.getInt("gapples"));
      o.addProperty("bestGameKills", s.getInt("best-game"));
      o.add("mostUsedWeapon", topEntry(s.getConfigurationSection("weapon-use"), true));
      o.add("topKillWeapon", topEntry(s.getConfigurationSection("weapons"), true));
      JsonObject dim = topEntry(s.getConfigurationSection("dims"), false);
      if (dim != null) {
         dim.addProperty("seconds", dim.get("count").getAsInt());
         dim.remove("count");
      }

      o.add("favoriteDimension", dim);
      o.add("dimensionSeconds", section(s.getConfigurationSection("dims")));
      o.add("killsByWeapon", section(s.getConfigurationSection("weapons")));
      o.add("hitsByWeapon", section(s.getConfigurationSection("weapon-use")));
      ConfigurationSection mates = s.getConfigurationSection("mates");
      JsonObject best = null;
      if (mates != null) {
         int bk = -1;
         int bg = -1;
         for (String m : mates.getKeys(false)) {
            int k = mates.getInt(m + ".kills");
            int g = mates.getInt(m + ".games");
            if (k > bk || k == bk && g > bg) {
               bk = k;
               bg = g;
               best = new JsonObject();
               best.addProperty("uuid", m);
               best.addProperty("name", this.yaml().getString("players." + m + ".name", "?"));
               best.addProperty("gamesTogether", g);
               best.addProperty("killsTogether", k);
            }
         }
      }

      o.add("bestTeammate", best);
      return o;
   }

   private JsonObject ranks() {
      JsonArray arr = new JsonArray();
      if (this.stats.elo() != null) {
         for (EloService.Rank r : this.stats.elo().ranks()) {
            JsonObject o = new JsonObject();
            o.addProperty("name", r.name());
            o.addProperty("minElo", r.min());
            o.addProperty("color", r.color());
            arr.add(o);
         }
      }

      JsonObject o = new JsonObject();
      o.addProperty("startElo", EloService.START);
      o.add("ranks", arr);
      return o;
   }

   private JsonObject players() {
      JsonArray arr = new JsonArray();
      ConfigurationSection all = this.all();
      if (all != null) {
         for (String k : all.getKeys(false)) {
            JsonObject p = new JsonObject();
            p.addProperty("uuid", k);
            p.addProperty("name", all.getString(k + ".name", "?"));
            p.addProperty("games", all.getInt(k + ".games"));
            arr.add(p);
         }
      }

      JsonObject o = new JsonObject();
      o.addProperty("count", arr.size());
      o.add("players", arr);
      return o;
   }

   private JsonObject top(String by, int limit) {
      record R(String uuid, String name, double value) {
      }

      List<R> rows = new ArrayList<>();
      ConfigurationSection all = this.all();
      if (all != null) {
         for (String k : all.getKeys(false)) {
            ConfigurationSection s = all.getConfigurationSection(k);
            if (s == null) {
               continue;
            }

            double v = by.equals("kd") ? kd(s) : by.equals("elo") ? s.getInt("elo", EloService.START) : s.getInt(by);
            if (v > 0 && (!by.equals("elo") || s.getInt("games") > 0)) {
               rows.add(new R(k, s.getString("name", "?"), v));
            }
         }
      }

      rows.sort((a, b) -> Double.compare(b.value(), a.value()));
      JsonArray arr = new JsonArray();
      for (int i = 0; i < Math.min(limit, rows.size()); i++) {
         R r = rows.get(i);
         JsonObject p = new JsonObject();
         p.addProperty("rank", i + 1);
         p.addProperty("uuid", r.uuid());
         p.addProperty("name", r.name());
         if (by.equals("elo") && this.stats.elo() != null) {
            p.addProperty("rank", this.stats.elo().rankOf((int)r.value()).name());
         }

         if (by.equals("kd")) {
            p.addProperty("value", r.value());
         } else {
            p.addProperty("value", (int)r.value());
         }

         arr.add(p);
      }

      JsonObject o = new JsonObject();
      o.addProperty("by", by);
      o.add("top", arr);
      return o;
   }

   private JsonObject general() {
      int kills = 0;
      int deaths = 0;
      int papermans = 0;
      int ironmans = 0;
      int gapples = 0;
      int players = 0;
      String recordName = null;
      String recordUuid = null;
      int record = 0;
      JsonObject duo = null;
      int duoKills = -1;
      int duoGames = -1;
      ConfigurationSection all = this.all();
      if (all != null) {
         for (String k : all.getKeys(false)) {
            ConfigurationSection s = all.getConfigurationSection(k);
            if (s == null) {
               continue;
            }

            players++;
            kills += s.getInt("kills");
            deaths += s.getInt("deaths");
            papermans += s.getInt("papermans");
            ironmans += s.getInt("ironmans");
            gapples += s.getInt("gapples");
            if (s.getInt("best-game") > record) {
               record = s.getInt("best-game");
               recordName = s.getString("name", "?");
               recordUuid = k;
            }

            ConfigurationSection m = s.getConfigurationSection("mates");
            if (m != null) {
               for (String other : m.getKeys(false)) {
                  int dk = m.getInt(other + ".kills");
                  int dg = m.getInt(other + ".games");
                  if (dk > duoKills || dk == duoKills && dg > duoGames) {
                     duoKills = dk;
                     duoGames = dg;
                     duo = new JsonObject();
                     JsonArray names = new JsonArray();
                     names.add(s.getString("name", "?"));
                     names.add(this.yaml().getString("players." + other + ".name", "?"));
                     duo.add("players", names);
                     duo.addProperty("killsTogether", dk);
                     duo.addProperty("gamesTogether", dg);
                  }
               }
            }
         }
      }

      JsonObject o = new JsonObject();
      o.addProperty("players", players);
      o.addProperty("totalKills", kills);
      o.addProperty("totalDeaths", deaths);
      o.addProperty("totalPapermans", papermans);
      o.addProperty("totalIronmans", ironmans);
      o.addProperty("totalGoldenApples", gapples);
      o.add("bestDuo", duo);
      if (recordName != null) {
         JsonObject r = new JsonObject();
         r.addProperty("uuid", recordUuid);
         r.addProperty("name", recordName);
         r.addProperty("kills", record);
         o.add("recordGame", r);
      } else {
         o.add("recordGame", null);
      }

      o.add("topKillers", this.top("kills", 3).get("top"));
      return o;
   }
}
