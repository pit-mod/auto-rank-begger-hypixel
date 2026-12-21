package com.example.begger;

import com.example.begger.system.Rank;
import com.example.begger.system.Module;
import com.example.begger.settings.Setting;
import com.example.begger.settings.impl.*;
import net.minecraftforge.common.config.Configuration;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Config {
    private static Configuration config;

    public static Map<Rank, List<String>> rankMessages = new HashMap<>();
    public static List<String> messages = new ArrayList<>();

    public static void init(File file) {
        config = new Configuration(file);

        load();
    }

    private static void load() {
        config.load();
        messages=new ArrayList<>(java.util.Arrays.asList(config.getStringList("templates","General",new String[0],"Custom rank messages")));

        if (RankBegger.moduleManager != null) {
            for (Module m : RankBegger.moduleManager.getModules()) {
                // A manual action must never fire from saved configuration.
                if (m instanceof com.example.begger.system.impl.WebhookTestModule) continue;
                boolean savedState = config.getBoolean("toggled", m.getName(), m.toggled, "Is module enabled");
                if (savedState != m.toggled) {
                    m.toggled = savedState;
                    if (m.toggled) m.onEnable();
                    else m.onDisable();
                }
                if (RankBegger.settingsManager != null) {
                    for (Setting s : RankBegger.settingsManager.getValuesByMod(m)) {
                        if (s instanceof BooleanSetting) {
                            ((BooleanSetting) s).setEnabled(config.getBoolean(s.getName(), m.getName(), ((BooleanSetting) s).isEnabled(), ""));
                        } else if (s instanceof NumberSetting) {
                            ((NumberSetting) s).setValue(config.getFloat(s.getName(), m.getName(), (float) ((NumberSetting) s).getValue(), -10000f, 10000f, ""));
                        } else if (s instanceof SimpleModeSetting) {
                            ((SimpleModeSetting) s).setSelected(config.getString(s.getName(), m.getName(), ((SimpleModeSetting) s).getSelected(), ""));
                        } else if (s instanceof InputSetting) {
                            ((InputSetting) s).setContent(config.getString(s.getName(), m.getName(), ((InputSetting) s).getContent(), ""));
                        }
                    }
                }
            }
        }

        if (config.hasChanged()) {
            config.save();
        }
    }

    public static void save() {
        config.get("General","templates",new String[0]).set(messages.toArray(new String[0]));

        if (RankBegger.moduleManager != null) {
            for (Module m : RankBegger.moduleManager.getModules()) {
                if (m instanceof com.example.begger.system.impl.WebhookTestModule) continue;
                config.get(m.getName(), "toggled", false).set(m.toggled);
                if (RankBegger.settingsManager != null) {
                    for (Setting s : RankBegger.settingsManager.getValuesByMod(m)) {
                        if (s instanceof BooleanSetting) {
                            config.get(m.getName(), s.getName(), false).set(((BooleanSetting) s).isEnabled());
                        } else if (s instanceof NumberSetting) {
                            config.get(m.getName(), s.getName(), 0.0).set(((NumberSetting) s).getValue());
                        } else if (s instanceof SimpleModeSetting) {
                            config.get(m.getName(), s.getName(), "").set(((SimpleModeSetting) s).getSelected());
                        } else if (s instanceof InputSetting) {
                            config.get(m.getName(), s.getName(), "").set(((InputSetting) s).getContent());
                        }
                    }
                }
            }
        }

        config.save();
    }
}