package com.roccolanciotti.uhc.game;

import com.roccolanciotti.uhc.util.Text;
import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public final class GameLog {
   private static final DateTimeFormatter FILE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
   private static final DateTimeFormatter TEXT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
   private final String id;
   private final LocalDateTime started = LocalDateTime.now();
   private final List<Map<String, Object>> events = new ArrayList<>();
   private final Map<String, Object> header = new LinkedHashMap<>();

   public GameLog(String id) {
      this.id = id;
   }

   public String id() {
      return this.id;
   }

   public void header(String key, Object value) {
      this.header.put(key, value);
   }

   public void event(long gameSecond, String type, Map<String, Object> data) {
      Map<String, Object> e = new LinkedHashMap<>();
      e.put("time", Text.time(gameSecond));
      e.put("type", type);
      e.putAll(data);
      this.events.add(e);
   }

   public void save(
      JavaPlugin plugin, long durationSeconds, String result, Object winner, List<Map<String, Object>> participants, List<Map<String, Object>> teams
   ) {
      YamlConfiguration y = new YamlConfiguration();
      y.set("id", this.id);
      y.set("started", TEXT_FMT.format(this.started));
      y.set("ended", TEXT_FMT.format(LocalDateTime.now()));
      y.set("duration-seconds", durationSeconds);
      this.header.forEach(y::set);
      y.set("result", result);
      y.set("winner", winner);
      y.set("participants", participants);
      y.set("teams", teams);
      y.set("events", this.events);
      File dir = new File(plugin.getDataFolder(), "games");
      if (!dir.exists() && !dir.mkdirs()) {
         plugin.getLogger().warning("No se pudo crear la carpeta games/");
      }

      File f = new File(dir, FILE_FMT.format(this.started) + "_" + this.id + ".yml");

      try {
         y.save(f);
      } catch (IOException var12) {
         plugin.getLogger().log(Level.WARNING, "No se pudo guardar el registro de la partida", (Throwable)var12);
      }
   }
}
