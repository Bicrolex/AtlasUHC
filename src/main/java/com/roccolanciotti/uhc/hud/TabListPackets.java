package com.roccolanciotti.uhc.hud;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

public final class TabListPackets {
   private static boolean initialized = false;
   private static Method getHandle;
   private static Object updateDisplayNameAction;
   private static Constructor<?> packetConstructor;
   private static Method asVanilla;
   private static Field listNameField;
   private static Field connectionField;
   private static Method sendMethod;

   private TabListPackets() {
   }

   public static boolean send(Player viewer, Player target, Component component) {
      if (initialized && viewer != null && viewer.isOnline() && target != null && target.isOnline()) {
         try {
            Object handleViewer = getHandle.invoke(viewer);
            Object handleTarget = getHandle.invoke(target);
            Object vanillaComp = component != null ? asVanilla.invoke(null, component) : null;
            synchronized (handleTarget) {
               Object oldListName = listNameField.get(handleTarget);
               listNameField.set(handleTarget, vanillaComp);
               Object packet = packetConstructor.newInstance(updateDisplayNameAction, handleTarget);
               listNameField.set(handleTarget, oldListName);
               Object connection = connectionField.get(handleViewer);
               sendMethod.invoke(connection, packet);
            }

            return true;
         } catch (Throwable var12) {
            return false;
         }
      } else {
         return false;
      }
   }

   public static boolean isAvailable() {
      return initialized;
   }

   static {
      try {
         Class<?> craftPlayerClass = Class.forName("org.bukkit.craftbukkit.entity.CraftPlayer");
         getHandle = craftPlayerClass.getMethod("getHandle");
         Class<?> serverPlayerClass = Class.forName("net.minecraft.server.level.ServerPlayer");
         Class<?> actionEnum = Class.forName("net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket$Action");
         updateDisplayNameAction = Enum.valueOf((Class)actionEnum, "UPDATE_DISPLAY_NAME");
         Class<?> packetClass = Class.forName("net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket");
         packetConstructor = packetClass.getConstructor(actionEnum, serverPlayerClass);
         Class<?> paperAdventure = Class.forName("io.papermc.paper.adventure.PaperAdventure");
         Class<?> adventureCompClass = Class.forName("net.kyori.adventure.text.Component");
         asVanilla = paperAdventure.getMethod("asVanilla", adventureCompClass);
         listNameField = serverPlayerClass.getField("listName");
         connectionField = serverPlayerClass.getField("connection");

         for (Method m : connectionField.getType().getMethods()) {
            if (m.getName().equals("send") && m.getParameterCount() == 1) {
               sendMethod = m;
               break;
            }
         }

         initialized = true;
      } catch (Throwable var10) {
         initialized = false;
      }
   }
}
