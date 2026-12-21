package com.example.begger.manager;

import com.example.begger.context.BeggerContext;
import com.example.begger.context.FailsafeState;
import com.example.begger.system.Rank;
import com.example.begger.system.impl.RankBeggerModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import java.awt.*;
import java.awt.font.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class TaunahiHud {
    private static final Color PINK=new Color(0xff60b6), GREEN=new Color(0x74ff66),
        YELLOW=new Color(0xffff42), RED=new Color(0xff666b);
    private static final Font TITLE=new Font("Arial",Font.BOLD,24), BODY=new Font("Arial",Font.PLAIN,20);
    private static final FontRenderContext FRC=new FontRenderContext(null,true,true);
    private static final int PAD=13;
    private final NebulaGlass glass=new NebulaGlass(true);
    private BufferedImage layer;
    private long refreshed;
    private boolean lastPending,flat;
    private Rank lastRank;
    private int count=-1;

    private static int width(String text,Font font){
        return (int)Math.ceil(font.getStringBounds(text,FRC).getWidth());
    }
    private static final class Row {
        final String label,value;
        final Color color;
        final Font font;
        Row(String label,String value,Color color,Font font){
            this.label=label;this.value=value;this.color=color;this.font=font;
        }
        int size(){return width(label,font)+width(value,font);}
    }
    private static Row heading(String s){return new Row("",s,PINK,TITLE);}
    private static Row line(String key,String value,Color color){return new Row(key,value,color,BODY);}
    private static String elapsed(long t){
        if(t<60)return t+"s";
        if(t<3600)return (t/60)+"m "+(t%60)+"s";
        return t/3600+"h "+(t/60%60)+"m "+(t%60)+"s";
    }
    private static void wrap(List<Row> rows,String message,int limit){
        String rest=message.trim().replaceAll("\\s+"," ");
        while(!rest.isEmpty()){
            int end=rest.length();
            if(width(rest,BODY)>limit){
                int lo=1,hi=end;
                while(lo<hi){
                    int mid=(lo+hi+1)/2;
                    if(width(rest.substring(0,mid),BODY)<=limit)lo=mid;else hi=mid-1;
                }
                int space=rest.lastIndexOf(' ',lo);
                end=space>0?space:lo;
                if(Character.isHighSurrogate(rest.charAt(end-1)) && end>1)end--;
            }
            rows.add(line("",rest.substring(0,end),Color.WHITE));
            rest=rest.substring(end).trim();
        }
    }
    BufferedImage paint(BeggerContext c,long now,boolean pending,boolean fallback){
        boolean active=c.lastGiftTime>0 && now-c.lastGiftTime<=120000;
        boolean done=c.currentRank==Rank.MVP_PLUS_PLUS;
        String next=done?"Complete":Rank.values()[c.currentRank.ordinal()+1].getName();
        String status=pending?"Checking gift":done?"Goal reached":
            c.failsafeState==FailsafeState.BEGGING?"Requesting "+next:"Finding lobby";
        List<Row> rows=new ArrayList<>();
        rows.add(heading("Rank Begger ("+elapsed(Math.max(0,now-c.sessionStartTime)/1000)+")"));
        rows.add(line("",status,Color.WHITE));
        rows.add(line("Messages sent: ",String.format(Locale.US,"%,d",c.messagesSent),YELLOW));
        rows.add(line("Gifter active: ",active?"Yes":"No",active?GREEN:RED));
        rows.add(null);
        rows.add(heading("Rank info"));
        rows.add(line("Player: ",c.targetUsername==null?"Waiting":c.targetUsername,YELLOW));
        rows.add(line("Current rank: ",c.currentRank.getName(),YELLOW));
        rows.add(line("Next rank: ",next,done?GREEN:YELLOW));
        int inner=366;
        for(Row row:rows)if(row!=null)inner=Math.max(inner,row.size());
        com.example.begger.local.LocalModel.Hud info=com.example.begger.local.LocalModel.hud(c,now,pending);
        rows.add(null);rows.add(heading("Local AI"));
        rows.add(line("Status: ",info.phase,YELLOW));
        wrap(rows,info.detail,inner);
        rows.add(heading(info.label));
        wrap(rows,info.message,inner);
        int w=inner+2*PAD,h=24;
        for(Row r:rows)h+=r==null?24:r.font==TITLE?25:21;
        if(layer==null||layer.getWidth()!=w||layer.getHeight()!=h)
            layer=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=layer.createGraphics();
        try{
            g.setComposite(AlphaComposite.Clear);g.fillRect(0,0,w,h);
            g.setComposite(AlphaComposite.SrcOver);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            if(fallback){g.setColor(new Color(32,44,65,171));g.fillRoundRect(0,0,w,h,40,40);}
            Color clear=new Color(255,96,182,0);
            g.setPaint(new LinearGradientPaint(0,0,w,0,new float[]{0,.25f,.75f,1},new Color[]{clear,PINK,PINK,clear}));
            g.fillRect(0,0,w,4);g.fillRect(0,h-4,w,4);
            int y=12;
            for(Row r:rows){
                if(r==null){
                    g.setColor(new Color(40,54,76,80));g.fillRect(PAD,y+12,inner,1);y+=24;continue;
                }
                y+=r.font==TITLE?25:21;
                g.setFont(r.font);g.setColor(Color.WHITE);
                g.drawString(r.label,PAD,y-5);
                g.setColor(r.color);g.drawString(r.value,PAD+width(r.label,r.font),y-5);
            }
        }finally{g.dispose();}
        return layer;
    }
    void render(BeggerContext c,RankBeggerModule mod,boolean pending){
        Minecraft mc=Minecraft.getMinecraft();
        int w=mc.displayWidth,h=mc.displayHeight;
        if(w<1||h<1)return;
        long now=System.currentTimeMillis();
        boolean dirty=layer==null||now-refreshed>=250||lastRank!=c.currentRank||lastPending!=pending||
            count!=c.messagesSent||flat!=glass.fallback();
        if(dirty){
            flat=glass.fallback();paint(c,now,pending,flat);
            refreshed=now;lastRank=c.currentRank;lastPending=pending;count=c.messagesSent;
        }
        int factor=new ScaledResolution(mc).getScaleFactor();
        float scale=Math.min(factor/2f,Math.min(w/(float)layer.getWidth(),h/(float)layer.getHeight()));
        int x=Math.max(0,Math.min((int)(w-layer.getWidth()*scale),(int)Math.round(mod.hudX.getValue()*factor)));
        int y=Math.max(0,Math.min((int)(h-layer.getHeight()*scale),(int)Math.round(mod.hudY.getValue()*factor)));
        glass.draw(x,y,w,h,scale,factor,layer,dirty,0);
    }
}
