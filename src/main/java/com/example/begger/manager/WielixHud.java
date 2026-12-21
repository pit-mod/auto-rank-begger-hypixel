package com.example.begger.manager;

import com.example.begger.context.BeggerContext;
import com.example.begger.context.FailsafeState;
import com.example.begger.system.Rank;
import com.example.begger.system.impl.RankBeggerModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.Locale;

final class WielixHud {
    private static final int W=342,H=614+AiSection.HEIGHT;
    private static final Font BODY=new Font("Arial",Font.BOLD,14),TITLE=BODY.deriveFont(18f),
            CAPTION=BODY.deriveFont(13f),NUMBER=BODY.deriveFont(34f);
    private static final Color LIGHT=new Color(0xf5f3ff),SOFT=new Color(233,232,248,195),
            MUTED=new Color(226,223,246,154),GOOD=new Color(0x84ed96),WARM=new Color(0xff9876);
    private final NebulaGlass glass=new NebulaGlass(true);
    final BufferedImage panel=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB);
    private long refreshed;
    private int count=-1;
    private Rank last;
    private boolean waiting,flat;

    private static void text(Graphics2D g,String s,int x,int y,Font font,Color color){
        g.setFont(font);g.setColor(color);g.drawString(s,x,y);
    }
    private static void right(Graphics2D g,String s,int y,Color color){
        text(g,s,W-21-g.getFontMetrics(BODY).stringWidth(s),y,BODY,color);
    }
    private static void row(Graphics2D g,int y,String title,String value,Color color){
        text(g,title,22,y,BODY,SOFT);right(g,value,y,color);
    }
    private static String clock(long seconds){
        return String.format(Locale.ROOT,"%02d:%02d:%02d",seconds/3600,seconds/60%60,seconds%60);
    }
    private static void gem(Graphics2D g,int y,String title,int amount,int rgb){
        Color c=new Color(rgb);
        g.setPaint(new GradientPaint(26,y-11,c.brighter(),37,y,c.darker().darker()));
        g.fillPolygon(new int[]{25,31,37,40,33,27},new int[]{y-5,y-13,y-12,y-5,y+2,y},6);
        g.setColor(c.darker().darker());g.fillOval(29,y-9,7,8);
        g.setColor(c.brighter());g.drawLine(27,y-6,32,y-11);
        text(g,title,48,y,BODY,SOFT);
        right(g,Integer.toString(amount),y,LIGHT);
    }
    void paint(BeggerContext c,long now,boolean pending,boolean smart,boolean safe,boolean fallback){
        long secs=Math.max(0,now-c.sessionStartTime)/1000;
        int level=c.currentRank.ordinal(),max=Rank.values().length-1;
        String next=level==max?"Complete":Rank.values()[level+1].getName();
        String state=pending?"Checking gift":level==max?"Goal reached":
            c.failsafeState!=FailsafeState.BEGGING?"Finding lobby":
            smart && c.firstBegSent && now-c.lastGiftTime>120000?"Waiting for gifts":"Requesting "+next;
        int minute=0,three=0,four=0;
        for(long t:c.times){
            if(now-t<=60000)minute++;
            if(now-t<=180000)three++;
            if(now-t<=240000)four++;
        }
        Graphics2D g=panel.createGraphics();
        try{
            g.setComposite(AlphaComposite.Clear);g.fillRect(0,0,W,H);
            g.setComposite(AlphaComposite.SrcOver);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            RoundRectangle2D card=new RoundRectangle2D.Float(.5f,.5f,W-1,H-1,39,39);
            g.setColor(new Color(10,6,16,fallback?207:100));g.fill(card);
            g.setPaint(new LinearGradientPaint(0,0,0,H,new float[]{0,.25f,.68f,1},new Color[]{
                new Color(32,8,36,142),new Color(20,19,37,48),new Color(28,26,13,16),new Color(20,22,17,60)}));
            g.fill(card);
            g.setPaint(new RadialGradientPaint(-65,125,340,new float[]{0,1},
                new Color[]{new Color(151,168,240,143),new Color(100,136,208,0)}));
            g.fill(card);
            g.setColor(new Color(231,225,255,42));g.draw(card);
            text(g,"Rank Begger",22,38,TITLE,LIGHT);
            right(g,clock(secs),38,SOFT);
            text(g,state,22,59,BODY,SOFT);
            text(g,"Messages / hr",22,93,CAPTION,MUTED);
            text(g,String.format(Locale.US,"%,d",Math.round(c.messagesSent*3600d/Math.max(1,secs))),22,129,NUMBER,LIGHT);
            right(g,c.messagesSent+" total",129,SOFT);
            row(g,180,"Player",c.targetUsername==null?"Waiting":c.targetUsername,LIGHT);
            row(g,209,"Current rank",c.currentRank.getName(),LIGHT);
            row(g,238,"Next rank",next,GOOD);
            row(g,267,"Rank progress",level+" / "+max,LIGHT);
            row(g,296,"Last gift seen",c.lastGiftTime==0?"—":clock(Math.max(0,now-c.lastGiftTime)/1000),LIGHT);
            text(g,"Message tracker",22,339,CAPTION,MUTED);
            gem(g,370,"Last minute",minute,0x24bba1);
            gem(g,399,"Last 3 minutes",three,0x8e78da);
            gem(g,428,"Last 4 minutes",four,0x43abea);
            row(g,457,"Since promotion",""+c.messagesSinceLastGift,LIGHT);
            text(g,"Last gifter",48,486,BODY,SOFT);
            right(g,c.lastGifterName==null?"—":c.lastGifterName,486,LIGHT);
            row(g,515,"Smart mode",smart?"On":"Off",LIGHT);
            row(g,544,"Lobby recovery",safe?"Enabled":"Disabled",safe?GOOD:WARM);
            row(g,589,"Gift status",pending?"Pending":"Idle",pending?GOOD:LIGHT);
            AiSection.draw(g,c,now,pending,614,W,BODY,GOOD);
        }finally{g.dispose();}
    }
    void render(BeggerContext c,RankBeggerModule mod,boolean pending){
        Minecraft mc=Minecraft.getMinecraft();
        int sw=mc.displayWidth,sh=mc.displayHeight;
        if(sw<1||sh<1)return;
        long now=System.currentTimeMillis();
        boolean dirty=now-refreshed>=250||count!=c.messagesSent||pending!=waiting||last!=c.currentRank||flat!=glass.fallback();
        if(dirty){
            flat=glass.fallback();
            paint(c,now,pending,mod.smartMode.isEnabled(),mod.failsafe.isEnabled(),flat);
            refreshed=now;count=c.messagesSent;last=c.currentRank;waiting=pending;
        }
        int factor=new ScaledResolution(mc).getScaleFactor();
        float scale=Math.min(factor/2f,Math.min(sw/(float)W,sh/(float)H));
        int x=Math.max(0,Math.min((int)(sw-W*scale),(int)Math.round(mod.hudX.getValue()*factor)));
        int y=Math.max(0,Math.min((int)(sh-H*scale),(int)Math.round(mod.hudY.getValue()*factor)));
        glass.draw(x,y,sw,sh,scale,factor,panel,dirty,0);
    }
}
