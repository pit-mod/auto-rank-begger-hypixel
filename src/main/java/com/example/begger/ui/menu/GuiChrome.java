package com.example.begger.ui.menu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.Display;
import java.util.Locale;
import java.util.EnumMap;

/** Stable shared capsule; a captured gesture previews a destination until pointer release. */
public final class GuiChrome {
    public enum Tab {
        MODULES("Modules"), AI("Local AI");
        public final String label;
        Tab(String label) { this.label=label; }
    }
    public static final int TOPBAR_Y=10, TOPBAR_H=40, TOPBAR_W=156, SEARCH_W=170, SEARCH_H=22, SEARCH_GROW=26, SEARCH_TEXT=22;
    private static final Tab[] TABS=Tab.values();
    private static final EnumMap<Tab,String> QUERIES=new EnumMap<>(Tab.class);
    private static final PhysicsSpring LENS=new PhysicsSpring(0,650,32), TAIL=new PhysicsSpring(0,220,22), HOLD=new PhysicsSpring(0,720,32), VERTICAL=new PhysicsSpring(0,650,32);
    private static boolean crossNav;
    private static GuiChrome lensOwner;
    private final Tab active;
    private final String placeholder;
    private final NavigationGesture gesture;

    private final TextInputHelper searchEditor=new TextInputHelper();
    private String query="",queryLower="";
    private boolean typing, focusNav, subpage, selectingSearch;
    private int focusIndex,actionPress=-1;
    private float navX,navY,navW,navH,segmentW,grabOffset,dragTarget,verticalTarget;
    private int dragOriginY,lastPointerY;
    private float lensX,lensY,lensWidth,lensHeight;
    private int searchFieldX,searchFieldY,searchWidth,searchRestWidth,gearX,gearY;
    private float searchHover,searchFocus,actionHover,clearHover,searchGrow,queryPhase;
    private int displayedCount=-1;
    private int resultCount=-1;
    private final float[] tabHover=new float[TABS.length];
    private int actionX,actionY,actionW,actionH;
    private boolean actionShown;
    private long lastFrameNanos=System.nanoTime();
    private float contentIntro;
    public GuiChrome(Tab active,String placeholder) {
        this.active=active;this.placeholder=placeholder;focusIndex=active.ordinal();
        gesture=new NavigationGesture(active.ordinal());
        if(!crossNav) {LENS.snapTo(active.ordinal());TAIL.snapTo(active.ordinal());HOLD.snapTo(0);VERTICAL.snapTo(0);}
        lensOwner=this;
        setQuery(QUERIES.getOrDefault(active,""));
    }
    public float delta() {
        long now=System.nanoTime();float dt=Math.max(0,Math.min(.1f,(now-lastFrameNanos)/1_000_000_000f));lastFrameNanos=now;
        contentIntro=MenuStyle.animationsOn()?Math.min(1,contentIntro+dt*4*MenuStyle.animationSpeed()):1;
        
        return dt;
    }
    public float contentIntro(){return contentIntro;}
    public void resetIntro(){lensOwner=this;contentIntro=crossNav?1:0;cancelGesture();}
    public boolean consumeCrossNav(){boolean value=crossNav;crossNav=false;return value;}
    public void resetClock(){lastFrameNanos=System.nanoTime();cancelGesture();}
    public String getQuery(){return query;}
    public void setQuery(String value){applyQuery(value);searchEditor.setText(query);}
    private void applyQuery(String value){query=value==null?"":value;queryLower=query.trim().toLowerCase(Locale.ROOT);if(!subpage)QUERIES.put(active,query);}
    public void setSubpage(){subpage=true;setQuery("");}
    public boolean isTyping(){return typing;}
    public void stopTyping(){selectingSearch=false;typing=false;searchEditor.endMouseSelection();}
    public boolean matches(String text){return queryLower.isEmpty()||text!=null&&text.toLowerCase(Locale.ROOT).contains(queryLower);}
    public GuiIntro.Style introStyle(){return GuiIntro.forTab(active);}
    public boolean captured(){return gesture.captured();}
    public boolean ownsPointer(){return gesture.captured() || actionPress>=0 || selectingSearch;}
    public void cancelGesture(){gesture.cancel();actionPress=-1;selectingSearch=false;if(this==lensOwner&&!crossNav){HOLD.setTarget(0);VERTICAL.setTarget(0);LENS.setTarget(active.ordinal());TAIL.setTarget(active.ordinal());}}
    public static int contentTop(){return Math.max(com.example.begger.ui.menu.ScreenScale.get().getScaledWidth()>=600?TOPBAR_Y+TOPBAR_H+10:84,Math.min(GuiTheme.PANEL_TOP,com.example.begger.ui.menu.ScreenScale.height()-164));}
    private void layout() {
        int width=com.example.begger.ui.menu.ScreenScale.get().getScaledWidth();
        navH=TOPBAR_H;navW=Math.min(width-16f,TOPBAR_W);
        navX=(width-navW)/2f;navY=TOPBAR_Y;segmentW=navW/TABS.length;
        boolean wide=width>=600;
        int left=Math.round(navX+navW+8);
        int limit=wide?width-left-12:Math.max(70,width-104);
        searchRestWidth=Math.min(SEARCH_W,limit);
        int expanded=Math.min(SEARCH_W+SEARCH_GROW,limit);
        searchWidth=searchRestWidth+Math.round((expanded-searchRestWidth)*GuiAnim.smoothstep(searchGrow));
        searchFieldX=wide?left:(width-searchWidth)/2;
        searchFieldY=wide?Math.round(navY+(navH-SEARCH_H)/2):(int)(navY+navH+8);
        gearX=width-34;gearY=searchFieldY;
    }
    private int segment(int x,int y){return inside(x,y,navX,navY,navW,navH)?Math.min(TABS.length-1,(int)((x-navX)/segmentW)):-1;}
    private void dragTo(int x) {
        dragTo(x,lastPointerY);
    }
    private static float rubberBand(float distance,float limit) {
        return distance*.55f*limit/(limit+Math.abs(distance)*.55f);
    }
    private void dragTo(int x,int y) {
        lastPointerY=y;
        float pointer=(x-navX)/segmentW-.5f-grabOffset;
        // The destination clamps; the glass itself can stretch and travel beyond the track.
        dragTarget=pointer<0?rubberBand(pointer,.055f):pointer>TABS.length-1?TABS.length-1+rubberBand(pointer-(TABS.length-1),.055f):pointer;
        verticalTarget=rubberBand((y-dragOriginY)*.16f,2f);
        gesture.move(Math.round(Math.max(0,Math.min(TABS.length-1,dragTarget))));
    }
    private static void navLabel(String label,float cx,float y,float scale,int color) {
        FontRenderer font=GuiDraw.font();
        net.minecraft.client.renderer.GlStateManager.pushMatrix();
        net.minecraft.client.renderer.GlStateManager.translate(cx-GuiDraw.textWidthScaled(label,1f)*scale/2,y,0);
        net.minecraft.client.renderer.GlStateManager.scale(scale,scale,1);
        font.drawString(label,0,0,color,false);
        net.minecraft.client.renderer.GlStateManager.popMatrix();
    }
    // Advance before layout so capture, drawing and pointer input share one geometry.
    private static float searchPhase(float phase,boolean active,float dt,float seconds){
        if(!MenuStyle.navigationAnimations() || MenuStyle.reducedNavigation())return active?1f:0f;
        float step=Math.max(0,dt)*MenuStyle.animationSpeed()/seconds;
        return GuiAnim.clamp01(phase+(active?step:-step));
    }

