# Rotor & Steel — Tactical Combined-Arms Vehicle Mod for Minecraft 1.21.1 (Fabric)

**Rotor & Steel** is a tactical combat vehicle mod for **Minecraft 1.21.1 (Fabric)**: pilot attack & transport helicopters, fly fighter jets and close-air-support planes, drive main battle tanks with independent slewing turrets, defend bases with anti-air emplacements, browse packs in an interactive Tactical Hangar UI, and expand the game with custom JSON + Wavefront `.obj` + PNG resource packs.

---

## Included Vehicles

| Vehicle | ID | Category | Seats | Armament |
|---|---|---|---|---|
| **RH-64 Kestrel** | `ah64_apache` | Helicopter | 2 (Pilot + Chin Gunner) | 30mm Chin Autocannon, 70mm Unguided Rockets, ATGM-14 Spearhead Lock-On Missiles, 16 Flares |
| **UH-60 Ironhawk** | `uh60_blackhawk` | Helicopter | 4 (Pilot, Co-Pilot, L/R Door Gunners) | 70mm Unguided Rockets, Dual 7.62mm Rotary Miniguns, 20 Flares |
| **F-16S Talon** | `f16_falcon` | Plane / Jet | 1 (Pilot) | 20mm Rotary Autocannon, IR-9 Viper Lock-On AAM, 500lb GP Gravity Bombs, 24 Flares |
| **A-10C Badger** | `a10_warthog` | Plane / CAS | 1 (Pilot) | 30mm Rotary Cannon, 70mm Unguided Rockets, ATGM-14 Spearhead, 500lb Bombs, 24 Flares |
| **MBT-1A Bastion** | `m1a2_abrams` | Tank | 2 (Driver/Main Gunner + Commander MG) | 120mm Smoothbore Tank Cannon, .50 Cal Heavy MG, 8 Smoke/Flares |
| **AA-163 Sentry Turret** | `m163_vulcan` | Static Turret | 1 (AA Operator) | 20mm Rotary Autocannon, SAM-92 Needle Lock-On Missiles |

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

To build your own add-on vehicle/weapon packs using JSON, Wavefront `.obj`, and PNG liveries, see [`CUSTOM_PACKS.md`](CUSTOM_PACKS.md).

---

## Building from Source

Requires Java 21:
```bash
./gradlew build
```
Output JAR: `build/libs/rotorandsteel-1.0.0.jar`

---

## License & Legal Notices

- Released under the [MIT License](LICENSE). See [NOTICE](NOTICE) for copyright, asset licensing, and third-party dependency attributions.
- **Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.**
- All vehicle and weapon designations in this mod are fictionalized for gameplay purposes. Internal resource IDs are retained solely for world and data-pack compatibility.
- This mod performs no telemetry, analytics, or external network requests. Local preferences are stored only in `config/rotorandsteel-client.json`.

