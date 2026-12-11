package io.fluxmenu.paper;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** YAML 菜单定义（面向服主/非开发者）。 */
public final class MenuDefinition {

    public String title = "菜单";
    public float x = -2.0f;
    public float y = 1.0f;
    public boolean background = true;
    public float width = 3.4f;
    public float height = 1.8f;
    /** null = 用 config 的默认值。 */
    public Boolean follow = null;
    /** 位置不动、只转向玩家。 */
    public Boolean face = null;
    public final List<Widget> widgets = new ArrayList<>();

    public record Widget(String type, String id, String text, String source, List<String> sources,
                         float x, float y, float w, float h, float scale, String action) {}

    public static MenuDefinition load(File file) {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        MenuDefinition def = new MenuDefinition();
        def.title = yaml.getString("title", "菜单");
        def.x = (float) yaml.getDouble("x", -2.0);
        def.y = (float) yaml.getDouble("y", 1.0);
        def.background = yaml.getBoolean("background", true);
        def.width = (float) yaml.getDouble("width", 3.4);
        def.height = (float) yaml.getDouble("height", 1.8);
        if (yaml.get("follow") != null) def.follow = yaml.getBoolean("follow");
        if (yaml.get("face") != null) def.face = yaml.getBoolean("face");
        for (Map<?, ?> raw : yaml.getMapList("widgets")) {
            String type = str(raw.get("type"), "text");
            String id = str(raw.get("id"), type + "_" + def.widgets.size());
            String text = str(raw.get("text"), "");
            String source = str(raw.get("source"), null);
            List<String> sources = new ArrayList<>();
            Object list = raw.get("sources");
            if (list instanceof List<?> l) for (Object o : l) sources.add(String.valueOf(o));
            def.widgets.add(new Widget(type, id, text, source, sources,
                    f(raw.get("x"), 0.15f), f(raw.get("y"), -0.15f),
                    f(raw.get("w"), 0f), f(raw.get("h"), 0f),
                    f(raw.get("scale"), 0.5f), str(raw.get("action"), null)));
        }
        return def;
    }

    private static String str(Object o, String def) { return o == null ? def : String.valueOf(o); }

    private static float f(Object o, float def) {
        if (o instanceof Number n) return n.floatValue();
        if (o instanceof String s) {
            try { return Float.parseFloat(s); } catch (NumberFormatException ignored) { return def; }
        }
        return def;
    }
}