    public void drawTopBar(int mouseX,int mouseY,float dt,float appear) {
        boolean expanded=typing||!query.isEmpty();
        searchGrow=searchPhase(searchGrow,expanded,dt,expanded ? .18f : .15f);
        queryPhase=searchPhase(queryPhase,!query.isEmpty(),dt,.115f);
        layout();
        if(gesture.captured()) {
            if(Display.isCreated() && !Display.isActive()) cancelGesture();
            else dragTo(mouseX,mouseY);
        }
        int candidate=gesture.captured()?gesture.candidate():active.ordinal();
        float target=gesture.captured()?dragTarget:active.ordinal();
        LENS.setTarget(target);TAIL.setTarget(target);HOLD.setTarget(gesture.captured()?1:0);VERTICAL.setTarget(gesture.captured()?verticalTarget:0);
        stepLens(LENS,dt,gesture.captured()?1000:650,gesture.captured()?48:32);
        stepLens(TAIL,dt,220,22);stepLens(HOLD,dt,gesture.captured()?720:440,gesture.captured()?32:28);stepLens(VERTICAL,dt,650,32);
        float response=Math.max(-.12f,Math.min(1.08f,HOLD.getCurrentValue()))*GuiMotion.pressStrength();
        float held=GuiAnim.clamp01(response);
        float lag=Math.max(-segmentW*.18f,Math.min(segmentW*.18f,(LENS.getCurrentValue()-TAIL.getCurrentValue())*segmentW))*GuiMotion.pressStrength();
        String quality=MenuStyle.navigationQuality();
        boolean opticalGlass="Balanced".equals(quality) || "High".equals(quality);
        // One screen copy serves both the track and the search capsule: it is taken before
        // either is painted, so each refracts the world behind it. (It used to be copied once
        // for the track and again for the search field.)
        if(opticalGlass){
            float cx0=Math.min(navX-segmentW,searchFieldX-6),cy0=Math.max(0,Math.min(navY-navH,searchFieldY-6));
            float cx1=Math.max(navX+navW+segmentW,searchFieldX+searchWidth+6),cy1=Math.max(navY+navH*2,searchFieldY+SEARCH_H+6);
            NavigationLens.capture(cx0,cy0,cx1-cx0,cy1-cy0);
        }
        GuiDraw.shadow(navX,navY,navX+navW,navY+navH,navH/2,5,(int)(55*appear));
        if(!opticalGlass || !NavigationLens.drawBackdrop(navX,navY,navW,navH,appear,GuiTheme.GLASS_BODY))
            GuiDraw.glass(navX,navY,navX+navW,navY+navH,navH/2,GuiTheme.GLASS_BODY,GuiTheme.GLASS_BORDER,.7f,appear);
        // Drawn now, while the shared copy above is still the live capture.
        drawSearchField(mouseX,mouseY,dt,appear);
        // Tabs take their emphasis from how close the lens is, so the highlight flows from tab
        // to tab with the glass instead of switching when it arrives.
        float lensPos=LENS.getCurrentValue();
        int hoveredTab=gesture.captured()?-1:segment(mouseX,mouseY);
        for(int i=0;i<TABS.length;i++) {
            float cx=navX+(i+.5f)*segmentW;
            float near=1f-GuiAnim.clamp01(Math.abs(lensPos-i));
            near=GuiAnim.smoothstep(near);
            tabHover[i]=GuiDraw.approach(tabHover[i],hoveredTab==i?1:0,16,dt);
            float lift=-1.3f*tabHover[i]*(1f-near);
            if(near>0.01f)
                GuiDraw.radialGradient(cx,navY+15,segmentW*.42f,GuiDraw.withAlpha(GuiDraw.alpha(GuiTheme.ACCENT,0x3A),near*appear*(1f-held*.5f)),0x00000000);
            int rest=GuiDraw.lerpColor(GuiTheme.TEXT_MUTED,GuiTheme.TEXT,0.35f+0.65f*tabHover[i]);
            int color=GuiDraw.lerpColor(rest,GuiDraw.lerpColor(GuiTheme.ACCENT,GuiTheme.accentBright(),.25f),near*(1f-held*.35f));
            NavigationIcons.draw(i==1?2:0,cx,navY+13.5f+lift,14f*(1f+.1f*near+.04f*tabHover[i]),GuiDraw.withAlpha(color,appear));
            String label=TABS[i].label;
            if(segmentW<43 && i==0)label="Mods";
            navLabel(label,cx,navY+navH-12+lift,.8f,GuiDraw.withAlpha(color,appear));
        }
        // At rest the lens is a clean pill inset in its segment; held, it swells into a droplet
        // that rises out of the bar, and it stretches along the direction of travel.
        float lensW=segmentW-8+response*segmentW*.16f+Math.abs(lag)*.45f;
        float lensH=navH-6+response*12-Math.abs(lag)*.05f;
        float lensCenter=navX+(LENS.getCurrentValue()+.5f)*segmentW-lag*.20f;
        float lx=Math.max(navX-7,Math.min(navX+navW+7-lensW,lensCenter-lensW/2));
        float ly=navY+(navH-lensH)/2+VERTICAL.getCurrentValue()*GuiMotion.pressStrength()-held*.4f;
        ly=Math.max(navY-8,Math.min(navY+navH+8-lensH,ly));
        lensX=lx;lensY=ly;lensWidth=lensW;lensHeight=lensH;
        // The lens needs the labels beneath it, so it takes its own copy - but only of the area
        // around the lens (plus a margin for refraction and the droplet), not the whole bar.
        if(opticalGlass) {
            // Include refraction, dispersion and the outer blur taps, even during a drag.
            float pad="High".equals(quality)?lensH:(float)Math.ceil(lensH*.5f*(.415f+.60f*held)+2f);
            NavigationLens.capture(1,lx-pad,Math.max(0,ly-pad),lensW+pad*2,lensH+pad*2);
        }
        GuiDraw.shadow(lx,ly+held*2f,lx+lensW,ly+lensH+held*2f,lensH/2,Math.round(3+held*7),(int)((26+held*50)*appear));
        if(!opticalGlass || !NavigationLens.draw(lx,ly,lensW,lensH,1f+held*.14f,held,appear)) {
            // Low-end fallback leaves labels legible while retaining the same spring geometry.
            GuiDraw.roundedRectGradientV(lx,ly,lx+lensW,ly+lensH,lensH/2,
                    GuiDraw.withAlpha(0x30FFFFFF,appear),GuiDraw.withAlpha(0x14FFFFFF,appear));
            GuiDraw.outline(lx,ly,lx+lensW,ly+lensH,lensH/2,GuiDraw.withAlpha(0x50FFFFFF,appear*(.7f+.3f*held)));
        }
        if(focusNav)GuiDraw.line(navX+focusIndex*segmentW+12,navY+navH-3,navX+(focusIndex+1)*segmentW-12,navY+navH-3,1,GuiDraw.withAlpha(GuiTheme.ACCENT,appear));

    }
    private static void stepLens(PhysicsSpring spring,float dt,float tension,float friction) {
        if(!MenuStyle.navigationAnimations()){spring.snapTo(spring.getTargetValue());return;}
        spring.setTension(tension);spring.setFriction(MenuStyle.reducedNavigation()?2*(float)Math.sqrt(tension):friction);
        spring.update(Math.max(0,Math.min(.1f,dt))*MenuStyle.animationSpeed());
    }
    /** Shared key surface for module shortcuts and the search hint. */
    static void keycap(String label,float x,float y,float w,float h,float scale,float lit,int tint,int ink,boolean clash,float alpha){
        int top=GuiDraw.alpha(tint,(int)(clash?0x38:0x16+0x10*lit));
        int bottom=GuiDraw.alpha(tint,(int)(clash?0x1C:0x08+0x08*lit));
        GuiDraw.roundedRectGradientV(x,y,x+w,y+h,3f,GuiDraw.withAlpha(top,alpha),GuiDraw.withAlpha(bottom,alpha));
        GuiDraw.outline(x,y,x+w,y+h,3f,GuiDraw.withAlpha(GuiDraw.alpha(tint,(int)(clash?0xA8:0x26+0x26*lit)),alpha));
        GuiDraw.textScaled(label,x+(w-GuiDraw.textWidthScaled(label,scale))*.5f,y+(h-7f*scale)*.5f,
                scale,GuiDraw.withAlpha(ink,alpha),false);
    }

