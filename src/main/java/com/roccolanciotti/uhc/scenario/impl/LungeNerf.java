package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

/**
 * Lunge Nerf: el encantamiento Lunge de las lanzas tiene enfriamiento.
 * El impulso lo calcula también el cliente, así que cancelarlo desde el servidor no alcanza:
 * después de usar Lunge, a las lanzas del jugador se les saca el encantamiento durante X segundos
 * (siguen brillando y pegando normal) y después se les devuelve solo.
 * Las lanzas guardan en su información cuándo vuelve el Lunge, así se restauran aunque las tiren,
 * las guarden en un cofre, el jugador se desconecte o se apague el scenario.
 */
public final class LungeNerf extends Scenario {
   /** Último golpe (swing) de cada jugador con una lanza con Lunge. */
   private final Map<UUID, Long> lastSwing = new HashMap<>();
   /** Hasta cuándo no puede volver a usar el impulso. */
   private final Map<UUID, Long> cooldownUntil = new HashMap<>();
   private final NamespacedKey levelKey;
   private final NamespacedKey untilKey;
   private final NamespacedKey glintKey;

   private static final java.util.List<Material> SPEARS = java.util.Arrays.stream(Material.values())
      .filter(m -> m.isItem() && !m.isLegacy() && m.name().endsWith("_SPEAR")).toList();

