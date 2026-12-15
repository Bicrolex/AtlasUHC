# AtlasUHC

Plugin de UHC para **Paper 26.3**, hecho para el servidor **ATLAS MC** (`atlasmc.kinetic.host`).

## Qué trae
- **Host Menu** para configurar toda la partida desde el juego: tiempos, borde, equipos, dimensiones y presets.
- **Más de 80 scenarios**: Cutclean, Timber, Vein Miner, Golden Heads, Death Chest, Time Bomb, Sky High, Gone Fishing, Oak Only, Cobble Only, Anonymous, Combat Log, No Fuerza II, No Trades, To Nether / To End y muchos más.
- **Borde** gradual, por saltos o TP al centro. El Nether y el End tienen el mismo borde que el Overworld.
- **Equipos**: elegidos, random (respeta los equipos ya armados), FFA o Rojo vs Azul. Incluye chat de equipo (`/c`), coordenadas (`/coords`) e inventario de equipo (`/ti`).
- **Ironman / Paperman** con anuncio progresivo.
- **Estadísticas globales**: asesinatos, partidas jugadas, ironmans, papermans y Top Killers. Se ven con la tecla **G** (Acciones rápidas) o con `/stats`.
- **Discord**: anuncio del host con plantilla y wins automáticas por webhook, con un canal aparte para las wins.
- **Modo pruebas**: la partida se juega normal pero no cuenta para las estadísticas ni se anuncia en Discord.
- Locator bar con cabezas, scoreboard y HUD propios, y espectadores sin coordenadas.

## Instalar
1. Descargá el jar de la sección **Releases**.
2. Ponelo en `plugins/` de un server **Paper 26.3** con **Java 25**.
3. Reiniciá el server. La primera vez hace falta un reinicio más para que funcione la tecla G.

## Comandos principales
| Comando | Qué hace |
|---|---|
| `/uhc` | Abre el Host Menu (staff) |
| `/uhc game start` / `/uhc game end [jugador\|equipo]` | Empezar o terminar la partida, con ganador opcional |
| `/uhc win <jugador\|equipo>` | Elige al ganador y termina la partida |
| `/uhc preset load <nombre>` | Carga un preset |
| `/uhc discord [hora]` | Manda el anuncio del host a Discord |
| `/uhc salir` | Un staff sale de la partida para espectar, sin que cuente como muerte |
| `/stats [jugador\|top]` | Estadísticas globales |
| `/c` | Cambia entre chat de equipo y chat general |

## Compilar
```
mvn package
```
Necesita Java 25 y el repositorio de PaperMC (ya está en el `pom.xml`).

## API web de estadísticas

Desde la 1.15.0 el plugin puede servir las estadísticas en JSON (solo lectura).

1. Abrí un puerto extra en tu host (en Kinetic: **Network → Network & Ports → Open Port**).
2. En la consola: `uhc statsapi on <puerto>` (se guarda en `config.yml` → `stats-api`).
3. Opcional: `uhc statsapi token <clave>` para pedir un token (`?token=...` o header `Authorization: Bearer ...`).

| Endpoint | Descripción |
|---|---|
| `GET /api` | Índice |
| `GET /api/player/{nombre\|uuid}` | Stats de un jugador (kills, muertes, K/D, arma más usada, dimensión más frecuente, manzanas de oro, récord, mejor compañero...) |
| `GET /api/players` | Jugadores registrados |
| `GET /api/top?by=kills&limit=10` | Ranking (`kills`, `deaths`, `games`, `ironmans`, `papermans`, `gapples`, `best-game`, `kd`) |
| `GET /api/general` | Totales del servidor, mejor dúo, récord y top 3 |