    private void drawSearchField(int mouseX,int mouseY,float dt,float appear) {
        boolean hovered=inside(mouseX,mouseY,searchFieldX,searchFieldY,searchWidth,SEARCH_H);
        searchHover=GuiMotion.approach(searchHover,hovered?1:0,22,dt);
        searchFocus=GuiMotion.approach(searchFocus,typing?1:0,24,dt);
        float sx=searchFieldX,sy=searchFieldY,sw=searchWidth,sh=SEARCH_H,r=sh/2f;
        if(searchFocus>.01f)
            GuiDraw.outline(sx-1,sy-1,sx+sw+1,sy+sh+1,r+1,GuiDraw.withAlpha(GuiDraw.alpha(GuiTheme.ACCENT,0x32),searchFocus*appear));
        GuiDraw.shadow(sx,sy+1,sx+sw,sy+sh+1,r,4,(int)(50*appear));
        boolean glass="Balanced".equals(MenuStyle.navigationQuality()) || "High".equals(MenuStyle.navigationQuality());
        if(!glass || !NavigationLens.drawBackdrop(sx,sy,sw,sh,appear,GuiTheme.GLASS_BODY)){
            int body=GuiDraw.lerpColor(GuiTheme.GLASS_BODY,GuiTheme.CHIP_BG_HOVER,Math.max(searchHover*.45f,searchFocus*.6f));
            GuiDraw.glass(sx,sy,sx+sw,sy+sh,r,body,GuiTheme.GLASS_BORDER,1f,appear);
            GuiDraw.roundedRectGradientV(sx+1,sy+1,sx+sw-1,sy+sh*.55f,r-1,GuiDraw.withAlpha(0x14FFFFFF,appear),0x00FFFFFF);
        }
        // Edge: neutral at rest, warming to the accent as it gains focus.
        int edge=GuiDraw.lerpColor(GuiDraw.lerpColor(0x26FFFFFF,0x40FFFFFF,searchHover),GuiDraw.alpha(GuiTheme.ACCENT,0xC0),searchFocus);
        GuiDraw.outline(sx,sy,sx+sw,sy+sh,r,GuiDraw.withAlpha(edge,appear));
        if(searchHover>.01f && searchFocus<.99f)
            GuiDraw.roundedRect(sx+1,sy+1,sx+sw-1,sy+sh-1,r-1,GuiDraw.withAlpha(0x0AFFFFFF,searchHover*(1f-searchFocus)*appear));

        // Search glyph in a small well that lights with focus.
        float icx=sx+11.5f,icy=sy+sh/2f;
        if(searchFocus>.01f)GuiDraw.circle(icx,icy,7.5f,GuiDraw.withAlpha(GuiDraw.alpha(GuiTheme.ACCENT,0x26),searchFocus*appear));
        GuiIcons.draw(GuiIcons.SEARCH,icx,icy,10.5f,
                GuiDraw.withAlpha(GuiDraw.lerpColor(GuiDraw.lerpColor(GuiTheme.TEXT_MUTED,GuiTheme.TEXT_DIM,searchHover),GuiTheme.ACCENT,searchFocus),appear));

        // Reserve the entire trailing control width before painting text, even during a fade.
        float clearShown=GuiAnim.smoothstep(queryPhase);
        float right=sx+sw-7f;
        if(!query.isEmpty())displayedCount=resultCount;
        if(!query.isEmpty() || queryPhase>0){
            right-=14f;
            if(displayedCount>=0 && sw>=106){
                String count=Integer.toString(displayedCount);
                float cs=.66f,cw=Math.max(17,GuiDraw.textWidthScaled(count,cs)+8);
                float cx=right-cw,cy=sy+(sh-11f)*.5f;
                int tint=displayedCount==0?GuiTheme.DANGER:GuiTheme.ACCENT;
                float opacity=clearShown*appear;
                if(opacity>.005f){
                    GuiDraw.roundedRect(cx,cy,cx+cw,cy+11f,5.5f,GuiDraw.withAlpha(GuiDraw.alpha(tint,0x26),opacity));
                    GuiDraw.textScaled(count,cx+(cw-GuiDraw.textWidthScaled(count,cs))*.5f,cy+(11-7*cs)*.5f,cs,
                            GuiDraw.withAlpha(GuiDraw.lerpColor(tint,0xFFFFFFFF,.42f),opacity),false);
                }
                right=cx-4;
            }
        }else if(searchRestWidth>=120){
            float hint=1f-GuiAnim.smoothstep(GuiAnim.clamp01(searchGrow*2.2f));
            if(hint>.005f){
                float scale=.6f,h=10f,ky=sy+(sh-h)*.5f;
                float ctrlW=Math.max(h,(float)Math.ceil(GuiDraw.textWidthScaled("Ctrl",scale)+6));
                float fW=Math.max(h,(float)Math.ceil(GuiDraw.textWidthScaled("F",scale)+6));
                int ink=GuiDraw.lerpColor(GuiTheme.TEXT_MUTED,GuiTheme.TEXT,searchHover*.65f);
                keycap("F",right-fW,ky,fW,h,scale,searchHover,0xFFFFFFFF,ink,false,hint*appear);
                right-=fW+2.5f+ctrlW;
                keycap("Ctrl",right,ky,ctrlW,h,scale,searchHover,0xFFFFFFFF,ink,false,hint*appear);
                right-=4;
            }
        }
        float textX=sx+SEARCH_TEXT,textY=sy+(sh-8f)/2f+.5f,textMax=Math.max(10f,right-textX-2f);
        if(typing && !query.isEmpty()){
            searchEditor.drawWithin(GuiDraw.font(),(int)textX,(int)textY,GuiDraw.withAlpha(GuiTheme.TEXT,appear),true,(int)textMax);
        } else if(!query.isEmpty()){
            GuiDraw.textFitScaled(query,textX,textY,1f,textMax,GuiDraw.withAlpha(GuiTheme.TEXT,appear),false);
        } else {
            // Choose the hint for the resting layout, so focus never changes the wording.
            float hintWidth=searchRestWidth-SEARCH_TEXT-12-(searchRestWidth>=120?39:0);
            String hint=GuiDraw.textWidthScaled(placeholder,.85f)<=hintWidth?placeholder:"Search";
            GuiDraw.textFitScaled(hint,textX+3f,textY+.3f,.85f,textMax-3f,
                    GuiDraw.withAlpha(GuiTheme.TEXT_MUTED,appear*(1f-.45f*searchFocus)),false);
            if(typing){
                // Caret with a soft breathing glow while waiting for the first character.
                float blink=.55f+.45f*GuiAnim.smoothstep(GuiAnim.pulse(1.1f));
                GuiDraw.rect(textX-.5f,textY-1f,textX+.5f,textY+8.5f,GuiDraw.withAlpha(GuiTheme.ACCENT,appear*blink));
            }
        }

        clearHover=GuiMotion.approach(clearHover,!query.isEmpty()&&hovered&&mouseX>=searchFieldX+searchWidth-18?1:0,16,dt);
        if(clearShown>.01f) {
            float x=sx+sw-11f,y=sy+sh/2f;
            float pop=1f-.08f*(1f-clearShown)*GuiMotion.pressStrength();
            GuiDraw.circle(x,y,5.5f*pop,GuiDraw.withAlpha(GuiDraw.lerpColor(0x1CFFFFFF,GuiDraw.alpha(GuiTheme.DANGER,0x40),clearHover),appear*clearShown));
            GuiIcons.draw(GuiIcons.CLOSE,x,y,7.5f*pop,
                    GuiDraw.withAlpha(GuiDraw.lerpColor(GuiTheme.TEXT_DIM,0xFFFFFFFF,clearHover),appear*clearShown));
        }
    }

