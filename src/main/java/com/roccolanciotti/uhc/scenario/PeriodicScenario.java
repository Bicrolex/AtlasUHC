package com.roccolanciotti.uhc.scenario;

public interface PeriodicScenario {
   int periodSeconds();

   void tick(long var1);
}
