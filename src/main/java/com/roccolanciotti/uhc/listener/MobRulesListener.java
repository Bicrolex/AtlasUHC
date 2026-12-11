package com.roccolanciotti.uhc.listener;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.settings.GameSettings;
import com.roccolanciotti.uhc.settings.Options;
import java.util.EnumSet;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.SpawnCategory;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.world.WorldLoadEvent;

public final class MobRulesListener implements Listener {
   private static final Set<SpawnCategory> CATEGORIES = EnumSet.of(
      SpawnCategory.MONSTER,
      SpawnCategory.ANIMAL,
      SpawnCategory.WATER_ANIMAL,
      SpawnCategory.WATER_AMBIENT,
      SpawnCategory.WATER_UNDERGROUND_CREATURE,
      SpawnCategory.AMBIENT,
      SpawnCategory.AXOLOTL
   );
   private static final Set<SpawnReason> ALLOWED = EnumSet.of(
      SpawnReason.CUSTOM,
      SpawnReason.COMMAND,
      SpawnReason.SPAWNER_EGG,
      SpawnReason.DISPENSE_EGG,
      SpawnReason.BUILD_WITHER,
      SpawnReason.ENDER_PEARL,
      SpawnReason.SHOULDER_ENTITY
   );
   private final UHCPlugin plugin;

   public MobRulesListener(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   private GameSettings settings() {
      return this.plugin.game().settings();
   }

   private static boolean keepsHostile(Entity e) {
      EntityType t = e.getType();
      return t == EntityType.ENDER_DRAGON || t == EntityType.WITHER;
   }

   public void applyMobCap() {
      int percent = Math.max(0, this.settings().integer(Options.MOB_CAP_PERCENT));

      for (World w : Bukkit.getWorlds()) {
         if (this.plugin.worlds().isUhcWorld(w)) {
            this.applyMobCap(w, percent);
         }
      }
   }

   private void applyMobCap(World w, int percent) {
      for (SpawnCategory c : CATEGORIES) {
         int vanilla = Bukkit.getSpawnLimit(c);
         if (vanilla >= 0) {
            w.setSpawnLimit(c, (int)Math.round(vanilla * percent / 100.0));
         }
      }
   }

   public int removeNaturalHostiles() {
      int removed = 0;

      for (World w : Bukkit.getWorlds()) {
         if (this.plugin.worlds().isUhcWorld(w)) {
            for (Entity e : w.getEntities()) {
               if (e instanceof Enemy && !keepsHostile(e) && e.customName() == null && !ALLOWED.contains(e.getEntitySpawnReason())) {
                  e.remove();
                  removed++;
               }
            }
         }
      }

      return removed;
   }

   public void refresh(boolean removeExisting) {
      this.applyMobCap();
      if (removeExisting && !this.settings().bool(Options.HOSTILE_MOBS)) {
         int n = this.removeNaturalHostiles();
         if (n > 0) {
            this.plugin.getLogger().info("hostile-mobs desactivado: se quitaron " + n + " mobs hostiles.");
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onSpawn(CreatureSpawnEvent e) {
      // Mobcap por debajo de 100%: además del límite del mundo se descarta esa proporción de los spawns naturales
      SpawnReason reason = e.getSpawnReason();
      if ((reason == SpawnReason.NATURAL || reason == SpawnReason.CHUNK_GEN || reason == SpawnReason.PATROL || reason == SpawnReason.REINFORCEMENTS)
         && this.plugin.worlds().isUhcWorld(e.getLocation().getWorld())) {
         int percent = Math.max(0, this.settings().integer(Options.MOB_CAP_PERCENT));
         if (percent < 100 && java.util.concurrent.ThreadLocalRandom.current().nextInt(100) >= percent) {
            e.setCancelled(true);
            return;
         }
      }

      if (e.getEntity() instanceof Enemy && !keepsHostile(e.getEntity()) && !ALLOWED.contains(e.getSpawnReason())) {
         if (!this.settings().bool(Options.HOSTILE_MOBS) && this.plugin.worlds().isUhcWorld(e.getLocation().getWorld())) {
            e.setCancelled(true);
         }
      }
   }

   @EventHandler
   public void onWorldLoad(WorldLoadEvent e) {
      if (this.plugin.worlds().isUhcWorld(e.getWorld())) {
         this.applyMobCap(e.getWorld(), Math.max(0, this.settings().integer(Options.MOB_CAP_PERCENT)));
      }
   }
}
