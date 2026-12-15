# Creating Custom Resource Packs & Vehicle Packs for Rotor & Steel

**Rotor & Steel** supports modular expansion packs using standard Minecraft **Data Packs** (stats, weapons, seats) + **Resource Packs** (custom `.png` skins, UV-mapped Wavefront `.obj` 3D models, articulated spinning rotors & turrets, and custom sound events).

---

## 1. Reskinning Built-in Vehicles (Resource Pack Only)

To override the skin of any vehicle without writing new JSONs or `.obj` models, point `"texture"` in a datapack override JSON to your PNG, or drop textures in your resource pack:

```
my-skin-pack/
├── pack.mcmeta
└── assets/
    └── my_pack/
        └── textures/
            └── vehicles/
                └── desert_kestrel.png
```

Then reference `"texture": "my_pack:textures/vehicles/desert_kestrel.png"` in your vehicle JSON.

---

## 2. Adding a Brand-New Vehicle with Custom `.obj` Models & Articulated Parts

Export your model from **Blender** or **Blockbench** as **Wavefront `.obj`** (Y-up, +Z forward, triangulated or quads, with UVs enabled).

You have two options:

### Option A: Single-Mesh `.obj`
```json
{
  "id": "my_jet",
  "displayName": "JX-27 Raptor",
  "category": "PLANE",
  "packName": "Custom Jet Pack",
  "objModel": "my_pack:models/vehicles/jx27.obj",
  "texture": "my_pack:textures/vehicles/jx27.png"
}
```

### Option B: Articulated Multi-Part `.obj` (`objParts`)
Split spinning rotors or slewing turrets/barrels into separate `.obj` files centered at `(0, 0, 0)` around their rotation pivot:

```json
"texture": "my_pack:textures/vehicles/custom_heli.png",
"objParts": {
  "body": "my_pack:models/vehicles/custom_heli_body.obj",
  "mainRotor": "my_pack:models/vehicles/custom_heli_rotor.obj",
  "tailRotor": "my_pack:models/vehicles/custom_heli_tail_rotor.obj",
  "turret": "",
  "barrel": "",
  "scale": 1.0,
  "offsetY": 0.0,
  "rotorPivotY": 2.65,
  "rotorPivotZ": 0.15,
  "tailRotorPivotX": 0.28,
  "tailRotorPivotY": 2.25,
  "tailRotorPivotZ": -5.8
}
```

For tanks or AA turrets, provide `"turret"` and `"barrel"` plus `"turretPivotY/Z"` and `"barrelPivotY/Z"` — Rotor & Steel will automatically rotate the turret 360° and elevate the gun barrel to match the gunner's aim!

---

## 3. Custom Engine & Weapon Sounds

Add a standard `assets/<your_namespace>/sounds.json` and `.ogg` files in your resource pack, then set:
- `"engineSound": "my_pack:helicopter_turbine"` on your vehicle JSON
- `"soundId": "my_pack:cannon_fire"` on your weapon JSON

---

## 4. Installing & Live-Reloading Your Pack

1. Copy your pack folder (or `.zip`) into:
   - **Resource Pack** (models, textures, sounds): `.minecraft/resourcepacks/` and enable it under **Options → Resource Packs**.
   - **Data Pack** (vehicle & weapon JSONs): `<world>/datapacks/` and run `/reload`.
2. **Hot-Reload while iterating:**
   - Edit your `.obj` or `.png` and press **`F3 + T`** in Minecraft (or click **`Reload Packs`** inside the **Tactical Hangar UI (`V`)**) to see changes immediately!
   - Edit vehicle/weapon JSONs and run `/reload` — all multiplayer clients sync automatically.
3. Open the **Tactical Hangar (`V` or Hangar Tablet)** and click the **`CUSTOM`** filter tab to verify every `[LOADED]` model & skin asset and deploy your custom vehicle!