    /** Screens report how many items match the current query, shown as a badge in the field. */
    public void setResultCount(int count){resultCount=count;}
    public void drawFooter(int screenW, int screenH, String[] hints, String actionLabel,
                           String status, int statusColor, int mouseX, int mouseY,
                           float delta, float appear) {
        GuiDraw.pushTranslate(0f, (1f - appear) * 16f);
        float scale = 0.7f;
        float y = screenH - 13f;
        float x = GuiTheme.PANEL_LEFT;

        float statusW = status == null ? 0f : GuiDraw.textWidthScaled(status, scale);
        float statusX = screenW - GuiTheme.PANEL_LEFT - statusW;

        float actionWidth = actionLabel == null ? 0f : GuiDraw.textWidthScaled(actionLabel, scale) + 12f;
        if (hints != null) {
            for (String hint : hints) {
                float hintW = GuiDraw.textWidthScaled(hint, scale);
                if (x + hintW + 14f + actionWidth > statusX - 10f) {
                    break;
                }
                GuiDraw.textScaled(hint, x, y, scale, GuiDraw.withAlpha(GuiTheme.TEXT_FAINT, appear), false);
                x += hintW + 14f;
            }
        }

        actionShown = actionLabel != null;
        if (actionShown) {
            actionW = (int) actionWidth;
            actionH = 12;
            actionX = (int) x;
            actionY = (int) (y - 2f);
            boolean hovered = inside(mouseX, mouseY, actionX, actionY, actionW, actionH);
            actionHover = GuiDraw.approach(actionHover, hovered ? 1f : 0f, 16f, delta);
            GuiChrome.button(actionLabel, actionX, actionY, actionW, actionH, actionHover, GuiTheme.ACCENT, appear);
        }

        if (status != null) {
            GuiDraw.textScaled(status, statusX, y, scale, GuiDraw.withAlpha(statusColor, appear), false);
        }
        GuiDraw.popMatrix();
    }

    public boolean isFooterActionHovered(int mouseX, int mouseY) {
        return actionShown && inside(mouseX, mouseY, actionX, actionY, actionW, actionH);
    }

    public boolean mouseClicked(int x,int y,int button,Minecraft mc,FontRenderer fr) {
        layout();if(button!=0)return false;
        int hit=segment(x,y);
        if(gesture.down(hit)) {grabOffset=(x-navX)/segmentW-.5f-hit;dragTarget=hit;dragOriginY=lastPointerY=y;verticalTarget=0;stopTyping();focusNav=false;return true;}

        if(inside(x,y,searchFieldX,searchFieldY,searchWidth,SEARCH_H)) {
            if(x>=searchFieldX+searchWidth-18&&!query.isEmpty()){setQuery("");stopTyping();}
            else {selectingSearch=true;typing=true;focusNav=false;searchEditor.beginMouseSelection(x,searchFieldX+SEARCH_TEXT,GuiDraw.font());}
            return true;
        }
        return false;
    }
    public void mouseClickMove(int x,int button,FontRenderer fr){if(gesture.captured()&&button==0){dragTo(x);return;}if(selectingSearch&&button==0)searchEditor.updateMouseSelection(x,searchFieldX+SEARCH_TEXT,GuiDraw.font());}
    public boolean mouseReleased(int x,int y,int button) {
        if(button!=0)return gesture.captured();
        searchEditor.endMouseSelection();
        if(selectingSearch){selectingSearch=false;return true;}

        if(!gesture.captured())return false;
        dragTo(x,y);int target=gesture.release(gesture.candidate());HOLD.setTarget(0);VERTICAL.setTarget(0);
        if(target>=0){LENS.setTarget(target);TAIL.setTarget(target);}
        if(target>=0 && (target!=active.ordinal() || subpage))open(TABS[target],Minecraft.getMinecraft());
        else LENS.setTarget(active.ordinal());
        return true;
    }
    /** Closure/resize calls cancel rather than commit. */
    public void mouseReleased(){stopTyping();cancelGesture();}
    public boolean keyTyped(char ch,int code) {

        if(code==Keyboard.KEY_ESCAPE && gesture.captured()){cancelGesture();return true;}
        if(code==Keyboard.KEY_F&&(Keyboard.isKeyDown(Keyboard.KEY_LCONTROL)||Keyboard.isKeyDown(Keyboard.KEY_RCONTROL))){typing=true;focusNav=false;return true;}
        if(typing){if(code==Keyboard.KEY_ESCAPE||code==Keyboard.KEY_RETURN){stopTyping();return true;}searchEditor.handleKeyTyped(ch,code);applyQuery(searchEditor.getText());return true;}
        if(code==Keyboard.KEY_TAB){focusNav=true;focusIndex=(focusIndex+1)%TABS.length;return true;}
        if(focusNav&&(code==Keyboard.KEY_LEFT||code==Keyboard.KEY_RIGHT)){focusIndex=(focusIndex+(code==Keyboard.KEY_LEFT?TABS.length-1:1))%TABS.length;return true;}
        if(focusNav&&(code==Keyboard.KEY_RETURN||code==Keyboard.KEY_SPACE)){if(focusIndex!=active.ordinal() || subpage)open(TABS[focusIndex],Minecraft.getMinecraft());return true;}
        return false;
    }
    public void updateScreen(){
        if(typing){searchEditor.tickRepeatKeys();applyQuery(searchEditor.getText());}
        if(Display.isCreated() && !Display.isActive()) {stopTyping();cancelGesture();}
    }
    public static void open(Tab tab,Minecraft mc){
        crossNav=true;
        LENS.setTarget(tab.ordinal());TAIL.setTarget(tab.ordinal());HOLD.setTarget(0);VERTICAL.setTarget(0);
        mc.displayGuiScreen(new com.example.begger.local.MenuScreen(tab));
    }
    // ---------------------------------------------------------------- surfaces
    // The design kit. Every screen and every setting control draws from these, so a card on the
    // Players tab is built from exactly the same parts as a category panel on Modules.

