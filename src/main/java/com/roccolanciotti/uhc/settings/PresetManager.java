package com.roccolanciotti.uhc.settings;

import com.roccolanciotti.uhc.UHCPlugin;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.regex.Pattern;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

public final class PresetManager {
   private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_-]{1,24}");
   private final UHCPlugin plugin;
   private File file;
   private YamlConfiguration yaml;
   private long loadedStamp;

   public PresetManager(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   public void load() {
      this.file = new File(this.plugin.getDataFolder(), "presets.yml");
      if (!this.file.exists()) {
         this.plugin.saveResource("presets.yml", false);
      }

      this.yaml = YamlConfiguration.loadConfiguration(this.file);
      this.loadedStamp = this.file.lastModified();
   }

   public static boolean validName(String name) {
      return name != null && NAME.matcher(name).matches();
   }

   private ConfigurationSection root() {
      // Si presets.yml se editó a mano (por ejemplo desde el panel del host), se vuelve a leer solo
      if (this.file != null && this.file.exists() && this.file.lastModified() != this.loadedStamp) {
         this.yaml = YamlConfiguration.loadConfiguration(this.file);
         this.loadedStamp = this.file.lastModified();
      }

      ConfigurationSection s = this.yaml.getConfigurationSection("presets");
      return s != null ? s : this.yaml.createSection("presets");
   }

   public List<String> names() {
      return new ArrayList<>(this.root().getKeys(false));
   }

   public String resolve(String name) {
      for (String n : this.names()) {
         if (n.equalsIgnoreCase(name)) {
            return n;
         }
      }

      return null;
   }

   private ConfigurationSection section(String name) {
      String real = this.resolve(name);
      return real == null ? null : this.root().getConfigurationSection(real);
   }

   public String description(String name) {
      ConfigurationSection s = this.section(name);
      return s == null ? "" : s.getString("description", "");
   }

   public Material icon(String name) {
      ConfigurationSection s = this.section(name);
      Material m = s == null ? null : Material.matchMaterial(s.getString("icon", "PAPER"));
      return m != null && m.isItem() && !m.isAir() ? m : Material.PAPER;
   }

   public String author(String name) {
      ConfigurationSection s = this.section(name);
      return s == null ? "" : s.getString("created-by", "");
   }

   public GameSettings settingsOf(String name) {
      ConfigurationSection s = this.section(name);
      GameSettings base = this.plugin.settings().defaults().copy();
      return s == null ? base : base.overlay(s.getConfigurationSection("settings"));
   }

   public List<String> scenariosOf(String name) {
      ConfigurationSection s = this.section(name);
      if (s != null && s.contains("scenarios")) {
         List<String> out = new ArrayList<>();

         for (String id : s.getStringList("scenarios")) {
            out.add(id.toLowerCase(Locale.ROOT));
         }

         return out;
      } else {
         return null;
      }
   }

   public boolean save(String name, GameSettings settings, List<String> scenarios, String by) {
      String real = this.resolve(name);
      String key = real != null ? real : name;
      // si se vuelve a guardar un preset que ya existía, conserva su ícono
      String oldIcon = real != null && this.section(real) != null ? this.section(real).getString("icon", "WRITABLE_BOOK") : "WRITABLE_BOOK";
      ConfigurationSection s = this.root().createSection(key);
      s.set("description", this.plugin.messages().plain("preset.saved-description", "player", by, "date", LocalDate.now().toString()));
      s.set("icon", oldIcon);
      s.set("created-by", by);
      settings.save(s.createSection("settings"));
      s.set("scenarios", new ArrayList<>(scenarios));
      return this.write();
   }

   /** Cambia el ícono con el que se muestra el preset en el menú. */
   public boolean setIcon(String name, Material icon) {
      String real = this.resolve(name);
      ConfigurationSection s = real == null ? null : this.section(real);
      if (s == null || icon == null || !icon.isItem() || icon.isAir()) {
         return false;
      }

      s.set("icon", icon.name());
      return this.write();
   }

   public boolean delete(String name) {
      String real = this.resolve(name);
      if (real == null) {
         return false;
      } else {
         this.root().set(real, null);
         return this.write();
      }
   }

   private boolean write() {
      try {
         this.yaml.save(this.file);
         this.loadedStamp = this.file.lastModified();
         return true;
      } catch (IOException var2) {
         this.plugin.getLogger().log(Level.WARNING, "No se pudo guardar presets.yml", (Throwable)var2);
         return false;
      }
   }
}
