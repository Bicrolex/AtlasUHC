package com.roccolanciotti.uhc.scenario;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.gui.Menu;
import com.roccolanciotti.uhc.gui.ScenarioConfigMenu;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.MemoryConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;

public abstract class Scenario implements Listener {
   protected final UHCPlugin plugin;
   private final String id;
   private final Material icon;

   protected Scenario(UHCPlugin plugin, String id, Material icon) {
      this.plugin = plugin;
      this.id = id;
      this.icon = icon;
   }

   public final String id() {
      return this.id;
   }

   public final Material icon() {
      return this.icon;
   }

   public final boolean enabled() {
      return this.plugin.scenarios().isEnabled(this.id);
   }

   public ConfigurationSection settings() {
      ConfigurationSection s = this.plugin.scenarios().file().getConfigurationSection("settings." + this.id);
      return (ConfigurationSection)(s != null ? s : new MemoryConfiguration());
   }

   public ScenarioCategory category() {
      return ScenarioCategory.OTHER;
   }

   public boolean isConfigurable() {
      return false;
   }

   public void openConfigMenu(Player viewer, Menu parent) {
      new ScenarioConfigMenu(this.plugin, viewer, parent, this).open();
   }

   public void setSetting(String key, Object value) {
      YamlConfiguration file = this.plugin.scenarios().file();
      ConfigurationSection s = file.getConfigurationSection("settings." + this.id);
      if (s == null) {
         s = file.createSection("settings." + this.id);
      }

      s.set(key, value);
      this.plugin.scenarios().save();
   }

   public void onEnable() {
   }

   public void onDisable() {
   }

   public void reset() {
   }

   protected boolean inGame(World world) {
      return this.plugin.game().state().running() && this.plugin.worlds().isUhcWorld(world);
   }
}
