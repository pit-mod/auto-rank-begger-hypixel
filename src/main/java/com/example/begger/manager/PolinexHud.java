package com.example.begger.manager;

import com.example.begger.RankBegger;
import com.example.begger.context.BeggerContext;
import com.example.begger.context.FailsafeState;
import com.example.begger.system.Rank;
import com.example.begger.system.impl.RankBeggerModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import java.util.Locale;

final class PolinexHud {
    private static final int W=396, H=592+AiSection.HEIGHT;
    private static final Color WHITE=new Color(0xf1f4ff), LABEL=new Color(0x9caec9),
        BLUE=new Color(0x85aafa), DIM=new Color(0x97a4ba);
    private static final Font SMALL=new Font("Arial",Font.BOLD,9),
        SECTION=SMALL.deriveFont(10f), BODY=SMALL.deriveFont(14f),
        BIG=SMALL.deriveFont(19f), TITLE=SMALL.deriveFont(16f);
    private final NebulaGlass overlay=NebulaGlass.overlayOnly();
    final BufferedImage panel=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB);
    private final BufferedImage logo=loadLogo();
    private long refreshed;
    private boolean waiting;
    private Rank last;
    private int count=-1;

    private static BufferedImage loadLogo(){
        try(InputStream s=PolinexHud.class.getResourceAsStream("/assets/rankbegger/polinex_logo.png")){
            return s==null?null:ImageIO.read(s);
        }catch(IOException ex){return null;}
    }
    private static String time(long seconds){
        return String.format(Locale.ROOT,"%02d:%02d:%02d",seconds/3600,seconds/60%60,seconds%60);
    }
    private static String number(long value){
        if(value<10000)return Long.toString(value);
        return String.format(Locale.ROOT,"%.2f%s",value>=1000000?value/1e6:value/1e3,value>=1000000?"M":"K");
    }
    private static void text(Graphics2D g,String s,int x,int y,Font font,Color color){
        g.setFont(font);g.setColor(color);g.drawString(s,x,y);
    }
    private static void right(Graphics2D g,String s,int y,Font font,Color color){
        text(g,s,W-15-g.getFontMetrics(font).stringWidth(s),y,font,color);
    }
    private static void cell(Graphics2D g,int x,int y,int w,String name,String value){
        g.setColor(new Color(44,61,97,32));g.fillRoundRect(x,y,w,46,9,9);
        text(g,name,x+9,y+15,SMALL,LABEL);
        Font f=BIG;
        while(f.getSize()>11 && g.getFontMetrics(f).stringWidth(value)>w-18)f=f.deriveFont(f.getSize2D()-1);
        text(g,value,x+9,y+35,f,WHITE);
    }

    // Each three-second sample includes the prior minute, using the existing four-minute send history.
    static int[][] series(BeggerContext c,long now){
        int[][] samples=new int[2][61];
        for(int i=0;i<=60;i++){
            long end=now-(60-i)*3000L;
            int sent=c.messagesSent,minute=0;
            for(long at:c.times){
                if(at>end)sent--;
                else if(at>end-60000)minute++;
            }
            samples[0][i]=end<c.sessionStartTime?0:Math.max(0,sent);
            samples[1][i]=minute;
        }
        return samples;
    }
    private static void chart(Graphics2D g,int y,String caption,int[] values){
        g.setColor(new Color(25,36,60,58));g.fillRoundRect(14,y,368,77,9,9);
        text(g,caption,21,y+13,SMALL,LABEL);
        int max=1;
        for(int v:values)max=Math.max(max,v);
        Path2D line=new Path2D.Double();
        double prev=0;
        for(int i=0;i<=60;i++){
            double x=21+354*i/60d,py=y+65-40d*values[i]/max;
            if(i==0)line.moveTo(x,py);
            else line.curveTo(x-3,prev,x-3,py,x,py);
            prev=py;
        }
        Path2D fill=(Path2D)line.clone();
        fill.lineTo(375,y+72);fill.lineTo(21,y+72);fill.closePath();
        g.setPaint(new GradientPaint(0,y+23,new Color(106,149,239,67),0,y+73,new Color(77,118,206,3)));
        g.fill(fill);
        g.setStroke(new BasicStroke(3.5f));g.setColor(new Color(94,147,255,42));g.draw(line);
        g.setStroke(new BasicStroke(1.2f));g.setColor(BLUE);g.draw(line);
        int cy=(int)Math.round(prev);
        for(int r=7;r>=3;r-=2){g.setColor(new Color(116,166,255,43));g.fillOval(375-r,cy-r,r*2,r*2);}
        g.setColor(WHITE);g.fillOval(373,cy-2,4,4);
    }
    void paint(BeggerContext c,long now,boolean pending){
        long secs=Math.max(0,now-c.sessionStartTime)/1000;
        int[][] sample=series(c,now);
        int level=c.currentRank.ordinal();
        boolean done=c.currentRank==Rank.MVP_PLUS_PLUS;
        String next=done?"Complete":Rank.values()[level+1].getName();
        String status=pending?"Gift pending":done?"Complete":c.failsafeState==FailsafeState.BEGGING?"Running":"Recovery";
        long rate=Math.round(c.messagesSent*3600d/Math.max(1,secs));
        Graphics2D g=panel.createGraphics();
        try{
            g.setComposite(AlphaComposite.Clear);g.fillRect(0,0,W,H);g.setComposite(AlphaComposite.SrcOver);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setPaint(new GradientPaint(0,0,new Color(4,9,20,218),0,H,new Color(9,10,19,207)));
            g.fillRoundRect(0,0,W,H,20,20);
            if(logo!=null)g.drawImage(logo,13,15,28,28,null);
            text(g,"Rank Begger",49,28,TITLE,WHITE);
            text(g,"Polinex v"+RankBegger.VERSION,49,44,BODY,BLUE);
            right(g,time(secs),35,TITLE,DIM);
            text(g,"SESSION INFO",15,70,SECTION,LABEL);
            cell(g,14,81,117,"MESSAGES SENT",number(c.messagesSent));
            cell(g,139,81,117,"MESSAGES / HR",number(rate));
            cell(g,264,81,118,"LAST MINUTE",""+sample[1][60]);
            cell(g,14,134,117,"SINCE PROMOTION",number(c.messagesSinceLastGift));
            cell(g,139,134,117,"GIFTER ACTIVE",c.lastGiftTime>0&&now-c.lastGiftTime<=120000?"Yes":"No");
            cell(g,264,134,118,"STATUS",status);
            text(g,"RANK PROGRESS",15,201,SECTION,LABEL);
            cell(g,14,211,179,"CURRENT RANK",c.currentRank.getName());
            cell(g,202,211,180,"NEXT RANK",next);
            text(g,"MESSAGES / HR",15,277,SMALL,LABEL);right(g,"TOTAL SENT",277,SMALL,LABEL);
            text(g,number(rate),15,294,TITLE,BLUE);right(g,number(c.messagesSent)+" messages",294,TITLE,WHITE);
            chart(g,301,"TOTAL",sample[0]);chart(g,383,"MESSAGES / MIN",sample[1]);
            int y=477;
            for(BeggerContext.Send item:c.recent){
                String s=item.text.replaceAll("§.","").replaceAll("\\s+"," ").trim();
                FontMetrics fm=g.getFontMetrics(BODY);
                if(fm.stringWidth(s)>279){
                    int len=0;
                    while(len<s.length() && fm.stringWidth(s.substring(0,len+1)+"…")<=279)len++;
                    s=s.substring(0,len)+"…";
                }
                g.setColor(item.reply?BLUE:WHITE);g.fillOval(16,y-7,4,4);
                text(g,s,25,y,BODY,WHITE);
                right(g,time(Math.max(0,item.at-c.sessionStartTime)/1000),y,BODY,WHITE);
                y+=20;
            }
            if(c.recent.isEmpty())text(g,"Waiting for first message",15,y,BODY,DIM);
            text(g,c.targetUsername==null?"Player":c.targetUsername,15,576,BODY,DIM);
            right(g,level+" / "+(Rank.values().length-1)+" upgrades",576,BODY,DIM);
            AiSection.draw(g,c,now,pending,592,W,BODY,BLUE);
        }finally{g.dispose();}
    }
    void render(BeggerContext c,RankBeggerModule mod,boolean pending){
        Minecraft mc=Minecraft.getMinecraft();
        int sw=mc.displayWidth,sh=mc.displayHeight;
        if(sw<1||sh<1)return;
        long now=System.currentTimeMillis();
        boolean dirty=now-refreshed>=250||count!=c.messagesSent||pending!=waiting||last!=c.currentRank;
        if(dirty){paint(c,now,pending);refreshed=now;count=c.messagesSent;last=c.currentRank;waiting=pending;}
        int factor=new ScaledResolution(mc).getScaleFactor();
        float scale=Math.min(factor/2f,Math.min(sw/(float)W,sh/(float)H));
        int x=Math.max(0,Math.min((int)(sw-W*scale),(int)Math.round(mod.hudX.getValue()*factor)));
        int y=Math.max(0,Math.min((int)(sh-H*scale),(int)Math.round(mod.hudY.getValue()*factor)));
        overlay.draw(x,y,sw,sh,scale,factor,panel,dirty,0);
    }
}

