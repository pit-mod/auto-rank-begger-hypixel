package com.example.begger.ui.menu;
import com.example.begger.settings.Setting;
import com.example.begger.settings.impl.*;
import java.util.*;
public final class SettingDefaults {
    private static final Map<Setting,Object> defaults=new WeakHashMap<>();
    private static Object value(Setting s){
        if(s instanceof BooleanSetting)return ((BooleanSetting)s).isEnabled();
        if(s instanceof NumberSetting)return ((NumberSetting)s).getValue();
        if(s instanceof SimpleModeSetting)return ((SimpleModeSetting)s).getSelected();
        if(s instanceof InputSetting)return ((InputSetting)s).getContent();
        return null;
    }
    public static void capture(Setting s){defaults.put(s,value(s));}
    static boolean modified(Setting s){return defaults.containsKey(s)&&!Objects.equals(value(s),defaults.get(s));}
    static void reset(Setting s){
        Object o=defaults.get(s);
        if(o==null)return;
        if(s instanceof BooleanSetting)((BooleanSetting)s).setEnabled((Boolean)o);
        if(s instanceof NumberSetting)((NumberSetting)s).setValue((Double)o);
        if(s instanceof SimpleModeSetting)((SimpleModeSetting)s).setSelected((String)o);
        if(s instanceof InputSetting)((InputSetting)s).setContent((String)o);
    }
}