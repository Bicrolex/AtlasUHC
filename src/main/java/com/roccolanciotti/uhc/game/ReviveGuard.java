package com.roccolanciotti.uhc.game;

import com.roccolanciotti.uhc.UHCPlugin;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.block.DoubleChest;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemMergeEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;

/**
 * Evita duplicar ítems al revivir con inventario: anota qué cosas del muerto agarró cada
 * jugador (del suelo o de su cofre de muerte) y, cuando el muerto revive con sus cosas,
 * se las quita a quien las tenga.
 */
public final class ReviveGuard implements Listener {
   private final UHCPlugin plugin;
   private final NamespacedKey ownerKey;
   /** víctima -> (jugador que lo agarró -> ítems agarrados) */
   private final Map<UUID, Map<UUID, List<ItemStack>>> taken = new HashMap<>();
   /** bloque de cofre de muerte -> víctima */
   private final Map<Location, UUID> chests = new HashMap<>();
   /** jugador -> (víctima del cofre abierto, inventario del jugador al abrir, cofre al abrir) */
   private final Map<UUID, OpenChest> open = new HashMap<>();
   private UUID pendingVictim;

   private record OpenChest(UUID victim, List<ItemStack> playerBefore, List<ItemStack> chestBefore) {
   }

   public ReviveGuard(UHCPlugin plugin) {
      this.plugin = plugin;
      this.ownerKey = new NamespacedKey(plugin, "death_drop_owner");
   }

   public void reset() {
      this.taken.clear();
      this.chests.clear();
      this.open.clear();
      this.pendingVictim = null;
   }

   /** Se llama justo antes de crear el cofre o tirar las cosas de un jugador muerto. */
   public void beginDeath(UUID victim) {
      this.pendingVictim = victim;
      this.taken.remove(victim);
   }

   public void endDeath() {
      this.pendingVictim = null;
   }

   public void tagDrop(Item item) {
      if (item != null && this.pendingVictim != null) {
         item.getPersistentDataContainer().set(this.ownerKey, PersistentDataType.STRING, this.pendingVictim.toString());
      }
   }

   public void registerChest(List<Block> blocks) {
      if (this.pendingVictim != null && blocks != null) {
         for (Block b : blocks) {
            this.chests.put(b.getLocation(), this.pendingVictim);
         }
      }
   }

   private UUID ownerOf(Item item) {
      String raw = item.getPersistentDataContainer().get(this.ownerKey, PersistentDataType.STRING);
      if (raw == null) {
         return null;
      } else {
         try {
            return UUID.fromString(raw);
         } catch (IllegalArgumentException ex) {
            return null;
         }
      }
   }

   private void record(UUID victim, UUID holder, ItemStack stack) {
      if (victim != null && holder != null && !victim.equals(holder) && stack != null && !stack.getType().isAir() && stack.getAmount() > 0) {
         List<ItemStack> list = this.taken.computeIfAbsent(victim, k -> new HashMap<>()).computeIfAbsent(holder, k -> new ArrayList<>());
         for (ItemStack it : list) {
            if (it.isSimilar(stack)) {
               it.setAmount(it.getAmount() + stack.getAmount());
               return;
            }
         }

         list.add(stack.clone());
      }
   }

