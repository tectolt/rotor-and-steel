# Rotor & Steel — Tactical Combined-Arms Vehicle Mod for Minecraft 1.21.1 (Fabric)

**Rotor & Steel** is an MCHeli-inspired combat vehicle mod for **Minecraft 1.21.1 (Fabric)**: pilot attack & transport helicopters, fly fighter jets and close-air-support planes, drive main battle tanks with independent slewing turrets, defend bases with anti-air emplacements, browse packs in an interactive Tactical Hangar UI, and expand the game with custom JSON + Wavefront `.obj` + PNG resource packs.

---

## Included Vehicles

| Vehicle | ID | Category | Seats | Armament |
|---|---|---|---|---|
| **AH-64 Apache** | `ah64_apache` | Helicopter | 2 (Pilot + Chin Gunner) | M230 30mm Chain Gun, Hydra-70 Rockets, AGM-114 Hellfire Lock-On Missiles, 16 Flares |
| **UH-60 Black Hawk** | `uh60_blackhawk` | Helicopter | 4 (Pilot, Co-Pilot, L/R Door Gunners) | Hydra-70 Rockets, Dual M134 7.62mm Miniguns, 20 Flares |
| **F-16 Fighting Falcon** | `f16_falcon` | Plane / Jet | 1 (Pilot) | M61 Vulcan 20mm, AIM-9X Sidewinder Lock-On AAM, Mk-82 500lb Bombs, 24 Flares |
| **A-10 Thunderbolt II** | `a10_warthog` | Plane / CAS | 1 (Pilot) | GAU-8/A Avenger 30mm, Hydra-70 Rockets, AGM-114 Hellfire, Mk-82 Bombs, 24 Flares |
| **M1A2 Abrams MBT** | `m1a2_abrams` | Tank | 2 (Driver/Main Gunner + Commander MG) | M256 120mm Cannon, M2HB .50 Cal MG, 8 Smoke/Flares |
| **M163 Vulcan AA Turret** | `m163_vulcan` | Static Turret | 1 (AA Operator) | M61 Vulcan 20mm AA, FIM-92 Stinger SAM Lock-On Missiles |
| **Mi-24V Hind Gunship** *(Built-in Cold War Pack)* | `mi24_hind` | Helicopter | 4 (Pilot, Front Gunner, 2 Troops) | S-8 80mm Rockets, M230 30mm Chain Gun, AGM-114 Hellfire, 24 Flares — uses bundled articulated `.obj` + camo `.png` |

---

## UI & Cockpit Avionics

- **Tactical Hangar & Pack Browser (`V` or Right-Click Hangar Tablet):** Filter built-in and custom packs (`ALL / HELI / PLANE / TANK / AA / CUSTOM`), inspect hull/armor/speed/crew/weapon dossiers, verify custom `.obj` & `.png` resource pack asset status, cycle HUD color themes, hot-reload model caches, and deploy vehicles (Creative / OP).
- **In-Vehicle Crew & Avionics Console (`U` while seated):** Click any open seat to transfer directly, click any seat weapon to equip, toggle engine / auto-hover / landing gear, deploy flares, and adjust HUD theme, radar zoom (`0.5x / 1.0x / 1.5x`), and control hints.
- **Multi-Theme Cockpit HUD (`K` to cycle):** Choose between **NVG Green**, **Amber FLIR**, **Stealth Cyan**, and **Crimson Night** (persisted in `config/rotorandsteel-client.json`), featuring a scrolling compass tape, graduated pitch ladder, circular entity radar scope with incoming missile alerts, 3D-projected target lock-on diamond, and weapon slot strip.

---

## Controls

| Key | Action |
|---|---|
| `W / S` | Pitch forward/back (Helicopter), Throttle up/down (Plane), Drive forward/reverse (Tank) |
| `A / D` | Roll/strafe (Helicopter), Bank left/right (Plane), Pivot steer (Tank) |
| `Space` / `Left Ctrl` | Collective / Throttle Up & Down |
| `Mouse Look` | Yaw / Pitch aiming & independent Turret Slew |
| `Left Click` or `F` | Fire active weapon |
| `G` / `R` | Cycle weapon / Reload active weapon |
| `X` | Deploy countermeasure flares |
| `H` | Toggle Auto-Hover (Helicopters) / Landing Gear (Planes) |
| `Z` / `I` | Cycle Seat / Toggle Engine Power |
| `V` | Open **Tactical Hangar & Pack Browser** |
| `U` | Open **In-Vehicle Crew & Avionics Console** |
| `N` | Open **Interactive Flight & Controls Guide** |
| `K` | Cycle Cockpit HUD Theme |
| `Left Shift` | Dismount vehicle |

---

## Commands

Both `/rotorandsteel` and shorthand `/rs` work:
- `/rs list` — List all built-in + custom pack vehicles
- `/rs spawn <vehicleId>` / `/rs give <vehicleId>` — Spawn or receive vehicle blueprint
- `/rs repair` / `/rs refuel` / `/rs resupply` — Maintain the vehicle you are riding

---

## Custom Resource & Data Packs

The **Cold War Pack (Mi-24V Hind)** is **built directly into `rotorandsteel-1.0.0.jar`** as a `DEFAULT_ENABLED` Fabric built-in resource & data pack (visible and toggleable in Minecraft's Resource Packs & Data Packs menus with zero extra setup).

To build your own packs, see [`CUSTOM_PACKS.md`](CUSTOM_PACKS.md) and the standalone starter template in [`examples/mi24-hind-custom-pack/`](examples/mi24-hind-custom-pack/).

---

## Building from Source

Requires Java 21:
```bash
./gradlew build
```
Output JAR: `build/libs/rotorandsteel-1.0.0.jar`
