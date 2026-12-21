package com.example.begger.ui.menu;

import org.lwjgl.input.Mouse;

/** One geometry contract for painting, track clicks and thumb dragging across all GUI panels. */
public final class GuiScrollbar {
    private float edge, top, view, content, position, grab, hover;
    private boolean dragging;

    public void layout(float edge,float top,float view,float content,float position) {
        this.edge=edge;this.top=top;this.view=Math.max(0,view);this.content=Math.max(0,content);
        this.position=clamp(position);
        if(!visible() || Mouse.isCreated() && !Mouse.isButtonDown(0))dragging=false;
    }
    private boolean visible(){return view>10 && content>view+.5f;}
    private float track(){return Math.max(0,view-6);}
    private float thumb(){return Math.min(track(),Math.max(18,track()*view/Math.max(1,content)));}
    private float span(){return Math.max(0,track()-thumb());}
    private float thumbY(){return top+3+span()*position/Math.max(1,content-view);}
    private float clamp(float value){return Math.max(0,Math.min(Math.max(0,content-view),value));}
    public boolean hit(float x,float y){return visible() && x>=edge-12 && x<edge && y>=top && y<top+view;}
    public boolean press(float x,float y,int button) {
        if(button!=0 || !hit(x,y))return false;
        float start=thumbY();
        grab=y>=start && y<=start+thumb()?y-start:thumb()/2;
        dragging=true;drag(y);return true;
    }
    public float drag(float y) {
        if(dragging)position=span()<=0?0:clamp((y-top-3-grab)/span()*(content-view));
        return position;
    }
    public float position(){return position;}
    public boolean captured(){return dragging;}
    public void release(){dragging=false;}
    public void draw(int mouseX,int mouseY,float delta,float appear) {
        if(!visible())return;
        hover=GuiDraw.approach(hover,dragging || hit(mouseX,mouseY)?1:0,16,delta);
        float center=edge-5.5f,half=2+hover;
        GuiDraw.roundedRect(center-1.5f,top+3,center+1.5f,top+view-3,1.5f,
                GuiDraw.withAlpha(GuiTheme.TEXT,.045f*appear));
        int color=GuiDraw.lerpColor(GuiTheme.TEXT_MUTED,GuiTheme.ACCENT,hover*.8f);
        GuiDraw.roundedRect(center-half,thumbY(),center+half,thumbY()+thumb(),half,
                GuiDraw.withAlpha(color,(.52f+.4f*hover)*appear));
    }
}
