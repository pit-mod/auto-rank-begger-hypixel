package com.example.begger.manager;

import com.example.begger.RankBegger;
import com.example.begger.context.BeggerContext;
import com.example.begger.context.FailsafeState;
import com.example.begger.system.Rank;
import com.example.begger.system.impl.RankBeggerModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.Locale;

final class PolarHud {
    private static final int W=376,H=303+AiSection.HEIGHT,GAP=10;
    private static final Color WHITE=new Color(0xe0e1e4),GREY=new Color(0x9b9da1),
        BLUE=new Color(0x408df9),GREEN=new Color(0x50c459),ORANGE=new Color(0xff9d20),
        RULE=new Color(255,255,255,20);
    private static final Font TITLE=new Font("Arial",Font.BOLD,15),LABEL=new Font("Arial",Font.BOLD,11),
        BODY=new Font("Arial",Font.PLAIN,12),MONO=new Font("Consolas",Font.PLAIN,14),
        VALUE=new Font("Consolas",Font.BOLD,17),BIG=new Font("Consolas",Font.BOLD,32);
    private final NebulaGlass main=new NebulaGlass(true),details=new NebulaGlass(true);
    final BufferedImage panel=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB);
    BufferedImage history;
    private long refreshed;
    private int count=-1;
    private Rank rank;
    private boolean waiting;

    private static Graphics2D start(BufferedImage canvas,boolean fallback){
        Graphics2D g=canvas.createGraphics();
        int h=canvas.getHeight();
        g.setComposite(AlphaComposite.Clear);g.fillRect(0,0,W,h);
        g.setComposite(AlphaComposite.SrcOver);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        RoundRectangle2D card=new RoundRectangle2D.Float(.5f,.5f,W-1,h-1,36,36);
        g.setPaint(new GradientPaint(0,0,new Color(13,17,23,fallback?239:222),W,h,new Color(12,13,16,233)));
        g.fill(card);
        g.setColor(new Color(65,132,221,112));g.draw(card);
        return g;
    }
    private static void label(Graphics2D g,String s,int x,int y,Font f,Color color){
        g.setFont(f);g.setColor(color);g.drawString(s,x,y);
    }
    private static void right(Graphics2D g,String s,int x,int y,Font f,Color col){
        label(g,s,x-g.getFontMetrics(f).stringWidth(s),y,f,col);
    }
    private static String clock(long seconds){
        return String.format(Locale.ROOT,"%02d:%02d:%02d",seconds/3600,seconds/60%60,seconds%60);
    }
    private static String compact(long n){
        if(n<10000)return Long.toString(n);
        return String.format(Locale.ROOT,"%.1f%s",n>=1000000?n/1e6:n/1e3,n>=1000000?"M":"k");
    }
    private static void divider(Graphics2D g,int y){g.setColor(RULE);g.fillRect(1,y,W-2,1);}

    // One point every three seconds, smoothed over the trailing minute.
    private static void graph(Graphics2D g,BeggerContext c,long now){
        double[] points=new double[61];
        double peak=1;
        for(long time:c.times){
            double age=(now-time)/1000d;
            for(int i=0;i<points.length;i++){
                double dt=age-(60-i)*3;
                if(dt>=0 && dt<60)points[i]+=Math.sin(Math.PI*dt/60);
            }
        }
        for(double v:points)peak=Math.max(v,peak);
        Path2D line=new Path2D.Double();
        double last=171-39*points[0]/peak;
        line.moveTo(16,last);
        for(int i=1;i<=60;i++){
            double x=16+i*344d/60, y=171-39*points[i]/peak;
            double before=171-39*points[Math.max(0,i-2)]/peak;
            double after=171-39*points[Math.min(60,i+1)]/peak;
            line.curveTo(x-3.82,last+(y-before)/6,x-1.91,y-(after-last)/6,x,y);last=y;
        }
        Path2D fill=(Path2D)line.clone();fill.lineTo(360,172);fill.lineTo(16,172);fill.closePath();
        g.setPaint(new GradientPaint(0,128,new Color(59,139,255,69),0,172,new Color(59,139,255,30)));
        g.fill(fill);g.setColor(BLUE);g.setStroke(new BasicStroke(1.6f));g.draw(line);
        g.fill(new Ellipse2D.Double(357.5,last-2.5,5,5));
    }
    void paint(BeggerContext c,long now,boolean pending){
        long secs=Math.max(0,now-c.sessionStartTime)/1000;
        int n=c.currentRank.ordinal(),max=Rank.values().length-1;
        String next=n==max?"Done":Rank.values()[n+1].getName();
        int minute=0,three=0;
        for(long at:c.times){
            if(now-at<60000)minute++;
            if(now-at<180000)three++;
        }
        Graphics2D g=start(panel,main.fallback());
        try{
            String state=pending?"Gift pending":n==max?"Complete":c.failsafeState==FailsafeState.BEGGING?"Running":"Recovery";
            Color status=pending||c.failsafeState!=FailsafeState.BEGGING?ORANGE:GREEN;
            label(g,"Rank Begger",15,23,TITLE,WHITE);
            label(g,(c.targetUsername==null?"Player":c.targetUsername)+"  ·  "+c.currentRank.getName(),15,37,BODY,GREY);
            int badge=g.getFontMetrics(LABEL).stringWidth(state)+29;
            g.setColor(new Color(status.getRed(),status.getGreen(),status.getBlue(),34));
            g.fillRoundRect(360-badge,15,badge,19,19,19);
            g.setColor(status);g.fillOval(368-badge,22,6,6);
            right(g,state,351,29,LABEL,status);
            divider(g,49);
            label(g,"MESSAGES / HOUR",15,70,LABEL,GREY);
            right(g,"TOTAL",360,70,LABEL,GREY);
            String rate=compact(Math.round(c.messagesSent*3600d/Math.max(1,secs)));
            label(g,rate,15,99,BIG,WHITE);
            right(g,compact(c.messagesSent),360,99,VALUE,BLUE);
            int tx=23+g.getFontMetrics(BIG).stringWidth(rate);
            if(secs>=180 && three>0){
                double delta=(minute*3d/three-1)*100;
                label(g,String.format(Locale.ROOT,"%+.1f%% vs 3m avg",delta),tx,100,MONO.deriveFont(12f),delta<0?ORANGE:GREEN);
            }else label(g,"Last 3 min",tx,100,MONO.deriveFont(12f),GREY);
            graph(g,c,now);
            divider(g,179);
            g.setColor(RULE);g.fillRect(125,180,1,44);g.fillRect(250,180,1,44);
            label(g,"PER MIN",15,196,LABEL,GREY);label(g,"CURRENT",141,196,LABEL,GREY);label(g,"NEXT",265,196,LABEL,GREY);
            label(g,""+minute,15,215,VALUE,WHITE);label(g,c.currentRank.getName(),141,215,VALUE,BLUE);label(g,next,265,215,VALUE,WHITE);
            divider(g,224);
            label(g,"Rank Progress",15,244,BODY,GREY);right(g,n+"/"+max,360,244,MONO,WHITE);
            g.setColor(new Color(255,255,255,28));g.fillRoundRect(15,252,345,5,5,5);
            g.setColor(BLUE);g.fillRoundRect(15,252,345*n/max,5,5,5);
            divider(g,268);
            label(g,"Polar v"+RankBegger.VERSION,15,290,MONO,GREY);
            right(g,clock(secs),360,290,MONO,GREY);
            g.setColor(GREY);g.setStroke(new BasicStroke(1.2f));g.drawOval(279,280,9,9);
            g.drawLine(283,283,283,286);g.drawLine(282,278,285,278);
            AiSection.draw(g,c,now,pending,303,W,BODY,BLUE);
        }finally{g.dispose();}
        if(c.recent.isEmpty()){history=null;return;}
        int h=98+c.recent.size()*23;
        if(history==null||history.getHeight()!=h)history=new BufferedImage(W,h,BufferedImage.TYPE_INT_ARGB);
        g=start(history,details.fallback());
        try{
            label(g,"SESSION ACTIVITY",15,21,LABEL,GREY);
            label(g,"TYPE",15,39,LABEL,GREY);label(g,"MESSAGE",79,39,LABEL,GREY);right(g,"TIME",360,39,LABEL,GREY);
            divider(g,47);
            int y=63;
            for(BeggerContext.Send send:c.recent){
                Color color=send.reply?ORANGE:BLUE;
                label(g,send.reply?"Reply":"Request",15,y,BODY,color);
                String s=send.text.replaceAll("§.","").replaceAll("\\s+"," ").trim();
                FontMetrics fm=g.getFontMetrics(BODY);
                if(fm.stringWidth(s)>198){
                    while(!s.isEmpty()&&fm.stringWidth(s+"…")>198)s=s.substring(0,s.length()-1);
                    s+="…";
                }
                label(g,s,79,y,BODY,WHITE);
                right(g,clock(Math.max(0,send.at-c.sessionStartTime)/1000),360,y,MONO.deriveFont(12f),GREY);
                divider(g,y+7);y+=23;
            }
            label(g,"Since last promotion",15,h-17,BODY,WHITE);
            right(g,compact(c.messagesSinceLastGift),360,h-17,VALUE,ORANGE);
        }finally{g.dispose();}
    }
    void render(BeggerContext c,RankBeggerModule mod,boolean pending){
        Minecraft mc=Minecraft.getMinecraft();
        int sw=mc.displayWidth,sh=mc.displayHeight;
        if(sw<1||sh<1)return;
        long now=System.currentTimeMillis();
        boolean dirty=now-refreshed>=250||c.messagesSent!=count||c.currentRank!=rank||pending!=waiting;
        if(dirty){
            paint(c,now,pending);refreshed=now;count=c.messagesSent;rank=c.currentRank;waiting=pending;
        }
        int factor=new ScaledResolution(mc).getScaleFactor();
        int h=H+(history==null?0:GAP+history.getHeight());
        float scale=Math.min(factor/2f,Math.min(sw/(float)W,sh/(float)h));
        int x=Math.max(0,Math.min((int)(sw-W*scale),(int)Math.round(mod.hudX.getValue()*factor)));
        int y=Math.max(0,Math.min((int)(sh-h*scale),(int)Math.round(mod.hudY.getValue()*factor)));
        main.draw(x,y,sw,sh,scale,factor,panel,dirty,0);
        if(history!=null)details.draw(x,y+(int)((H+GAP)*scale),sw,sh,scale,factor,history,dirty,0);
    }
}