    /** Full-screen dim behind every Nezur screen, with a soft vignette at top and bottom. */
    public static void backdrop(float w, float h, float appear) {
        int base = (int) (MenuStyle.backgroundAlpha() * GuiAnim.clamp01(appear));
        if (base <= 0) {
            return;
        }
        GuiDraw.rect(0, 0, w, h, GuiDraw.alpha(0x05050A, base));
        int edge = Math.min(255, (int) (base * 0.45f));
        GuiDraw.roundedRectGradientV(0, 0, w, h * 0.28f, 0, GuiDraw.alpha(0x000000, edge), 0x00000000);
        GuiDraw.roundedRectGradientV(0, h * 0.72f, w, h, 0, 0x00000000, GuiDraw.alpha(0x000000, edge));
    }

    /** Panel surface: soft shadow, glass fill with a faint top sheen, 1px border. */
    public static void card(float x, float y, float w, float h, float appear, float lift) {
        if (appear <= 0.004f || w <= 0 || h <= 0) {
            return;
        }
        float r = GuiTheme.PANEL_RADIUS;
        GuiDraw.shadow(x, y + lift * 1.5f, x + w, y + h + lift * 1.5f, r,
                (int) (5 + 5 * lift), (int) ((95 + 70 * lift) * appear));
        int border = GuiDraw.lerpColor(GuiTheme.GLASS_BORDER, GuiTheme.ACCENT_MUTED, 0.55f * GuiAnim.clamp01(lift));
        GuiDraw.glass(x, y, x + w, y + h, r, GuiTheme.GLASS_BODY, border, 1f, appear);
        // Light falls through the top of the pane and is gone by ~30px down. Vertical gradient,
        // not a line: a hard specular edge read as a white bar cutting the panel.
        float sheenH = Math.min(h - 2f, 30f);
        if (sheenH > 2f) {
            GuiDraw.roundedRectGradientV(x + 1, y + 1, x + w - 1, y + 1 + sheenH, Math.max(0f, r - 1f),
                    GuiDraw.withAlpha(0x0EFFFFFF, appear), 0x00FFFFFF);
        }
    }

    /** Header band of a card: haloed dot, title, right-aligned counter, separator. */
    public static void cardHeader(float x, float y, float w, int dotColor, String title,
                                  String rightLabel, float appear, float dotScale) {
        cardHeader(x, y, w, dotColor, title, null, rightLabel, appear, dotScale);
    }

    /** As {@link #cardHeader(float, float, float, int, String, String, float, float)} with a subtitle after the title. */
    public static void cardHeader(float x, float y, float w, int dotColor, String title, String subtitle,
                                  String rightLabel, float appear, float dotScale) {
        float dotY = y + GuiTheme.HEADER_H / 2f;
        dot(x + 9f, dotY, dotColor, dotScale, appear);

        float rightW = rightLabel == null ? 0f : GuiDraw.textWidthScaled(rightLabel, 0.75f);
        float titleMax = w - 26f - rightW;
        float titleY = y + (GuiTheme.HEADER_H - 8) / 2f + 0.5f;
        GuiDraw.textFitScaled(title, x + 16f, titleY, 1f, titleMax,
                GuiDraw.withAlpha(GuiTheme.TEXT, appear), false);
        if (subtitle != null && !subtitle.isEmpty()) {
            float tw = Math.min(GuiDraw.textWidth(title), titleMax);
            float sx = x + 16f + tw + 5f;
            float room = x + w - 12f - rightW - sx;
            if (room > 12f) {
                GuiDraw.textFitScaled(subtitle, sx, y + (GuiTheme.HEADER_H - 8f * 0.75f) / 2f + 0.5f, 0.75f, room,
                        GuiDraw.withAlpha(GuiTheme.TEXT_MUTED, appear), false);
            }
        }
        if (rightLabel != null) {
            badge(rightLabel, x + w - 8f - rightW, y + (GuiTheme.HEADER_H - 8f * 0.75f) / 2f,
                    GuiTheme.TEXT_MUTED, appear, false);
        }
        separator(x, y + GuiTheme.HEADER_H, w, appear);
    }

    /** The coloured header dot with its soft halo. */
    public static void dot(float cx, float cy, int color, float scale, float appear) {
        GuiDraw.circle(cx, cy, 4.4f * scale, GuiDraw.withAlpha(color, 0.16f * appear));
        GuiDraw.circle(cx, cy, 2.4f * scale, GuiDraw.withAlpha(color, appear));
    }

    /** Hairline between a header and a body. Fades out at both ends rather than stopping hard. */
    public static void separator(float x, float y, float w, float appear) {
        int c = GuiDraw.withAlpha(GuiTheme.SEPARATOR, appear);
        float fade = Math.min(18f, w / 4f);
        GuiDraw.roundedRectGradient(x + 1, y, x + 1 + fade, y + 1, 0, GuiDraw.alpha(c, 0), c);
        GuiDraw.rect(x + 1 + fade, y, x + w - 1 - fade, y + 1, c);
        GuiDraw.roundedRectGradient(x + w - 1 - fade, y, x + w - 1, y + 1, 0, c, GuiDraw.alpha(c, 0));
    }

    /** Small text label; with {@code chip} it sits on a rounded tinted chip. */
    public static void badge(String text, float x, float y, int color, float appear, boolean chip) {
        float s = 0.75f;
        if (chip) {
            float w = GuiDraw.textWidthScaled(text, s);
            GuiDraw.roundedRect(x - 3f, y - 1.5f, x + w + 3f, y + 8f * s + 1.5f, 3f,
                    GuiDraw.withAlpha(GuiDraw.alpha(color, 0x26), appear));
        }
        GuiDraw.textScaled(text, x, y, s, GuiDraw.withAlpha(color, appear), false);
    }

    /** Small pill button. {@code tint} colours the hover fill, border and label. */
    public static void button(String label, float x, float y, float w, float h, float hover,
                              int tint, float appear) {
        button(label, x, y, w, h, hover, 0f, tint, appear);
    }

    /**
     * Small rounded button with hover and press feedback.
     *
     * @param press 0..1 decaying click flash; squashes the button and brightens it
     */
    public static void button(String label, float x, float y, float w, float h, float hover, float press,
                              int tint, float appear) {
        if (appear <= 0.004f) {
            return;
        }
        float p = GuiAnim.clamp01(press);
        float sc = 1f - 0.06f * p;
        GuiDraw.pushScale(x + w / 2f, y + h / 2f, sc, sc);
        float lit = Math.max(hover, p);
        if (lit > 0.01f) {
            GuiDraw.roundedRect(x - 1f, y - 1f, x + w + 1f, y + h + 1f, 4f,
                    GuiDraw.withAlpha(GuiDraw.alpha(tint, 0x30), lit * appear));
        }
        int fill = tinted(GuiDraw.lerpColor(GuiTheme.GLASS_CHIP, GuiTheme.CHIP_BG_HOVER, lit), tint, lit * 0.32f + p * 0.2f);
        int border = GuiDraw.lerpColor(GuiTheme.GLASS_BORDER, GuiDraw.alpha(tint, 0xC0), lit);
        GuiDraw.glass(x, y, x + w, y + h, 3f, fill, border, 1f, appear);
        int text = GuiDraw.lerpColor(GuiTheme.TEXT_DIM, GuiDraw.lerpColor(tint, 0xFFFFFFFF, 0.25f), lit);
        if (label != null && !label.isEmpty()) {
            float scale = h < 13f ? 0.75f : (h < 17f ? 0.85f : 0.9f);
            float labelW = GuiDraw.textWidthScaled(label, scale);
            if (labelW > w - 6f) {
                scale *= (w - 6f) / Math.max(1f, labelW);
                labelW = GuiDraw.textWidthScaled(label, scale);
            }
            GuiDraw.textScaled(label, x + (w - labelW) / 2f, y + (h - 8f * scale) / 2f + 0.5f, scale,
                    GuiDraw.withAlpha(text, appear), false);
        }
        GuiDraw.popMatrix();
    }

