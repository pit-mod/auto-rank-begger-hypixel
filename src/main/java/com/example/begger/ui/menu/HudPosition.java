package com.example.begger.ui.menu;

import net.minecraft.client.gui.GuiChat;
import com.example.begger.RankBegger;
import com.example.begger.system.impl.RankBeggerModule;

public class HudPosition extends GuiChat {
    private boolean drag;
    private double dx,dy;
    private final RankBeggerModule mod=RankBegger.moduleManager.getModuleByClass(RankBeggerModule.class);
    public HudPosition(){super("");}
    @Override public void onGuiClosed(){com.example.begger.Config.save();super.onGuiClosed();}
    @Override public void drawScreen(int x,int y,float p){
        int a=(int)mod.hudX.getValue(),b=(int)mod.hudY.getValue();
        drawRect(a,b,a+122,b+22,0xBB15191F);
        mc.fontRendererObj.drawStringWithShadow("Drag Rank HUD",a+6,b+6,0xFFFFFF);
    }
    @Override protected void mouseClicked(int x,int y,int button){
        dx=x-mod.hudX.getValue();dy=y-mod.hudY.getValue();
        drag=button==0 && dx>=0 && dx<=122 && dy>=0 && dy<=22;
    }
    @Override protected void mouseClickMove(int x,int y,int button,long time){
        if(!drag)return;
        mod.hudX.setValue(Math.min(width-122,x-dx));
        mod.hudY.setValue(Math.min(height-22,y-dy));
    }
    @Override protected void mouseReleased(int x,int y,int button){drag=false;}
    @Override protected void keyTyped(char c,int code){if(code==1)mc.displayGuiScreen(null);}
}