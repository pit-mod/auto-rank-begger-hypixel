package com.example.begger.local;

import net.minecraft.client.Minecraft;

import com.example.begger.ui.menu.*;
import static com.example.begger.ui.menu.InfoPanel.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import java.io.IOException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public final class ActivityLog extends GuiScreen {
    private static final Deque<String> lines=new ArrayDeque<>();
    private static final DateTimeFormatter CLOCK=DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final KeyBinding KEY=new KeyBinding("Activity log",Keyboard.KEY_F8,"Rank Begger");
    private int scroll;
    public static void register(){
        com.example.begger.manager.Trace.listener=ActivityLog::add;
        ClientRegistry.registerKeyBinding(KEY);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new ActivityLog());
    }
    public static synchronized void add(String line){
        lines.addFirst(CLOCK.format(LocalTime.now())+"  "+line);
        while(lines.size()>1000)lines.removeLast();
    }
    static synchronized List<String> snapshot(int max){
        List<String> out=new ArrayList<>();
        for(String s:lines){out.add(s);if(out.size()==max)break;}
        return out;
    }
    @SubscribeEvent public void onKey(InputEvent.KeyInputEvent event){
        if(KEY.isPressed()){scroll=0;Minecraft.getMinecraft().displayGuiScreen(this);}
    }
    private static String keyName(){
        return net.minecraft.client.settings.GameSettings.getKeyDisplayString(KEY.getKeyCode());
    }
    private static int tint(String line){
        String lower=line.toLowerCase(Locale.ROOT);
        if(lower.contains("failed")||lower.contains("blocked")||lower.contains("error"))return RED;
        if(lower.contains("unconfirmed"))return GOLD;
        if(lower.contains("confirmed")||lower.contains("approved"))return GREEN;
        if(lower.contains("gift")||lower.contains("accept"))return GOLD;
        return line.startsWith("AI ")?VIOLET:BLUE;
    }
    @Override public void drawScreen(int x,int y,float ticks){
        GuiDraw.beginBatch();GuiDraw.enterMenu();
        int w=Math.min(620,width-24),left=(width-w)/2;
        GuiChrome.backdrop(width,height,1);
        GuiDraw.pushTranslate(left,10);
        try{
            InfoPanel.panel(w,height-20,BLUE,1);
            InfoPanel.header(w,"Activity log","Rank Begger",keyName()+"  /  ESC",BLUE,BLUE,1);
            InfoPanel.divider(8,31,w-8,1);
            List<String> all=new ArrayList<>();
            for(String s:snapshot(1000))all.addAll(GuiDraw.font().listFormattedStringToWidth(s,w-30));
            int rows=Math.max(1,(height-79)/12);
            scroll=Math.min(scroll,Math.max(0,all.size()-rows));
            for(int i=0;i<rows&&i+scroll<all.size();i++){
                String line=all.get(i+scroll);
                GuiDraw.circle(11,42+i*12,1.5f,tint(line.length()>10?line.substring(10):line));
                InfoPanel.text(line,18,39+i*12,.9f,w-28,i==0?TEXT:MUTED,1);
            }
            InfoPanel.divider(8,height-40,w-8,1);
            InfoPanel.text("Scroll or PgUp / PgDn     Home for latest     Esc to close",11,height-33,.8f,w-22,MUTED,1);
        }finally{GuiDraw.popMatrix();GuiDraw.exitMenu();GuiDraw.endBatch();}
    }
    @Override public void handleMouseInput()throws IOException{
        super.handleMouseInput();scroll=Math.max(0,scroll+3*Integer.signum(Mouse.getEventDWheel()));
    }
    @Override protected void keyTyped(char c,int key)throws IOException{
        if(key==Keyboard.KEY_PRIOR)scroll+=10;
        if(key==Keyboard.KEY_NEXT)scroll=Math.max(0,scroll-10);
        if(key==Keyboard.KEY_HOME)scroll=0;
        if(key==KEY.getKeyCode())mc.displayGuiScreen(null);
        super.keyTyped(c,key);
    }
    @Override public boolean doesGuiPauseGame(){return false;}
}