    /** Solid accent-filled call-to-action button. */
    public static void primaryButton(String label, float x, float y, float w, float h, float hover, float press,
                                     int tint, float appear) {
        if (appear <= 0.004f) {
            return;
        }
        float p = GuiAnim.clamp01(press);
        float sc = 1f - 0.06f * p;
        GuiDraw.pushScale(x + w / 2f, y + h / 2f, sc, sc);
        if (hover > 0.01f) {
            GuiDraw.shadow(x, y, x + w, y + h, 3f, 4, (int) (60 * hover * appear));
        }
        int top = GuiDraw.lerpColor(tint, 0xFFFFFFFF, 0.10f + 0.12f * hover);
        int bottom = GuiDraw.lerpColor(tint, 0xFF000000, 0.15f - 0.1f * hover);
        GuiDraw.roundedRectGradientV(x, y, x + w, y + h, 3f,
                GuiDraw.withAlpha(GuiDraw.alpha(top, 0xE6), appear), GuiDraw.withAlpha(GuiDraw.alpha(bottom, 0xE6), appear));
        float scale = h < 13f ? 0.75f : (h < 17f ? 0.85f : 0.9f);
        float labelW = GuiDraw.textWidthScaled(label, scale);
        if (labelW > w - 6f) {
            scale *= (w - 6f) / Math.max(1f, labelW);
            labelW = GuiDraw.textWidthScaled(label, scale);
        }
        GuiDraw.textScaled(label, x + (w - labelW) / 2f, y + (h - 8f * scale) / 2f + 0.5f, scale,
                GuiDraw.withAlpha(0xFFFFFFFF, appear), false);
        GuiDraw.popMatrix();
    }

    /** Width a {@link #button} needs for {@code label} at the given height. */
    public static float buttonWidth(String label, float h) {
        float scale = h < 13f ? 0.75f : (h < 17f ? 0.85f : 0.9f);
        return GuiDraw.textWidthScaled(label, scale) + 14f;
    }

    /** Rounded text field with an accent focus ring that grows in. */
    public static void inputField(float x, float y, float w, float h, float hover, float focus, float appear) {
        if (appear <= 0.004f) {
            return;
        }
        if (focus > 0.01f) {
            GuiDraw.roundedRect(x - 1.5f, y - 1.5f, x + w + 1.5f, y + h + 1.5f, 4.5f,
                    GuiDraw.withAlpha(GuiDraw.alpha(GuiTheme.ACCENT, 0x40), focus * appear));
        }
        int bg = GuiDraw.lerpColor(GuiTheme.GLASS_CHIP, GuiTheme.CHIP_BG_HOVER,
                Math.max(hover * 0.5f, focus * 0.8f));
        int border = GuiDraw.lerpColor(GuiDraw.lerpColor(GuiTheme.GLASS_BORDER, GuiTheme.TEXT_FAINT, hover * 0.5f),
                GuiTheme.ACCENT, focus);
        GuiDraw.glass(x, y, x + w, y + h, 3f, bg, border, 1f, appear);
    }

    /**
     * The value pill on the right of a setting row (mode, keybind, dropdown). Accent-aware:
     * it follows the live accent colour instead of a fixed blue.
     */
    public static void valuePill(float x, float y, float w, float h, float hover, float active, float alpha) {
        float lit = Math.max(hover * 0.65f, active);
        if (active > 0.01f) {
            GuiDraw.roundedRect(x - 1.2f, y - 1.2f, x + w + 1.2f, y + h + 1.2f, h / 2f + 1.2f,
                    GuiDraw.withAlpha(GuiDraw.alpha(GuiTheme.ACCENT, 0x38), active * alpha));
        }
        int bg = GuiDraw.lerpColor(GuiTheme.CHIP_BG, GuiTheme.accentSurface(1f), lit);
        int border = GuiDraw.lerpColor(GuiTheme.GLASS_BORDER, GuiTheme.ACCENT, lit);
        GuiDraw.roundedRect(x, y, x + w, y + h, h / 2f, GuiDraw.withAlpha(bg, alpha), GuiDraw.withAlpha(border, alpha));
    }

    /** Close glyph with a soft danger halo on hover; turns a quarter on hover. */
    public static void closeButton(float cx, float cy, float hover, float appear) {
        if (hover > 0.01f) {
            GuiDraw.circle(cx, cy, 5.5f + hover, GuiDraw.withAlpha(GuiDraw.alpha(GuiTheme.DANGER, 0x2E), hover * appear));
        }
        int c = GuiDraw.withAlpha(GuiDraw.lerpColor(GuiTheme.TEXT_MUTED, GuiTheme.DANGER, hover), appear);
        GuiIcons.draw(GuiIcons.CLOSE, cx, cy, 9f, 90f * GuiAnim.outCubic(hover), c);
    }

    /** Back-arrow glyph, nudging left on hover. */
    public static void backArrow(float cx, float cy, float hover, float appear) {
        int c = GuiDraw.withAlpha(GuiDraw.lerpColor(GuiTheme.TEXT_DIM, GuiTheme.ACCENT, hover), appear);
        if (hover > 0.01f) {
            GuiDraw.circle(cx, cy, 5.5f + hover, GuiDraw.withAlpha(GuiDraw.alpha(GuiTheme.ACCENT, 0x24), hover * appear));
        }
        GuiIcons.draw(GuiIcons.CHEVRON, cx - 1.2f * hover, cy, 10f, 180f, c);
    }

    /** Risk mark: a small warning triangle in the risk colour. */
    public static void riskMark(float cx, float cy, int color, float appear) {
        GuiIcons.draw(GuiIcons.WARNING_FILL, cx, cy, 8.5f, GuiDraw.withAlpha(color, appear));
    }
    /** Row highlight used by every list in the GUI. */
    public static void rowHighlight(float x, float y, float w, float h, float strength, float appear) {
        if (strength <= 0.01f) {
            return;
        }
        int bg = GuiDraw.lerpColor(GuiTheme.ROW_BG, GuiTheme.ROW_BG_SELECTED, strength);
        GuiDraw.roundedRect(x, y, x + w, y + h, 3f, GuiDraw.withAlpha(bg, appear));
    }

    /** Accent bar that grows out of the left edge of a hovered or selected row. */
    public static void rowMarker(float x, float centerY, float height, int color, float strength, float appear) {
        if (strength <= 0.01f) {
            return;
        }
        float s = GuiAnim.outBackSoft(GuiAnim.clamp01(strength));
        float barH = height * s;
        GuiDraw.roundedRect(x, centerY - barH / 2f, x + 2f, centerY + barH / 2f, 1f,
                GuiDraw.withAlpha(color, appear * GuiAnim.clamp01(strength * 1.4f)));
    }