   @EventHandler(
      priority = EventPriority.HIGHEST,
      ignoreCancelled = true
   )
   public void onMerge(ItemMergeEvent e) {
      UUID a = this.ownerOf(e.getEntity());
      UUID b = this.ownerOf(e.getTarget());
      if (a != null || b != null) {
         if (a == null || !a.equals(b)) {
            e.setCancelled(true);
         }
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onPickup(EntityPickupItemEvent e) {
      if (e.getEntity() instanceof Player p) {
         UUID victim = this.ownerOf(e.getItem());
         if (victim != null) {
            ItemStack stack = e.getItem().getItemStack().clone();
            stack.setAmount(Math.max(0, stack.getAmount() - e.getRemaining()));
            this.record(victim, p.getUniqueId(), stack);
         }
      }
   }

   private UUID chestVictim(Inventory inv) {
      InventoryHolder holder = inv.getHolder(false);
      List<Location> locs = new ArrayList<>();
      if (holder instanceof Chest c) {
         locs.add(c.getBlock().getLocation());
      } else if (holder instanceof DoubleChest dc) {
         if (dc.getLeftSide(false) instanceof Chest l) {
            locs.add(l.getBlock().getLocation());
         }

         if (dc.getRightSide(false) instanceof Chest r) {
            locs.add(r.getBlock().getLocation());
         }
      }

      for (Location l : locs) {
         UUID v = this.chests.get(l);
         if (v != null) {
            return v;
         }
      }

      return null;
   }

   private static List<ItemStack> copy(ItemStack[] contents) {
      List<ItemStack> out = new ArrayList<>();
      for (ItemStack it : contents) {
         if (it != null && !it.getType().isAir()) {
            out.add(it.clone());
         }
      }

      return out;
   }

   private static int count(List<ItemStack> list, ItemStack key) {
      int n = 0;
      for (ItemStack it : list) {
         if (it.isSimilar(key)) {
            n += it.getAmount();
         }
      }

      return n;
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onOpen(InventoryOpenEvent e) {
      if (!this.chests.isEmpty() && e.getPlayer() instanceof Player p) {
         UUID victim = this.chestVictim(e.getInventory());
         if (victim != null) {
            this.open.put(p.getUniqueId(), new OpenChest(victim, copy(p.getInventory().getContents()), copy(e.getInventory().getContents())));
         }
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR
   )
   public void onClose(InventoryCloseEvent e) {
      OpenChest oc = this.open.remove(e.getPlayer().getUniqueId());
      if (oc != null && e.getPlayer() instanceof Player p) {
         List<ItemStack> playerAfter = copy(p.getInventory().getContents());
         ItemStack cursor = p.getItemOnCursor();
         if (cursor != null && !cursor.getType().isAir()) {
            playerAfter.add(cursor.clone());
         }

         List<ItemStack> chestAfter = copy(e.getInventory().getContents());
         Set<String> done = new HashSet<>();
         for (ItemStack key : oc.chestBefore()) {
            ItemStack one = key.asOne();
            String id = one.toString();
            if (done.add(id)) {
               int chestLost = count(oc.chestBefore(), one) - count(chestAfter, one);
               int playerGained = count(playerAfter, one) - count(oc.playerBefore(), one);
               int amount = Math.min(chestLost, playerGained);
               if (amount > 0) {
                  ItemStack rec = one.clone();
                  rec.setAmount(amount);
                  this.record(oc.victim(), p.getUniqueId(), rec);
               }
            }
         }
      }
   }

   /** Se llama cuando un jugador revive. Si recupera su inventario, se lo quita a quien lo tenga. */
   public void onRevive(Player target, boolean withInventory) {
      Map<UUID, List<ItemStack>> byHolder = this.taken.remove(target.getUniqueId());
      this.chests.values().removeIf(v -> v.equals(target.getUniqueId()));
      if (withInventory && byHolder != null) {
         for (Map.Entry<UUID, List<ItemStack>> e : byHolder.entrySet()) {
            Player holder = Bukkit.getPlayer(e.getKey());
            if (holder != null && holder.isOnline()) {
               int removed = 0;
               for (ItemStack want : e.getValue()) {
                  removed += removeSimilar(holder, want, want.getAmount());
               }

               if (removed > 0) {
                  this.plugin.messages().send(holder, "revive.items-returned", "player", target.getName(), "amount", String.valueOf(removed));
               }
            }
         }
      }
   }

   private static int removeSimilar(Player p, ItemStack key, int amount) {
      int left = amount;
      PlayerInventory inv = p.getInventory();
      ItemStack cursor = p.getItemOnCursor();
      if (cursor != null && cursor.isSimilar(key)) {
         int take = Math.min(left, cursor.getAmount());
         cursor.setAmount(cursor.getAmount() - take);
         p.setItemOnCursor(cursor.getAmount() <= 0 ? null : cursor);
         left -= take;
      }

      ItemStack[] contents = inv.getContents();
      for (int i = 0; i < contents.length && left > 0; i++) {
         ItemStack it = contents[i];
         if (it != null && it.isSimilar(key)) {
            int take = Math.min(left, it.getAmount());
            left -= take;
            if (it.getAmount() - take <= 0) {
               inv.setItem(i, null);
            } else {
               it.setAmount(it.getAmount() - take);
               inv.setItem(i, it);
            }
         }
      }

      return amount - left;
   }
}
