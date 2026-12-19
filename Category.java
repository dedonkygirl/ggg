package dev.nexus.module;

public enum Category {
    RENDER("Render"),
    WORLD("World"),
    PLAYER("Player"),
    HUD("HUD");

    public final String label;

    Category(String label) {
        this.label = label;
    }
}