    /** Matching scrollbar thumb for a clipped list body. */
    public static void scrollbar(float rightEdge, float bodyTop, float bodyHeight,
                                 float contentHeight, float scroll, float fade, float appear) {
        if (contentHeight <= bodyHeight || bodyHeight <= 4f) {
            return;
        }
        float track = bodyHeight - 4f;
        float thumbH = Math.max(12f, track * (bodyHeight / contentHeight));
        float maxScroll = contentHeight - bodyHeight;
        float t = maxScroll <= 0f ? 0f : GuiAnim.clamp01(scroll / maxScroll);
        float thumbY = bodyTop + 2f + (track - thumbH) * t;
        float w = 1.5f + 0.8f * fade;
        GuiDraw.roundedRect(rightEdge - 3f - w, thumbY, rightEdge - 3f + w, thumbY + thumbH, w,
                GuiDraw.withAlpha(0xFFFFFFFF, (0.10f + 0.22f * fade) * appear));
    }

    /** Empty-list placeholder, centred across the body, with a soft breathing hint. */
    public static void emptyState(float x, float y, float w, String line, float appear) {
        float scale = 0.85f;
        float lineW = GuiDraw.textWidthScaled(line, scale);
        float breathe = 0.75f + 0.25f * GuiAnim.smoothstep(GuiAnim.pulse(2.6f));
        GuiDraw.circle(x + w / 2f, y - 9f, 2f, GuiDraw.withAlpha(GuiTheme.TEXT_FAINT, appear * breathe));
        GuiDraw.textScaled(line, x + (w - lineW) / 2f, y, scale,
                GuiDraw.withAlpha(GuiTheme.TEXT_MUTED, appear * breathe), false);
    }

    /** Hover tooltip: wrapped text on a glass chip with an accent edge, kept on screen. */
    public static void tooltip(String text, int mouseX, int mouseY, int screenW, int screenH, int accent, float appear) {
        if (text == null || text.trim().isEmpty() || appear <= 0.01f) {
            return;
        }
        float scale = 0.75f;
        java.util.List<String> lines = GuiDraw.font().listFormattedStringToWidth(text, 200);
        float textW = 0f;
        for (String line : lines) {
            textW = Math.max(textW, GuiDraw.textWidthScaled(line, scale));
        }
        float lineH = 8f * scale + 1.5f;
        float w = textW + 13f;
        float h = lines.size() * lineH + 8f;
        float x = mouseX + 11;
        float y = mouseY + 12;
        if (x + w > screenW - 4) x = screenW - w - 4;
        if (y + h > screenH - 4) y = mouseY - h - 6;
        if (x < 4) x = 4;
        if (y < 4) y = 4;

        float e = GuiAnim.outCubic(appear);
        GuiDraw.pushTranslate(0f, (1f - e) * 4f);
        GuiDraw.shadow(x, y, x + w, y + h, 3f, 4, (int) (110 * e));
        GuiDraw.glass(x, y, x + w, y + h, 3f, 0xF0141419, GuiTheme.GLASS_BORDER, 1f, e);
        GuiDraw.roundedRect(x + 1.5f, y + 4, x + 3f, y + h - 4, 0.75f, GuiDraw.withAlpha(accent, e));
        float ty = y + 4f;
        for (String line : lines) {
            GuiDraw.textScaled(line, x + 7.5f, ty, scale, GuiDraw.withAlpha(GuiTheme.TEXT_DIM, e), false);
            ty += lineH;
        }
        GuiDraw.popMatrix();
    }

    // ------------------------------------------------------------------ modals
    // Popups (share config, HUD element options, colour picker) all open the same way: the
    // screen dims, and the dialog scales up from 92% with a soft overshoot while it fades in.

    public static void modalBackdrop(float w, float h, float t) {
        GuiDraw.rect(0, 0, w, h, GuiDraw.alpha(0x000000, (int) (125 * GuiAnim.clamp01(t))));
    }

    /** Pushes the modal's scale about its centre; pair with {@link GuiDraw#popMatrix()}. */
    public static void pushModal(float x, float y, float w, float h, float t) {
        float s = 0.92f + 0.08f * GuiAnim.outBackSoft(t);
        GuiDraw.pushTranslate(0f, (1f - GuiAnim.outCubic(t)) * 6f);
        GuiDraw.pushScale(x + w / 2f, y + h / 2f, s, s);
    }

    public static void popModal() {
        GuiDraw.popMatrix();
        GuiDraw.popMatrix();
    }

    // -------------------------------------------------------------- segmented
    /**
     * A row of mutually exclusive options with a spring-driven indicator that slides, and
     * briefly stretches, between them. Used for filters and sub-pages so every tab switches
     * the same way.
     */
    public static final class Segmented {
        private final PhysicsSpring pos = new PhysicsSpring(-1f, 260f, 26f);
        private final PhysicsSpring trail = new PhysicsSpring(-1f, 150f, 22f);
        private float[] hover = new float[0];
        private float x, y, w, h;
        private int count;
        private long last = System.nanoTime();

        public void draw(String[] labels, int selected, float x, float y, float w, float h,
                         int mouseX, int mouseY, float appear, int[] tints) {
            long now = System.nanoTime();
            float dt = Math.max(0f, Math.min(0.1f, (now - last) / 1_000_000_000f));
            last = now;
            this.x = x; this.y = y; this.w = w; this.h = h; this.count = labels.length;
            if (hover.length != count) {
                hover = new float[count];
            }
            if (pos.getCurrentValue() < 0f) {
                pos.snapTo(selected);
                trail.snapTo(selected);
            }
            pos.setTarget(selected);
            trail.setTarget(selected);
            if (!MenuStyle.animationsOn()) {
                pos.snapTo(selected);
                trail.snapTo(selected);
            } else {
                pos.update(dt * MenuStyle.animationSpeed());
                trail.update(dt * MenuStyle.animationSpeed());
            }

            GuiDraw.glass(x, y, x + w, y + h, 4f, GuiTheme.GLASS_CHIP, GuiTheme.GLASS_BORDER, 1f, appear);
            float seg = w / Math.max(1, count);
            float a = Math.min(pos.getCurrentValue(), trail.getCurrentValue());
            float b = Math.max(pos.getCurrentValue(), trail.getCurrentValue());
            float ix1 = x + a * seg + 1.5f;
            float ix2 = x + (b + 1f) * seg - 1.5f;
            int idxLo = Math.max(0, Math.min(count - 1, (int) Math.floor(pos.getCurrentValue())));
            int idxHi = Math.max(0, Math.min(count - 1, idxLo + 1));
            float frac = pos.getCurrentValue() - idxLo;
            int tint = tints == null ? GuiTheme.ACCENT
                    : GuiDraw.lerpColor(tints[idxLo], tints[idxHi], GuiAnim.clamp01(frac));
            GuiDraw.roundedRect(ix1, y + 1.5f, ix2, y + h - 1.5f, 3f,
                    GuiDraw.withAlpha(GuiDraw.alpha(tint, 0x34), appear),
                    GuiDraw.withAlpha(GuiDraw.alpha(tint, 0x90), appear));

            float scale = h < 15f ? 0.75f : 0.82f;
            for (int i = 0; i < count; i++) {
                float sx = x + i * seg;
                boolean hov = GuiChrome.inside(mouseX, mouseY, sx, y, seg, h);
                hover[i] = GuiAnim.approach(hover[i], hov ? 1f : 0f, 16f, dt);
                if (hover[i] > 0.01f && i != selected) {
                    GuiDraw.roundedRect(sx + 1.5f, y + 1.5f, sx + seg - 1.5f, y + h - 1.5f, 3f,
                            GuiDraw.withAlpha(GuiTheme.ROW_BG_HOVER, hover[i] * appear));
                }
                float near = 1f - GuiAnim.clamp01(Math.abs(pos.getCurrentValue() - i));
                int c = GuiDraw.lerpColor(GuiDraw.lerpColor(GuiTheme.TEXT_MUTED, GuiTheme.TEXT_DIM, hover[i]),
                        GuiTheme.TEXT, near);
                float lw = GuiDraw.textWidthScaled(labels[i], scale);
                float fit = Math.min(scale, scale * (seg - 6f) / Math.max(1f, lw));
                lw = GuiDraw.textWidthScaled(labels[i], fit);
                GuiDraw.textScaled(labels[i], sx + (seg - lw) / 2f, y + (h - 8f * fit) / 2f + 0.5f, fit,
                        GuiDraw.withAlpha(c, appear), false);
            }
        }

