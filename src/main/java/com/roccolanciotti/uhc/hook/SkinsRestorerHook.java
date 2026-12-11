package com.roccolanciotti.uhc.hook;

import com.roccolanciotti.uhc.UHCPlugin;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public final class SkinsRestorerHook {
   private final UHCPlugin plugin;
   private final ConcurrentHashMap<String, Object> cachedSkinIds = new ConcurrentHashMap<>();
   private boolean available = false;
   private boolean isV15 = false;
   private Object v15Api;
   private Object v15SkinStorage;
   private Object v15PlayerStorage;
   private Object v15Applier;
   private Method v15FindOrCreate;
   private Method v15FindSkinData;
   private Method v15SetSkinId;
   private Method v15RemoveSkinId;
   private Method v15ApplySkin;
   private Object v14Api;
   private Method v14SetSkin;
   private Method v14RemoveSkin;
   private Method v14ApplySkin;

   public SkinsRestorerHook(UHCPlugin plugin) {
      this.plugin = plugin;
      this.init();
   }

   private void init() {
      if (!Bukkit.getPluginManager().isPluginEnabled("SkinsRestorer")) {
         this.available = false;
      } else {
         try {
            Class<?> providerClass = Class.forName("net.skinsrestorer.api.SkinsRestorerProvider");
            Method getMethod = providerClass.getMethod("get");
            this.v15Api = getMethod.invoke(null);
            if (this.v15Api != null) {
               this.v15SkinStorage = this.v15Api.getClass().getMethod("getSkinStorage").invoke(this.v15Api);
               this.v15PlayerStorage = this.v15Api.getClass().getMethod("getPlayerStorage").invoke(this.v15Api);
               Method getApplierMethod = this.v15Api.getClass().getMethod("getSkinApplier", Class.class);
               this.v15Applier = getApplierMethod.invoke(this.v15Api, Player.class);

               for (Method m : this.v15SkinStorage.getClass().getMethods()) {
                  if (m.getName().equals("findOrCreateSkinData") && m.getParameterCount() == 1) {
                     this.v15FindOrCreate = m;
                  } else if (m.getName().equals("findSkinData") && m.getParameterCount() == 1) {
                     this.v15FindSkinData = m;
                  }
               }

               for (Method mx : this.v15PlayerStorage.getClass().getMethods()) {
                  if (mx.getName().equals("setSkinIdOfPlayer") && mx.getParameterCount() == 2) {
                     this.v15SetSkinId = mx;
                  } else if (mx.getName().equals("removeSkinIdOfPlayer") && mx.getParameterCount() == 1) {
                     this.v15RemoveSkinId = mx;
                  }
               }

               for (Method mxx : this.v15Applier.getClass().getMethods()) {
                  if (mxx.getName().equals("applySkin") && mxx.getParameterCount() == 1) {
                     this.v15ApplySkin = mxx;
                     break;
                  }
               }

               if (this.v15PlayerStorage != null && this.v15Applier != null) {
                  this.isV15 = true;
                  this.available = true;
                  this.plugin.getLogger().info("[SkinsRestorer] Integración activa con API v15+ para Anonymous.");
                  return;
               }
            }
         } catch (Throwable var9) {
         }

         try {
            Class<?> srClass = Class.forName("skinsrestorer.bukkit.SkinsRestorer");
            Object inst = srClass.getMethod("getInstance").invoke(null);
            this.v14Api = inst.getClass().getMethod("getSkinsRestorerBukkitAPI").invoke(inst);
            if (this.v14Api != null) {
               this.v14SetSkin = this.v14Api.getClass().getMethod("setSkin", String.class, String.class);
               this.v14RemoveSkin = this.v14Api.getClass().getMethod("removeSkin", String.class);
               this.v14ApplySkin = this.v14Api.getClass().getMethod("applySkin", Player.class);
               this.isV15 = false;
               this.available = true;
               this.plugin.getLogger().info("[SkinsRestorer] Integración activa con API v14 legacy para Anonymous.");
               return;
            }
         } catch (Throwable var8) {
         }

         this.available = true;
         this.plugin.getLogger().info("[SkinsRestorer] Integración activa en modo comandos de servidor para Anonymous.");
      }
   }

   public boolean isAvailable() {
      return this.available && Bukkit.getPluginManager().isPluginEnabled("SkinsRestorer");
   }

   public void applySkinToAllAsync(Collection<Player> players, String skinName) {
      if (this.isAvailable() && skinName != null && !skinName.isBlank() && !players.isEmpty()) {
         Bukkit.getScheduler().runTaskAsynchronously(this.plugin, () -> {
            Object skinIdentifier = this.getOrFetchSkinIdentifier(skinName);
            Bukkit.getScheduler().runTask(this.plugin, () -> {
               for (Player p : players) {
                  if (p != null && p.isOnline()) {
                     this.applySkinSync(p, skinName, skinIdentifier);
                  }
               }
            });
         });
      }
   }

   public void applySkinAsync(Player player, String skinName) {
      if (this.isAvailable() && skinName != null && !skinName.isBlank() && player != null && player.isOnline()) {
         Bukkit.getScheduler().runTaskAsynchronously(this.plugin, () -> {
            Object skinIdentifier = this.getOrFetchSkinIdentifier(skinName);
            Bukkit.getScheduler().runTask(this.plugin, () -> {
               if (player.isOnline()) {
                  this.applySkinSync(player, skinName, skinIdentifier);
               }
            });
         });
      }
   }

   private Object getOrFetchSkinIdentifier(String skinName) {
      if (this.isV15 && this.v15SkinStorage != null) {
         String key = skinName.toLowerCase();
         Object cached = this.cachedSkinIds.get(key);
         if (cached != null) {
            return cached;
         } else {
            try {
               if (this.v15FindSkinData != null && this.v15FindSkinData.invoke(this.v15SkinStorage, skinName) instanceof Optional<?> o && o.isPresent()) {
                  this.cachedSkinIds.put(key, o.get());
                  return o.get();
               }

               if (this.v15FindOrCreate != null && this.v15FindOrCreate.invoke(this.v15SkinStorage, skinName) instanceof Optional<?> o && o.isPresent()) {
                  this.cachedSkinIds.put(key, o.get());
                  return o.get();
               }
            } catch (Throwable var6) {
               this.plugin.getLogger().log(Level.FINE, "[SkinsRestorer] Error consultando skin '" + skinName + "'", var6);
            }

            return null;
         }
      } else {
         return null;
      }
   }

   private void applySkinSync(Player player, String skinName, Object skinIdentifier) {
      try {
         if (this.isV15 && this.v15PlayerStorage != null && this.v15Applier != null && skinIdentifier != null) {
            try {
               this.v15SetSkinId.invoke(this.v15PlayerStorage, player.getUniqueId(), skinIdentifier);
               this.v15ApplySkin.invoke(this.v15Applier, player);
               return;
            } catch (Throwable var12) {
               this.plugin.getLogger().log(Level.FINE, "[SkinsRestorer] Falló setSkinIdOfPlayer reflectivo en v15", var12);
            }
         } else if (this.v14Api != null && this.v14SetSkin != null && this.v14ApplySkin != null) {
            try {
               this.v14SetSkin.invoke(this.v14Api, player.getName(), skinName);
               this.v14ApplySkin.invoke(this.v14Api, player);
               return;
            } catch (Throwable var11) {
               this.plugin.getLogger().log(Level.FINE, "[SkinsRestorer] Falló setSkin reflectivo en v14", var11);
            }
         }

         try {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "skin set " + skinName + " " + player.getName());
         } catch (Throwable var10) {
         }
      } finally {
         if (this.plugin.hud() != null) {
            this.plugin.hud().forceRefreshAnonymous();
         }
      }
   }

   public void restoreSkin(Player player) {
      if (this.isAvailable() && player != null && player.isOnline()) {
         try {
            if (this.isV15 && this.v15PlayerStorage != null && this.v15Applier != null) {
               try {
                  this.v15RemoveSkinId.invoke(this.v15PlayerStorage, player.getUniqueId());
                  this.v15ApplySkin.invoke(this.v15Applier, player);
                  return;
               } catch (Throwable var9) {
                  this.plugin.getLogger().log(Level.FINE, "[SkinsRestorer] Falló removeSkinIdOfPlayer en v15", var9);
               }
            } else if (this.v14Api != null && this.v14RemoveSkin != null && this.v14ApplySkin != null) {
               try {
                  this.v14RemoveSkin.invoke(this.v14Api, player.getName());
                  this.v14ApplySkin.invoke(this.v14Api, player);
                  return;
               } catch (Throwable var10) {
                  this.plugin.getLogger().log(Level.FINE, "[SkinsRestorer] Falló removeSkin en v14", var10);
               }
            }

            try {
               Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "skin clear " + player.getName());
            } catch (Throwable var8) {
            }
         } finally {
            if (this.plugin.hud() != null) {
               this.plugin.hud().forceRefreshAnonymous();
            }
         }
      }
   }
}
