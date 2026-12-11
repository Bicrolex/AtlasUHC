package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;

/**
 * Light Anvil: el yunque se craftea con 6 lingotes y 1 bloque de hierro en el medio
 * (en vez de 3 bloques y 4 lingotes). Mientras está activo, la receta vanilla no funciona.
 * Opcional: los yunques no se gastan (no se rompen con el uso).
 * La receta queda registrada siempre; RulesListener la bloquea cuando el scenario está apagado.
 */
public final class LightAnvil extends Scenario {
   private final NamespacedKey key;

   public LightAnvil(UHCPlugin plugin) {
      super(plugin, "light-anvil", Material.ANVIL);
      this.key = new NamespacedKey(plugin, "light_anvil");
      this.register();
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   public NamespacedKey key() {
      return this.key;
   }

   public boolean unbreakable() {
      return this.settings().getBoolean("unbreakable", true);
   }

   private void register() {
      try {
         if (Bukkit.getRecipe(this.key) != null) {
            Bukkit.removeRecipe(this.key);
         }

         ShapedRecipe r = new ShapedRecipe(this.key, new ItemStack(Material.ANVIL));
         r.shape(new String[]{"III", " B ", "III"});
         r.setIngredient('I', Material.IRON_INGOT);
         r.setIngredient('B', Material.IRON_BLOCK);
         Bukkit.addRecipe(r);
      } catch (Throwable ex) {
         this.plugin.getLogger().warning("No se pudo registrar la receta de Light Anvil: " + ex.getMessage());
      }
   }

   @Override
   public void onEnable() {
      for (org.bukkit.entity.Player p : Bukkit.getOnlinePlayers()) {
         p.discoverRecipe(this.key);
      }
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onJoin(org.bukkit.event.player.PlayerJoinEvent e) {
      if (this.enabled()) {
         e.getPlayer().discoverRecipe(this.key);
      }
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onAnvilDamage(com.destroystokyo.paper.event.block.AnvilDamagedEvent e) {
      if (this.enabled() && this.unbreakable() && e.getView().getPlayer() != null && this.inGame(e.getView().getPlayer().getWorld())) {
         e.setCancelled(true);
      }
   }
}