        /** Index under the pointer, or -1. Uses the geometry of the last draw. */
        public int hit(int mouseX, int mouseY) {
            if (count <= 0 || !GuiChrome.inside(mouseX, mouseY, x, y, w, h)) {
                return -1;
            }
            return Math.max(0, Math.min(count - 1, (int) ((mouseX - x) / (w / count))));
        }
    }

    /**
     * Right-aligned row of compact rounded action chips inside a setting row. The chips shrink
     * their text to fit the room given, so a narrow palette never overflows into the label.
     */
    public static final class ChipRow {
        private float[] xs = new float[0], ws = new float[0], hover = new float[0], press = new float[0];
        private float y, h, scale = 0.7f;
        private long last = System.nanoTime();

        /** @return the left edge of the laid-out row */
        public float layout(String[] labels, float right, float y, float h, float maxWidth) {
            int n = labels.length;
            if (xs.length != n) {
                xs = new float[n]; ws = new float[n]; hover = new float[n]; press = new float[n];
            }
            this.y = y; this.h = h;
            float gap = 2f, pad = 5f;
            float s = 0.7f;
            float natural = 0f;
            for (String l : labels) natural += GuiDraw.textWidth(l);
            float fixed = n * pad * 2f + (n - 1) * gap;
            if (natural * s + fixed > maxWidth) {
                s = Math.max(0.42f, (maxWidth - fixed) / Math.max(1f, natural));
                if (natural * s + fixed > maxWidth) pad = Math.max(2f, (maxWidth - natural * s - (n - 1) * gap) / (n * 2f));
            }
            scale = s;
            float x = right;
            for (int i = n - 1; i >= 0; i--) {
                ws[i] = GuiDraw.textWidthScaled(labels[i], s) + pad * 2f;
                x -= ws[i];
                xs[i] = x;
                x -= gap;
            }
            return x + gap;
        }

        public void draw(String[] labels, int[] tints, boolean[] busy, int mouseX, int mouseY, float alpha) {
            long now = System.nanoTime();
            float dt = Math.max(0f, Math.min(0.1f, (now - last) / 1_000_000_000f));
            last = now;
            for (int i = 0; i < labels.length && i < xs.length; i++) {
                boolean hov = GuiChrome.inside(mouseX, mouseY, xs[i], y, ws[i], h);
                hover[i] = GuiAnim.approach(hover[i], hov ? 1f : 0f, 18f, dt);
                press[i] = Math.max(0f, press[i] - dt * 5f);
                boolean working = busy != null && i < busy.length && busy[i];
                float lit = working ? 0.6f + 0.4f * GuiAnim.pulse(0.8f) : hover[i];
                float sc = 1f - 0.08f * press[i];
                GuiDraw.pushScale(xs[i] + ws[i] / 2f, y + h / 2f, sc, sc);
                int tint = tints[i];
                int fill = GuiDraw.lerpColor(GuiDraw.alpha(tint, 0x22), GuiDraw.alpha(tint, 0x55), lit);
                int border = GuiDraw.lerpColor(GuiDraw.alpha(tint, 0x50), GuiDraw.alpha(tint, 0xC0), lit);
                GuiDraw.roundedRect(xs[i], y, xs[i] + ws[i], y + h, Math.min(3f, h / 2f),
                        GuiDraw.withAlpha(fill, alpha), GuiDraw.withAlpha(border, alpha));
                String label = working ? "..." : labels[i];
                float lw = GuiDraw.textWidthScaled(label, scale);
                GuiDraw.textScaled(label, xs[i] + (ws[i] - lw) / 2f, y + (h - 8f * scale) / 2f + 0.5f, scale,
                        GuiDraw.withAlpha(GuiDraw.lerpColor(GuiDraw.lerpColor(tint, 0xFFFFFFFF, 0.45f), 0xFFFFFFFF, lit), alpha), false);
                GuiDraw.popMatrix();
            }
        }

        /** Index of the chip under the pointer (and flashes it), or -1. */
        public int click(int mouseX, int mouseY) {
            for (int i = 0; i < xs.length; i++) {
                if (GuiChrome.inside(mouseX, mouseY, xs[i], y, ws[i], h)) {
                    press[i] = 1f;
                    return i;
                }
            }
            return -1;
        }
    }

    /** Decaying click flashes keyed by any object, for buttons that have no state of their own. */
    public static final class Presses {
        private final java.util.HashMap<Object, Float> map = new java.util.HashMap<>();

        public void press(Object key) {
            map.put(key, 1f);
        }

        public float get(Object key) {
            Float v = map.get(key);
            return v == null ? 0f : v;
        }

        public void tick(float dt) {
            if (map.isEmpty()) {
                return;
            }
            java.util.Iterator<java.util.Map.Entry<Object, Float>> it = map.entrySet().iterator();
            while (it.hasNext()) {
                java.util.Map.Entry<Object, Float> e = it.next();
                float v = e.getValue() - dt * 5f;
                if (v <= 0f) it.remove(); else e.setValue(v);
            }
        }
    }

    /** Eased hover values keyed by any object. */
    public static final class Hovers {
        private final java.util.HashMap<Object, Float> map = new java.util.HashMap<>();

        public float update(Object key, boolean hovered, float dt) {
            Float old = map.get(key);
            float v = GuiAnim.approach(old == null ? 0f : old, hovered ? 1f : 0f, 16f, dt);
            if (v < 0.002f && !hovered) {
                map.remove(key);
                return 0f;
            }
            map.put(key, v);
            return v;
        }

        public float get(Object key) {
            Float v = map.get(key);
            return v == null ? 0f : v;
        }
    }

    /** Blends {@code tint}'s hue into {@code base} while keeping base's alpha. */
    public static int tinted(int base, int tint, float amount) {
        return GuiDraw.lerpColor(base, GuiDraw.alpha(tint, base >>> 24), GuiAnim.clamp01(amount));
    }

    /**
     * True when {@code keyCode} is the configured menu key and should close the current tab.
     * The short grace period stops the same press that opened the menu from closing it.
     */
    public static boolean isCloseKey(int keyCode, long openedAtMs) {
        int openKey = MenuStyle.openKeyCode();
        return openKey != Keyboard.KEY_NONE && keyCode == openKey
                && GuiAnim.millis() - openedAtMs > 250L;

    }

    public static boolean inside(int mouseX, int mouseY, float x, float y, float w, float h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }
}
