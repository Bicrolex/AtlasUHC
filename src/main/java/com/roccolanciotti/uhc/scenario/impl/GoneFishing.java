package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.scenario.ScenarioCategory;
import com.roccolanciotti.uhc.util.Text;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerFishEvent.State;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;

public final class GoneFishing extends Scenario {
   private final Set<UUID> given = new HashSet<>();

   public GoneFishing(UHCPlugin plugin) {
      super(plugin, "gone-fishing", Material.FISHING_ROD);
   }

   @Override
   public ScenarioCategory category() {
      return ScenarioCategory.MINING;
   }

   @Override
   public void onEnable() {
      if (this.plugin.game().state().running()) {
         for (Player p : Bukkit.getOnlinePlayers()) {
            this.giveKit(p);
         }
      }
   }

   @Override
   public void reset() {
      this.given.clear();
   }

   public void giveKit(Player p) {
      if (this.enabled() && p != null && this.given.add(p.getUniqueId())) {
         ItemStack rod = new ItemStack(Material.FISHING_ROD);
         ItemMeta meta = rod.getItemMeta();
         if (meta != null) {
            meta.displayName(Text.parse("<aqua><bold>Caña Legendaria de Pesca</bold></aqua>"));
            meta.setUnbreakable(true);
            rod.setItemMeta(meta);
         }

         rod.addUnsafeEnchantment(Enchantment.LUCK_OF_THE_SEA, 250);
         rod.addUnsafeEnchantment(Enchantment.LURE, 3);
         rod.addUnsafeEnchantment(Enchantment.UNBREAKING, 10);
         p.getInventory().addItem(new ItemStack[]{rod});
         p.getInventory().addItem(new ItemStack[]{new ItemStack(Material.ANVIL, 64)});
         p.giveExpLevels(20);
         this.plugin.messages().send(p, "scenario.gone-fishing.kit-received");
      }
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   public double bookChancePercent() {
      return Math.max(0.0, Math.min(100.0, this.settings().getDouble("book-chance-percent", 40.0)));
   }

   public double bowChancePercent() {
      return Math.max(0.0, Math.min(100.0, this.settings().getDouble("bow-chance-percent", 15.0)));
   }

   /** Máximo de encantamientos por libro (cada libro sale con 1 hasta este número). */
   public int maxBookEnchants() {
      return Math.max(1, Math.min(6, this.settings().getInt("max-book-enchants", 3)));
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onFish(PlayerFishEvent e) {
      if (this.enabled()) {
         if (e.getState() == State.FISHING) {
            // Pesca igual en cualquier agua (1 bloque de profundidad, bajo techo o sin lluvia)
            try {
               e.getHook().setSkyInfluenced(false);
               e.getHook().setRainInfluenced(false);
            } catch (Throwable ignored) {
            }

            this.watchHook(e.getPlayer(), e.getHook());
         }

         if (e.getState() == State.CAUGHT_FISH) {
            Player p = e.getPlayer();
            p.giveExp(5);
            if (e.getCaught() instanceof Item caught) {
               double roll = ThreadLocalRandom.current().nextDouble(100.0);
               ItemStack prize = null;
               if (roll < this.bowChancePercent()) {
                  prize = this.randomBow();
               } else if (roll < this.bowChancePercent() + this.bookChancePercent()) {
                  prize = this.randomBook();
               }

               if (prize != null) {
                  caught.setItemStack(prize);
               }
            }
         }
      }
   }

   /**
    * En un pozo de 1x1 el anzuelo a veces queda trabado en el borde y Minecraft no lo cuenta
    * como "en el agua", así que nunca pica. Si el anzuelo está tocando agua (adentro, abajo o al
    * lado), a los pocos segundos se pesca igual.
    */
   private void watchHook(Player p, org.bukkit.entity.FishHook hook) {
      int wait = ThreadLocalRandom.current().nextInt(60, 141); // 3 a 7 segundos con agua
      int[] count = {0};
      Bukkit.getScheduler().runTaskTimer(this.plugin, task -> {
         if (!hook.isValid() || !p.isOnline() || !this.enabled() || hook.isDead()) {
            task.cancel();
            return;
         }

         if (touchesWater(hook.getLocation().getBlock())) {
            count[0] += 5;
         }

         if (count[0] >= wait) {
            task.cancel();
            this.forceCatch(p, hook);
         }
      }, 5L, 5L);
   }

   private static boolean touchesWater(org.bukkit.block.Block b) {
      if (isWater(b) || isWater(b.getRelative(0, -1, 0))) {
         return true;
      }

      for (org.bukkit.block.BlockFace f : new org.bukkit.block.BlockFace[]{
         org.bukkit.block.BlockFace.NORTH, org.bukkit.block.BlockFace.SOUTH, org.bukkit.block.BlockFace.EAST, org.bukkit.block.BlockFace.WEST}) {
         if (isWater(b.getRelative(f)) || isWater(b.getRelative(f).getRelative(0, -1, 0))) {
            return true;
         }
      }

      return false;
   }

   private static boolean isWater(org.bukkit.block.Block b) {
      return b.getType() == Material.WATER
         || b.getBlockData() instanceof org.bukkit.block.data.Waterlogged w && w.isWaterlogged();
   }

   private void forceCatch(Player p, org.bukkit.entity.FishHook hook) {
      double roll = ThreadLocalRandom.current().nextDouble(100.0);
      ItemStack prize = null;
      if (roll < this.bowChancePercent()) {
         prize = this.randomBow();
      } else if (roll < this.bowChancePercent() + this.bookChancePercent()) {
         prize = this.randomBook();
      }

      if (prize == null) {
         prize = new ItemStack(ThreadLocalRandom.current().nextInt(4) == 0 ? Material.SALMON : Material.COD);
      }

      org.bukkit.Location at = hook.getLocation();
      hook.remove();
      for (ItemStack left : p.getInventory().addItem(prize).values()) {
         p.getWorld().dropItemNaturally(p.getLocation(), left);
      }

      p.giveExp(5 + ThreadLocalRandom.current().nextInt(3));
      p.getWorld().playSound(at, org.bukkit.Sound.ENTITY_FISHING_BOBBER_RETRIEVE, 1.0F, 1.0F);
      p.getWorld().playSound(p.getLocation(), org.bukkit.Sound.ENTITY_ITEM_PICKUP, 0.6F, 1.2F);
   }

   private List<Enchantment> pool(ItemStack forItem) {
      boolean allowCurses = this.settings().getBoolean("allow-curses", false);
      List<Enchantment> pool = new ArrayList<>();
      for (Enchantment ench : Registry.ENCHANTMENT) {
         if ((allowCurses || !ench.isCursed()) && (forItem == null || ench.canEnchantItem(forItem))) {
            pool.add(ench);
         }
      }

      return pool;
   }

   private int level(Enchantment ench) {
      int max = Math.max(1, ench.getMaxLevel());
      return this.settings().getBoolean("max-level", false) ? max : ThreadLocalRandom.current().nextInt(1, max + 1);
   }

   /** Elige entre 1 y "count" encantamientos distintos que no choquen entre sí. */
   private List<Enchantment> pick(List<Enchantment> pool, int count) {
      ThreadLocalRandom rng = ThreadLocalRandom.current();
      List<Enchantment> left = new ArrayList<>(pool);
      List<Enchantment> chosen = new ArrayList<>();
      while (chosen.size() < count && !left.isEmpty()) {
         Enchantment e = left.remove(rng.nextInt(left.size()));
         boolean ok = true;
         for (Enchantment c : chosen) {
            if (c.conflictsWith(e) || e.conflictsWith(c)) {
               ok = false;
               break;
            }
         }

         if (ok) {
            chosen.add(e);
         }
      }

      return chosen;
   }

   private ItemStack randomBook() {
      ThreadLocalRandom rng = ThreadLocalRandom.current();
      List<Enchantment> pool = this.pool(null);
      if (pool.isEmpty()) {
         return null;
      }

      ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
      if (book.getItemMeta() instanceof EnchantmentStorageMeta meta) {
         int count = rng.nextInt(1, this.maxBookEnchants() + 1);
         for (Enchantment ench : this.pick(pool, count)) {
            meta.addStoredEnchant(ench, this.level(ench), true);
         }

         book.setItemMeta(meta);
      }

      return book;
   }

   /** Arco encantado con 1 a 3 encantamientos y durabilidad al azar (entre 30% y 100%). */
   private ItemStack randomBow() {
      ThreadLocalRandom rng = ThreadLocalRandom.current();
      ItemStack bow = new ItemStack(Material.BOW);
      for (Enchantment ench : this.pick(this.pool(bow), rng.nextInt(1, 4))) {
         bow.addUnsafeEnchantment(ench, this.level(ench));
      }

      if (bow.getItemMeta() instanceof org.bukkit.inventory.meta.Damageable dmg) {
         int max = Material.BOW.getMaxDurability();
         dmg.setDamage(rng.nextInt(0, (int)(max * 0.7) + 1));
         bow.setItemMeta(dmg);
      }

      return bow;
   }
}
