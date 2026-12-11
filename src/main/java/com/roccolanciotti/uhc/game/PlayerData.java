package com.roccolanciotti.uhc.game;

import java.util.List;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;

public final class PlayerData {
   private final UUID uuid;
   private final String name;
   private volatile boolean alive = true;
   private int kills;
   private boolean online = true;
   private long offlineDeadline = -1L;
   private ItemStack[] offlineItems;
   private Location offlineLocation;
   private boolean clearOnReturn;
   private PlayerData.DeathRecord death;
   private boolean pendingTeamRevive;
   private int teamReviveCount;

   public PlayerData(UUID uuid, String name) {
      this.uuid = uuid;
      this.name = name;
   }

   public UUID uuid() {
      return this.uuid;
   }

   public String name() {
      return this.name;
   }

   public boolean alive() {
      return this.alive;
   }

   public void setAlive(boolean alive) {
      this.alive = alive;
   }

   public int kills() {
      return this.kills;
   }

   public void addKill() {
      this.kills++;
   }

   public void removeKill() {
      this.kills = Math.max(0, this.kills - 1);
   }

   public boolean online() {
      return this.online;
   }

   public void setOnline(boolean online) {
      this.online = online;
   }

   public long offlineDeadline() {
      return this.offlineDeadline;
   }

   public void setOfflineDeadline(long offlineDeadline) {
      this.offlineDeadline = offlineDeadline;
   }

   public ItemStack[] offlineItems() {
      return this.offlineItems;
   }

   public Location offlineLocation() {
      return this.offlineLocation;
   }

   public void setOfflineSnapshot(ItemStack[] items, Location location) {
      this.offlineItems = items;
      this.offlineLocation = location;
   }

   public void clearOfflineSnapshot() {
      this.offlineItems = null;
      this.offlineLocation = null;
      this.offlineDeadline = -1L;
   }

   public boolean clearOnReturn() {
      return this.clearOnReturn;
   }

   public void setClearOnReturn(boolean clearOnReturn) {
      this.clearOnReturn = clearOnReturn;
   }

   public PlayerData.DeathRecord death() {
      return this.death;
   }

   public void setDeath(PlayerData.DeathRecord death) {
      this.death = death;
   }

   public boolean pendingTeamRevive() {
      return this.pendingTeamRevive;
   }

   public void setPendingTeamRevive(boolean pendingTeamRevive) {
      this.pendingTeamRevive = pendingTeamRevive;
   }

   public int teamReviveCount() {
      return this.teamReviveCount;
   }

   public void incrementTeamReviveCount() {
      this.teamReviveCount++;
   }

   public record DeathRecord(
      ItemStack[] contents, ItemStack[] backpack, int level, float exp, Location where, UUID killer, boolean pve, List<Item> drops, Runnable chestRemover
   ) {
      public DeathRecord(ItemStack[] contents, int level, float exp, Location where, UUID killer, boolean pve, List<Item> drops, Runnable chestRemover) {
         this(contents, null, level, exp, where, killer, pve, drops, chestRemover);
      }
   }
}
