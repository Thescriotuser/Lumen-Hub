package com.lumen.module;

public class Module {
    public enum Category {
        RENDER("Render"), HUD("HUD"), WORLD("World");
        public final String label;
        Category(String label) { this.label = label; }
    }

    public final String name, description;
    public final Category category;
    private boolean enabled;

    public Module(String name, String description, Category category, boolean enabled) {
        this.name = name; this.description = description; this.category = category; this.enabled = enabled;
    }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean e) { enabled = e; }
    public void toggle() { enabled = !enabled; }
}