   public LungeNerf(UHCPlugin plugin) {
      super(plugin, "lunge-nerf", Material.IRON_SPEAR);
      this.levelKey = new NamespacedKey(plugin, "lunge_level");
      this.untilKey = new NamespacedKey(plugin, "lunge_until");
      this.glintKey = new NamespacedKey(plugin, "lunge_glint");
      // Siempre activo (aunque el scenario esté apagado): devuelve el Lunge a las lanzas que lo tengan pendiente
      Bukkit.getPluginManager().registerEvents(new Restorer(), plugin);
      Bukkit.getScheduler().runTaskTimer(plugin, () -> this.restoreOnline(false), 20L, 20L);
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   @Override
   public void reset() {
      this.lastSwing.clear();
      this.cooldownUntil.clear();
   }

   @Override
   public void onDisable() {
      this.cooldownUntil.clear();
      this.restoreOnline(true);
   }

   public int cooldownSeconds() {
      return Math.max(1, Math.min(120, this.settings().getInt("cooldown-seconds", 5)));
   }

   private static boolean lungeSpear(ItemStack it) {
      return it != null && it.getType().name().endsWith("_SPEAR") && it.getEnchantmentLevel(Enchantment.LUNGE) > 0;
   }

   /**
    * Cada estocada (golpe con la lanza) con Lunge usa el impulso. En 26.x el impulso no siempre
    * llega al servidor como cambio de velocidad, así que el enfriamiento arranca con el golpe mismo:
    * el primer golpe impulsa normal y al tick siguiente se le saca el Lunge a las lanzas hasta que vuelva.
    */
   private void swing(Player p) {
      if (!lungeSpear(p.getInventory().getItemInMainHand()) || !this.inGame(p.getWorld())) {
         return;
      }

      long now = System.currentTimeMillis();
      this.lastSwing.put(p.getUniqueId(), now);
      long until = this.cooldownUntil.getOrDefault(p.getUniqueId(), 0L);
      if (now < until) {
         Bukkit.getScheduler().runTask(this.plugin, () -> this.strip(p, until));
         return;
      }

      long next = now + this.cooldownSeconds() * 1000L;
      this.cooldownUntil.put(p.getUniqueId(), next);
      // Se ve en la hotbar: las lanzas quedan en gris con la barra de recarga, como el escudo desactivado
      int ticks = this.cooldownSeconds() * 20;
      for (Material m : SPEARS) {
         p.setCooldown(m, ticks);
      }

      this.plugin.messages().action(p, "lunge-nerf.used", "seconds", String.valueOf(this.cooldownSeconds()));
      Bukkit.getScheduler().runTask(this.plugin, () -> this.strip(p, next));
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onSwing(PlayerAnimationEvent e) {
      if (e.getAnimationType() == PlayerAnimationType.ARM_SWING) {
         this.swing(e.getPlayer());
      }
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onClick(PlayerInteractEvent e) {
      if (e.getAction() == Action.LEFT_CLICK_AIR || e.getAction() == Action.LEFT_CLICK_BLOCK) {
         this.swing(e.getPlayer());
      }
   }

   /** El impulso de Lunge llega como un cambio de velocidad justo después del golpe. */
   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onVelocity(PlayerVelocityEvent e) {
      Player p = e.getPlayer();
      Long swing = this.lastSwing.get(p.getUniqueId());
      long now = System.currentTimeMillis();
      if (swing == null || now - swing > 400L || !lungeSpear(p.getInventory().getItemInMainHand()) || !this.inGame(p.getWorld())) {
         return;
      }

      // Si ya está en enfriamiento, el impulso que llegue se cancela
      long until = this.cooldownUntil.getOrDefault(p.getUniqueId(), 0L);
      if (now < until && now - swing > 50L) {
         e.setCancelled(true);
      }
   }

   /** Le saca el Lunge a todas las lanzas del jugador hasta "until". */
   private void strip(Player p, long until) {
      if (!p.isOnline()) {
         return;
      }

      Inventory inv = p.getInventory();
      for (int i = 0; i < inv.getSize(); i++) {
         ItemStack it = inv.getItem(i);
         if (lungeSpear(it)) {
            ItemMeta meta = it.getItemMeta();
            int level = meta.getEnchantLevel(Enchantment.LUNGE);
            meta.removeEnchant(Enchantment.LUNGE);
            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            pdc.set(this.levelKey, PersistentDataType.INTEGER, level);
            pdc.set(this.untilKey, PersistentDataType.LONG, until);
            if (!meta.hasEnchantmentGlintOverride()) {
               meta.setEnchantmentGlintOverride(true);
               pdc.set(this.glintKey, PersistentDataType.BYTE, (byte)1);
            }

            it.setItemMeta(meta);
            inv.setItem(i, it);
         }
      }
   }

   /** Devuelve el Lunge si ya pasó el enfriamiento (o siempre, con force). Devuelve true si cambió el ítem. */
   private boolean restore(ItemStack it, boolean force) {
      if (it == null || !it.hasItemMeta()) {
         return false;
      }

      ItemMeta meta = it.getItemMeta();
      PersistentDataContainer pdc = meta.getPersistentDataContainer();
      Integer level = pdc.get(this.levelKey, PersistentDataType.INTEGER);
      if (level == null) {
         return false;
      }

      Long until = pdc.get(this.untilKey, PersistentDataType.LONG);
      if (!force && this.enabled() && until != null && System.currentTimeMillis() < until) {
         return false;
      }

      meta.addEnchant(Enchantment.LUNGE, Math.max(1, level), true);
      pdc.remove(this.levelKey);
      pdc.remove(this.untilKey);
      if (pdc.has(this.glintKey, PersistentDataType.BYTE)) {
         pdc.remove(this.glintKey);
         meta.setEnchantmentGlintOverride(null);
      }

      it.setItemMeta(meta);
      return true;
   }

   private void restoreInventory(Inventory inv, boolean force) {
      for (int i = 0; i < inv.getSize(); i++) {
         ItemStack it = inv.getItem(i);
         if (it != null && it.getType().name().endsWith("_SPEAR") && this.restore(it, force)) {
            inv.setItem(i, it);
         }
      }
   }

   private void restoreOnline(boolean force) {
      for (Player p : Bukkit.getOnlinePlayers()) {
         this.restoreInventory(p.getInventory(), force);
         ItemStack cursor = p.getItemOnCursor();
         if (cursor != null && this.restore(cursor, force)) {
            p.setItemOnCursor(cursor);
         }
      }
   }

   /** Listener siempre activo: restaura lanzas que quedaron sin Lunge en cofres, en el piso o al volver. */
   private final class Restorer implements Listener {
      @EventHandler(priority = EventPriority.MONITOR)
      public void onJoin(PlayerJoinEvent e) {
         LungeNerf.this.restoreInventory(e.getPlayer().getInventory(), false);
      }

      @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
      public void onPickup(EntityPickupItemEvent e) {
         ItemStack it = e.getItem().getItemStack();
         if (LungeNerf.this.restore(it, false)) {
            e.getItem().setItemStack(it);
         }
      }

      @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
      public void onOpen(InventoryOpenEvent e) {
         if (!(e.getInventory().getHolder() instanceof com.roccolanciotti.uhc.gui.Menu)) {
            LungeNerf.this.restoreInventory(e.getInventory(), false);
         }
      }

      /** Al morir, las lanzas caen con su Lunge. */
      @EventHandler(priority = EventPriority.LOWEST)
      public void onDeath(PlayerDeathEvent e) {
         LungeNerf.this.restoreInventory(e.getEntity().getInventory(), true);
         for (ItemStack it : e.getDrops()) {
            LungeNerf.this.restore(it, true);
         }
      }
   }
}
