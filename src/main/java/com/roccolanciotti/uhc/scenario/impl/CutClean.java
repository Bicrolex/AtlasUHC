package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.scenario.ScenarioCategory;
import java.util.EnumMap;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;

public final class CutClean extends Scenario {
   private static final Map<Material, Material> COOKED = new EnumMap<>(Material.class);

   public static Material getCooked(Material raw) {
      return raw == null ? null : COOKED.get(raw);
   }

   public CutClean(UHCPlugin plugin) {
      super(plugin, "cutclean", Material.IRON_INGOT);
   }

   @Override
   public ScenarioCategory category() {
      return ScenarioCategory.MINING;
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   /** Los minerales picados van directo al inventario (y la XP también). */
   public boolean autoPickup() {
      return this.settings().getBoolean("auto-pickup", false);
   }

   /** La arena se convierte en vidrio al picarla. */
   public boolean sandToGlass() {
      return this.settings().getBoolean("sand-to-glass", false);
   }

   /** Puntos de XP por cada bloque de arena picado (acepta decimales: 0.5 = 50% de dar 1). */
   public double sandXp() {
      return Math.max(0.0, Math.min(50.0, this.settings().getDouble("sand-xp", 1.0)));
   }

   public static boolean isSand(Material m) {
      return m == Material.SAND || m == Material.RED_SAND;
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onMobDeath(EntityDeathEvent e) {
      if (this.inGame(e.getEntity().getWorld())) {
         for (int i = 0; i < e.getDrops().size(); i++) {
            ItemStack it = (ItemStack)e.getDrops().get(i);
            Material cooked = it == null ? null : COOKED.get(it.getType());
            if (cooked != null) {
               e.getDrops().set(i, it.withType(cooked));
            }
         }
      }
   }

   static {
      COOKED.put(Material.BEEF, Material.COOKED_BEEF);
      COOKED.put(Material.PORKCHOP, Material.COOKED_PORKCHOP);
      COOKED.put(Material.CHICKEN, Material.COOKED_CHICKEN);
      COOKED.put(Material.MUTTON, Material.COOKED_MUTTON);
      COOKED.put(Material.RABBIT, Material.COOKED_RABBIT);
      COOKED.put(Material.COD, Material.COOKED_COD);
      COOKED.put(Material.SALMON, Material.COOKED_SALMON);
   }
}
