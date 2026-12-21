package com.example.begger.manager;

import com.example.begger.context.*;
import com.example.begger.system.Rank;
import com.example.begger.system.impl.RankBeggerModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.Locale;

final class NebulaHud {
    static final float HEADER_SCALE=1.25f;
    static final int RING_CENTER=32, RING_RADIUS=17, HEADER_OFFSET=41;
    static final Color WHITE=new Color(0xf1fbff), MUTED=new Color(0x91b6be),
        PINK=new Color(0xf966ee), CYAN=new Color(0x45d8ed), LIME=new Color(0xc9ff45);
    private final NebulaGlass glass=new NebulaGlass();
    private final BufferedImage layer=new BufferedImage(338,530+AiSection.HEIGHT,BufferedImage.TYPE_INT_ARGB);
    private final Font body=font("inter.ttf"),heading=font("montserrat.ttf");
    private long refreshed;
    private Rank lastRank;
    private boolean fallback;
    private int lastCount=-1;
    private static Font font(String name){
        try(InputStream s=NebulaHud.class.getResourceAsStream("/assets/minecraft/.res/f/"+name)){
            return Font.createFont(Font.TRUETYPE_FONT,s);
        }catch(Exception e){return new Font("SansSerif",Font.PLAIN,12);}
    }
    private void text(Graphics2D g,String s,int x,int y,float size,Color color,boolean bold,boolean right,int max){
        Font f=(bold?heading:body).deriveFont(bold?Font.BOLD:Font.PLAIN,size);
        g.setFont(f);g.setColor(color);
        FontMetrics fm=g.getFontMetrics();
        if(fm.stringWidth(s)>max){
            while(s.length()>1&&fm.stringWidth(s+"...")>max)s=s.substring(0,s.length()-1);
            s+="...";
        }
        int left=right?x-fm.stringWidth(s):x;
        if(bold){
            Shape glyphs=f.createGlyphVector(g.getFontRenderContext(),s).getOutline(left,y);
            g.fill(glyphs);
            g.setStroke(new BasicStroke(size>=24?1.05f:size>=14?.55f:.40f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            g.draw(glyphs);
        }else g.drawString(s,left,y);
    }
    private void pair(Graphics2D g,int y,String a,String b,String c,String d,Color value){
        text(g,a,12,y,9,MUTED,true,false,124);
        text(g,c,257,y,9,MUTED,true,true,116);
        text(g,b,12,y+18,13,value,false,false,125);
        text(g,d,257,y+18,13,WHITE,false,true,115);
    }
    private static String time(long seconds){
        long h=seconds/3600,m=seconds/60%60;
        return (h>0?h+"h ":"")+(m>0||h>0?m+"m ":"")+seconds%60+"s";
    }
    BufferedImage paint(BeggerContext c,long now,boolean smart,boolean safe,boolean pending,boolean flat){
        Graphics2D g=layer.createGraphics();
        g.setComposite(AlphaComposite.Clear);g.fillRect(0,0,layer.getWidth(),layer.getHeight());g.setComposite(AlphaComposite.SrcOver);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);

        if(flat){
            g.setColor(new Color(18,37,48,228));g.fillRoundRect(0,0,layer.getWidth()-1,layer.getHeight()-1,20,20);
            g.setColor(new Color(95,174,187,120));g.drawRoundRect(0,0,layer.getWidth()-1,layer.getHeight()-1,20,20);
        }
        java.awt.geom.AffineTransform base=g.getTransform();
        g.scale(HEADER_SCALE,HEADER_SCALE);g.translate(0,-HEADER_OFFSET);
        long sec=Math.max(0,(now-c.sessionStartTime)/1000);
        boolean done=c.currentRank==Rank.MVP_PLUS_PLUS;
        boolean active=now-c.lastGiftTime<120000 && c.lastGiftTime>0;
        String next=done?"Complete":Rank.values()[c.currentRank.ordinal()+1].getName();
        String status=pending?"Checking gift":done?"Goal reached":c.failsafeState!=FailsafeState.BEGGING?"Finding lobby":
            smart&&!active&&c.firstBegSent?"Waiting for gifts":"Requesting "+next;
        g.setColor(new Color(110,174,181,70));g.setStroke(new BasicStroke(3));g.drawOval(RING_CENTER-RING_RADIUS,HEADER_OFFSET+RING_CENTER-RING_RADIUS,2*RING_RADIUS,2*RING_RADIUS);
        int[] star={0x0080,0x01c0,0x01c0,0x0ff8,0x07f0,0x03e0,0x03e0,0x0770,0x0630,0x0000,0x0000};
        for(int i=0;i<star.length;i++)for(int j=0;j<15;j++)if((star[i]&(1<<j))!=0){
            g.setColor(i<4?new Color(0xffffb1):i<7?LIME:new Color(0x76cb43));
            g.fillRect(32+(j-7)*2,62+i*2,2,2);
        }
        text(g,"Rank Begger",65,70,13.5f,PINK,true,false,185);
        text(g,status,65,88,11,WHITE,false,false,185);
        text(g,"MESSAGES / HR",12,114,10,MUTED,true,false,235);
        text(g,String.format(Locale.US,"%,d",Math.round(c.messagesSent*3600.0/Math.max(1,sec))),11,155,32,WHITE,true,false,244);
        pair(g,186,"TOTAL SENT",""+c.messagesSent,"SESSION TIME",time(sec),WHITE);
        pair(g,227,"CURRENT RANK",c.currentRank.getName(),"NEXT RANK",next,PINK);
        pair(g,268,"PLAYER",c.targetUsername==null?"Waiting":c.targetUsername,"LAST GIFT",c.lastGiftTime==0?"—":time(Math.max(0,now-c.lastGiftTime)/1000),WHITE);
        text(g,"SESSION DETAILS",12,309,9,MUTED,true,false,230);
        String[] names={"Gifter active","Last gifter","Since promotion","Smart mode","Lobby recovery","Gift status","Progress","Last message"};
        String[] vals={active?"Yes":"No",c.lastGifterName==null?"—":c.lastGifterName,""+c.messagesSinceLastGift,smart?"On":"Off",safe?"On":"Off",pending?"Pending":"Idle",c.currentRank.ordinal()+" / 5",c.lastSentMessage==null?"—":c.lastSentMessage};
        int[] colors={0x77de98,0xffcb71,0x70ccff,0xa990f4,0xe8f5fe,0xff92df,0x9caaff,0x79d9cc};
        for(int i=0;i<7;i++){
            int y=329+19*i;
            g.setColor(new Color(colors[i]));g.fillPolygon(new int[]{18,23,18,13},new int[]{y-9,y-4,y+1,y-4},4);
            g.setColor(new Color(0,0,0,66));g.fillPolygon(new int[]{13,23,18},new int[]{y-4,y-4,y+1},3);
            text(g,names[i],31,y,11,WHITE,false,false,104);
            text(g,vals[i],257,y,11,PINK,false,true,118);
        }
        g.setTransform(base);
        AiSection.draw(g,c,now,pending,530,layer.getWidth(),body,PINK);
        g.dispose();return layer;
    }
    void render(BeggerContext c,RankBeggerModule mod,boolean pending){
        Minecraft mc=Minecraft.getMinecraft();
        int sw=mc.displayWidth,sh=mc.displayHeight;
        if(sw<1||sh<1)return;
        int gui=new ScaledResolution(mc).getScaleFactor();
        float scale=Math.min(sw/1920f,sh/1080f);
        int x=Math.max(0,Math.min((int)(sw-layer.getWidth()*scale),(int)Math.round(mod.hudX.getValue()*gui)));
        int y=Math.max(0,Math.min((int)(sh-layer.getHeight()*scale),(int)Math.round(mod.hudY.getValue()*gui)));
        long now=System.currentTimeMillis();
        boolean dirty=now-refreshed>=250||lastRank!=c.currentRank||lastCount!=c.messagesSent||fallback!=glass.fallback();
        if(dirty){

            fallback=glass.fallback();
            paint(c,now,
                mod.smartMode.isEnabled(),mod.failsafe.isEnabled(),pending,fallback);
            refreshed=now;lastRank=c.currentRank;lastCount=c.messagesSent;
        }
        float progress= Math.max(0f,Math.min(1f,(float)(now-c.lastBegTime)/Math.max(1000f,(float)(mod.delay.getValue()*1000+c.currentJitter))));
        glass.draw(x,y,sw,sh,scale,gui,layer,dirty,progress);
    }
}



