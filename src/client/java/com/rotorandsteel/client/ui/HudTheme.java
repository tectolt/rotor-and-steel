package com.rotorandsteel.client.ui;

/**
 * Selectable military cockpit HUD phosphor color palettes.
 */
public enum HudTheme {
    NVG_GREEN("NVG Green", 0xFF33FF66, 0x9933FF66, 0x5206160B, 0xFF44EEFF),
    AMBER_FLIR("Amber FLIR", 0xFFFFBB33, 0x99FFBB33, 0x521A1205, 0xFFFFEE88),
    STEALTH_CYAN("Stealth Cyan", 0xFF44EEFF, 0x9944EEFF, 0x5206161C, 0xFF88FFCC),
    CRIMSON_NIGHT("Crimson Night", 0xFFFF4455, 0x99FF4455, 0x521C0609, 0xFFFFBB66);

    public final String label;
    public final int primary;
    public final int dim;
    public final int panelBg;
    public final int accent;

    HudTheme(String label, int primary, int dim, int panelBg, int accent) {
        this.label = label;
        this.primary = primary;
        this.dim = dim;
        this.panelBg = panelBg;
        this.accent = accent;
    }

    public HudTheme next() {
        HudTheme[] vals = values();
        return vals[(this.ordinal() + 1) % vals.length];
    }
}
