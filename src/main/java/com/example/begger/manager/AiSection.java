package com.example.begger.manager;

import com.example.begger.context.BeggerContext;
import com.example.begger.local.LocalModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/** Painted into the design's own texture, using the same scale, blur and position. */
final class AiSection {
    static final int HEIGHT=150;

    static List<String> wrap(FontMetrics font,String message,int width){
        List<String> result=new ArrayList<>();
        String rest=message.trim().replaceAll("\\s+"," ");
        while(!rest.isEmpty()){
            int end=rest.length();
            while(end>1&&font.stringWidth(rest.substring(0,end))>width)end--;
            if(end<rest.length()){
                int space=rest.lastIndexOf(' ',end);
                if(space>end*2/3)end=space;
                if(end>1&&Character.isHighSurrogate(rest.charAt(end-1)))end--;
            }
            result.add(rest.substring(0,end));rest=rest.substring(end).trim();
        }
        return result;
    }
    static void draw(Graphics2D g,BeggerContext c,long now,boolean pending,int top,int width,Font font,Color accent){
        LocalModel.Hud info=LocalModel.hud(c,now,pending);
        int pad=15,inner=width-2*pad;
        g.setColor(new Color(255,255,255,44));g.fillRect(pad,top,inner,1);
        g.setFont(font.deriveFont(Font.BOLD,15f));g.setColor(accent);
        g.drawString("Local AI",pad,top+22);
        g.drawString(info.phase,width-pad-g.getFontMetrics().stringWidth(info.phase),top+22);
        g.setColor(new Color(218,227,242));g.setFont(font.deriveFont(Font.PLAIN,14f));
        List<String> details=wrap(g.getFontMetrics(),info.detail,inner);
        for(int i=0;i<Math.min(2,details.size());i++)g.drawString(details.get(i),pad,top+42+i*16);
        int y=top+(details.size()>1?78:64);
        g.setColor(accent);g.setFont(font.deriveFont(Font.BOLD,13f));g.drawString(info.label,pad,y);
        g.setColor(Color.WHITE);
        for(int size=16;size>=8;size--){
            g.setFont(font.deriveFont(Font.PLAIN,(float)size));
            List<String> lines=wrap(g.getFontMetrics(),info.message,inner);
            if(y+lines.size()*(size+2)>top+HEIGHT-10&&size>8)continue;
            for(String line:lines){y+=size+2;g.drawString(line,pad,y);}
            break;
        }
    }
}