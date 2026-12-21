package com.example.begger.local;

import com.example.begger.Config;
import com.example.begger.RankBegger;
import com.example.begger.settings.Setting;
import com.example.begger.settings.impl.*;
import com.example.begger.system.Module;
import com.example.begger.system.impl.*;
import com.example.begger.ui.menu.*;
import static com.example.begger.ui.menu.GuiTheme.*;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import java.io.IOException;
import java.util.*;

import com.example.begger.system.Category;

public final class MenuScreen extends GuiScreen implements GuiExitAnimator.ExitRenderer {
    private final GuiChrome chrome;
    private final boolean ai;
    private final List<Module> modules=RankBegger.moduleManager.getModules();
    private final List<Frame> frames=new ArrayList<>();
    private final Palette palette=new Palette(0,0);
    private final PhysicsSpring open=PhysicsSpring.iOSFluid(0),scroll=PhysicsSpring.iOSFluid(0);
    private final GuiChrome.Presses presses=new GuiChrome.Presses();
    private final GuiChrome.Hovers hovers=new GuiChrome.Hovers();
    private final GuiScrollbar bar=new GuiScrollbar();
    private final List<Runnable> actions=new ArrayList<>();
    private final List<ModeComponent> modes=new ArrayList<>();
    private final Map<String,Float> highlights=new HashMap<>();
    private final long opened=GuiAnim.millis();
    private final String[] sections={"Install","Configure","Activity log"};
    private final String[] subtitles={"Runtime and models","Style and responses","Event history"};
    private final int[] colors={ACCENT,VIOLET,INFO};
    private final int[] icons={GuiIcons.POWER,GuiIcons.GRIP,GuiIcons.RESET};
    private float dt,alpha,target,maximum,cascade,selection,exit=-1;
    private int mx,my,page,view,top,bottom,right,w,x,y,layoutWidth,layoutHeight;
    private String previousQuery="";
    private boolean cross;
    private static final Set<String> pinned=new LinkedHashSet<>();

    public MenuScreen(GuiChrome.Tab tab){
        ai=tab==GuiChrome.Tab.AI;
        if(ai)LocalModel.checkRuntime(true);
        chrome=new GuiChrome(tab,ai?"Search Local AI":"Search modules");
        for(int i=0;i<LocalModel.KEYS.length;i++){
            final int idx=i;
            SimpleModeSetting setting=new SimpleModeSetting(LocalModel.KEYS[i],null,LocalModel.VALUES[i],LocalModel.value(i)){
                @Override public int getIndex(){return LocalModel.choice[idx];}
                @Override public String getSelected(){return LocalModel.value(idx);}
                @Override public void setSelected(String v){
                    int j=Arrays.asList(getOptions()).indexOf(v);
                    if(j>=0&&j!=LocalModel.choice[idx]){LocalModel.choice[idx]=j;LocalModel.save();}
                }
            };
            modes.add(new ModeComponent(setting));
        }
    }
    @Override public void initGui(){
        Keyboard.enableRepeatEvents(true);GuiExitAnimator.cancel();
        chrome.resetIntro();cross=chrome.consumeCrossNav();chrome.resetClock();
        open.snapTo(cross?1:0);open.setTarget(1);open.setVelocity(cross?0:6.5f);
        bar.release();actions.clear();arrange();
    }
    @Override public void onGuiClosed(){
        InputComponent.clearFocus();chrome.mouseReleased();palette.mouseReleased(-1,-1,0);
        bar.release();Keyboard.enableRepeatEvents(false);Config.save();
        for(Frame f:frames)f.mouseReleased(-1,-1,0);
        super.onGuiClosed();
    }
    @Override public boolean doesGuiPauseGame(){return false;}
    @Override public void handleInput()throws IOException{
        GuiDraw.enterMenu();try{super.handleInput();}finally{GuiDraw.exitMenu();}
    }
    @Override public void updateScreen(){
        chrome.updateScreen();InputComponent.tickRepeatKeys();
        if(ai&&page==0)LocalModel.checkRuntime(false);
    }
    private int limit(){return height-FOOTER_H-4;}
    private void arrange(){
        layoutWidth=width;layoutHeight=height;
        if(ai)return;
        frames.clear();palette.setTarget(null);
        int n=pinned.isEmpty()?2:3;
        ModuleLayout plan=new ModuleLayout(width,limit(),n,PANEL_LEFT,PANEL_GAP,PANEL_W,PALETTE_W,GuiChrome.contentTop(),HEADER_H);
        int left=plan.left;
        for(int i=0;i<n;i++){
            boolean fav=!plan.compact&&n==3&&i==0;
            Category cat=i==n-1?Category.MISC:Category.BEGGER;
            Frame f=fav?Frame.favourites(left,plan.stripTop,plan.column):new Frame(cat,left,plan.stripTop,plan.column);
            for(Module m:modules)if(fav?pinned.contains(m.getName()):plan.compact||cat==m.getCategory())
                f.buttons.add(new ModuleButton(m,cat.name(),left,0,plan.column,ROW_H));
            if(plan.compact)f.compact=true;
            f.resetIntro();frames.add(f);
            if(plan.compact)break;
            left+=plan.column+plan.gap;
        }
        palette.x=left;palette.y=plan.stripTop;palette.width=plan.settings;
    }
    @Override public void renderExit(float progress,float delta){
        exit=progress;dt=delta;drawScreen(-1,-1,0);
    }
    @Override public void drawScreen(int mouseX,int mouseY,float partial){
        if(layoutWidth!=width||layoutHeight!=height){arrange();open.snapTo(1);}
        GuiDraw.beginBatch();GuiDraw.enterMenu();
        try{
            mx=mouseX;my=mouseY;actions.clear();
            if(exit<0)dt=chrome.delta();
            open.update(dt);presses.tick(dt);
            float a=exit<0?GuiAnim.clamp01(open.getCurrentValue()):1-GuiAnim.inCubic(GuiAnim.clamp01(exit/.75f));
            GuiDraw.resetState();GlStateManager.enableBlend();GlStateManager.tryBlendFuncSeparate(770,771,1,0);
            GuiChrome.backdrop(width,height,exit<0?a:1-GuiAnim.outCubic(GuiAnim.clamp01(exit/.45f)));
            if(ai)drawAI(a);else drawModules(a);
            chrome.drawTopBar(mx,my,dt,a);
            int enabled=0;for(Module module:modules)if(module.toggled)enabled++;
            chrome.drawFooter(width,height,ai?new String[]{"Left / right click to cycle","Changes save automatically"}:
                new String[]{"left-click toggles · right-click opens options","ctrl+scroll adjusts · middle-click resets","click a slider value to type it"},
                ai?null:"reset layout",ai?"!ai \"message\"   /   Private test":enabled+" enabled · "+modules.size()+" modules",
                ai?TEXT_MUTED:ACCENT,mx,my,dt,a);
        }finally{GuiDraw.exitMenu();GuiDraw.endBatch();GlStateManager.color(1,1,1,1);}
    }
    private void drawModules(float a){
        String query=chrome.getQuery();
        List<Frame> shown=new ArrayList<>();int matches=0;
        for(Frame f:frames){
            if(exit<0)f.updateDrag(mx,my,width,height);
            if(f.hasVisibleButtons(query))shown.add(f);
            if(!f.isFavourites())matches+=f.getVisibleButtons(query).size();
        }
        if(exit<0)palette.updateDrag(mx,my,width,limit());
        Module selected=palette.getTarget()==null?null:palette.getTarget().module;
        int slot=0;
        for(Frame f:shown){
            if(exit<0)f.render(mx,my,query,dt,limit(),selected,a*GuiIntro.reveal(chrome.contentIntro(),slot++,shown.size()));
            else{
                int rank=0;for(Frame other:shown)if(other.x>f.x)rank++;
                f.render(-1,-1,query,dt,limit(),selected,1-GuiAnim.inBack(GuiAnim.stagger(exit,rank,shown.size(),.6f)),true);
            }
        }
        if(shown.isEmpty())GuiChrome.emptyState(width/2-85,height*.42f,170,"No modules match",a);
        palette.render(mx,my,dt,limit(),exit<0?1:1-GuiAnim.inCubic(exit));
        chrome.setResultCount(matches);
    }
    private void select(int i){
        if(i==0&&page!=0)LocalModel.checkRuntime(true);
        page=i;selection=0;actions.clear();target=maximum=0;scroll.snapTo(0);bar.release();
    }
    private boolean matches(int i){
        if(chrome.matches(sections[i]+" "+subtitles[i]))return true;
        String[] terms=i==0?Ollama.TIERS:i==1?LocalModel.KEYS:new String[]{"F8","History"};
        for(String term:terms)if(chrome.matches(term))return true;
        return i==0&&chrome.matches("Ollama "+String.join(" ",Ollama.MODELS));
    }
    private void text(String s,int a,int b,int max,int color,float size){
        GuiDraw.textFitScaled(s,a,b,size,Math.max(1,max),GuiDraw.withAlpha(color,alpha),false);
    }
    private boolean hit(int a,int b,int width,int h){return GuiChrome.inside(mx,my,a,b,width,h);}
    private void area(int a,int b,int width,int h,String id,Runnable fn){
        actions.add(()->{if(hit(a,b,width,h)){presses.press(id);fn.run();}});
    }
    private void drawAI(float appear){
        int available=Math.max(240,Math.min(900,width-28)),left=(width-available)/2;
        top=GuiChrome.contentTop();bottom=limit();
        int list=Math.max(100,(int)(available*.38f)),detail=available-list-PANEL_GAP-1;
        right=left+list+PANEL_GAP+1;
        int first=-1,count=0;
        for(int i=0;i<3;i++)if(matches(i)){if(first<0)first=i;count++;}
        if(!previousQuery.equals(chrome.getQuery())){
            previousQuery=chrome.getQuery();cascade=0;select(first>=0&&!matches(page)?first:page);
        }
        cascade=GuiMotion.advance(cascade,dt,.245f);
        selection=GuiDraw.approach(selection,1,10,dt);
        float content=chrome.contentIntro();
        alpha=exit<0?appear*GuiIntro.reveal(content,0,2):1-exit;
        if(exit<0)GuiIntro.push(alpha,left+list/2f,(top+bottom)/2f);
        else GuiIntro.pushExit(GuiAnim.inCubic(exit),left+list/2f,(top+bottom)/2f);
        GuiChrome.card(left,top,list,bottom-top,alpha,0);
        GuiChrome.cardHeader(left,top,list,ACCENT,"Local AI",count+" shown",alpha,1);
        int row=Math.min(44,(bottom-top-HEADER_H-8)/3),yy=top+HEADER_H+4;
        for(int i=0;i<3;i++)if(matches(i)){
            final int index=i;
            String id="section"+i;
            float old=alpha;
            float t=tile(id,i,left+5,yy,list-10,row-2,page==i,colors[i],cascade);
            int inset=list>=145?36:8;
            if(inset==36){
                GuiDraw.circle(left+23,yy+row/2f-1,11,GuiDraw.withAlpha(GuiDraw.alpha(colors[i],52),alpha));
                GuiIcons.draw(icons[i],left+23,yy+row/2f-1,11,0,GuiDraw.withAlpha(colors[i],alpha));
            }
            text(sections[i],left+5+inset,yy+row/2-11,list-inset-19,GuiDraw.lerpColor(TEXT_DIM,TEXT,t),1);
            text(subtitles[i],left+5+inset,yy+row/2+2,list-inset-19,TEXT_MUTED,.78f);
            GuiDraw.popMatrix();alpha=old;
            area(left+5,yy,list-10,row-2,id,()->select(index));yy+=row;
        }
        if(count>0&&bottom-yy>88&&list>=134){
            int sy=bottom-78;
            GuiChrome.separator(left+7,sy-7,list-14,alpha);
            text("Active profile",left+11,sy+2,list-23,TEXT,.96f);
            int profile=LocalModel.tier;
            String[] keys={"Writer","Reviewer","Mode"};
            String[] values={profile<0?"Not installed":Ollama.MODELS[profile],
                profile<0?"Not installed":Ollama.MODELS[Review.model(profile)],LocalModel.value(0)};
            for(int j=0;j<3;j++){
                int baseline=sy+20+j*17;
                text(keys[j],left+11,baseline,44,TEXT_MUTED,.82f);
                int span=Math.min(list-63,(int)Math.ceil(GuiDraw.textWidthScaled(values[j],.85f)));
                text(values[j],left+list-11-span,baseline,span,j==2?INFO:TEXT_DIM,.85f);
            }
        }
        if(count==0)text("No results",left+10,yy+6,list-18,TEXT_MUTED,.85f);
        GuiIntro.end();
        alpha=exit<0?appear*GuiIntro.reveal(content,1,2):1-exit;
        if(exit<0)GuiIntro.push(alpha,right+detail/2f,(top+bottom)/2f);
        else GuiIntro.pushExit(GuiAnim.inCubic(exit),right+detail/2f,(top+bottom)/2f);
        GuiChrome.card(right,top,detail,bottom-top,alpha,0);
        int tint=colors[page];float sel=GuiAnim.outCubic(selection);
        GuiDraw.roundedRectGradientV(right+1,top+1,right+detail-1,top+42,4,GuiDraw.withAlpha(GuiDraw.alpha(tint,52),alpha),0);
        GuiDraw.radialGradient(right+25,top+18,34,GuiDraw.withAlpha(GuiDraw.alpha(tint,44),alpha*sel),0);
        GuiIcons.draw(icons[page],right+19,top+18,15,0,GuiDraw.withAlpha(tint,alpha*sel));
        text(sections[page],right+35,top+8,detail-44,TEXT,1.08f);
        text(subtitles[page],right+35,top+22,detail-44,TEXT_DIM,.8f);
        GuiChrome.separator(right+6,top+36,detail-12,alpha);
        view=top+41;x=right+9;w=detail-22;
        int room=bottom-5-view;
        scroll.setTarget(target);scroll.update(dt);
        float pos=Math.max(0,Math.min(maximum,scroll.getCurrentValue()));
        int start=view-(int)pos;y=start;
        GuiDraw.beginClip(right+3,view,detail-6,room);
        GuiDraw.pushTranslate(0,(int)pos-pos+5*(1-sel));
        alpha*=sel;
        try{aiPage();}finally{GuiDraw.popMatrix();GuiDraw.endClip();}
        maximum=Math.max(0,y-start-room);target=Math.min(target,maximum);
        bar.layout(right+detail,view,room,y-start,pos);bar.draw(mx,my,dt,alpha);
        GuiIntro.end();chrome.setResultCount(count);
    }
    private float tile(String key,int i,int left,int top,int width,int height,boolean active,int color,float clock){
        float row=GuiAnim.outCubic(GuiAnim.stagger(clock,i,11,.5f));
        boolean hovered=hit(left,top,width,height)&&(left<right||my>=view&&my<bottom-5);
        float highlight=GuiDraw.approach(highlights.getOrDefault(key,0f),active?1:hovered?.45f:0,15,dt);
        highlights.put(key,highlight);
        float lift=hovers.update("lift:"+key,hovered&&!active,dt);
        alpha*=row;
        GuiDraw.pushTranslate(-(1-row)*10,-lift+presses.get(key));
        float r=left+width,b=top+height;
        if(lift>.01f)GuiDraw.shadow(left,top+2,r,b,5,4,(int)(70*lift*alpha));
        GuiDraw.glass(left,top,r,b,5,GuiChrome.tinted(GLASS_CHIP,color,highlight*.22f),
            GuiDraw.lerpColor(GLASS_BORDER,GuiDraw.alpha(color,160),highlight),1,alpha*(.6f+.4f*Math.max(highlight,lift)));
        if(highlight>.01f)GuiDraw.roundedRectGradient(left+1,top+1,left+width*.6f,b-1,4,GuiDraw.withAlpha(GuiDraw.alpha(color,30),alpha*highlight),0);
        GuiChrome.rowMarker(left+1.5f,top+height/2f,height*.55f,color,highlight,alpha);
        return highlight;
    }
    private void aiPage(){
        if(page==0){
            String key="runtime";
            boolean busy=LocalModel.installing;
            int bw=w>178?118:w;
            float hover=hovers.update(key,hit(x+w-bw,y,bw,18),dt);
            if(w>178)text("Ollama for Windows",x+2,y+5,w-bw-6,TEXT,.95f);
            LocalModel.RuntimeState state=LocalModel.runtime;
            if(state==LocalModel.RuntimeState.INSTALLED){
                GuiChrome.button("Installed",x+w-bw,y,bw,18,0,0,SUCCESS,alpha);
                float cx=x+w-bw*.5f+GuiDraw.textWidthScaled("Installed",1f)*.5f+7;
                GuiIcons.draw(GuiIcons.CHECK,cx,y+9,10,GuiDraw.withAlpha(SUCCESS,alpha));
            }else if(state==LocalModel.RuntimeState.MISSING){
                GuiChrome.primaryButton("Install Ollama",x+w-bw,y,bw,18,hover,presses.get(key),ACCENT,alpha);
                if(!busy)area(x+w-bw,y,bw,18,key,LocalModel::installRuntime);
            }else{
                GuiChrome.button(state==LocalModel.RuntimeState.CHECKING?"Checking...":"Installing...",x+w-bw,y,bw,18,0,0,TEXT_DIM,alpha);
            }
            y+=23;
            for(String line:GuiDraw.font().listFormattedStringToWidth(LocalModel.status,w-5)){
                text(line,x+2,y,w-5,LocalModel.status.contains("failed")?DANGER:INFO,.8f);y+=10;
            }
            if(busy){
                String s=LocalModel.status;
                int percent=s.lastIndexOf('%'),space=s.lastIndexOf(' ');
                float fill=-1;
                if(percent>space&&space>=0)try{fill=GuiAnim.clamp01(Integer.parseInt(s.substring(space+1,percent))*.01f);}catch(NumberFormatException ignored){}
                GuiDraw.roundedRect(x,y+1,x+w,y+4,1.5f,TRACK);
                float left=fill<0?GuiAnim.pulse(1.3f)*w*.75f:0;
                GuiDraw.roundedRect(x+left,y+1,x+left+w*(fill<0?.25f:fill),y+4,1.5f,ACCENT);y+=9;
            }
            y+=5;
            text("Choose a PC profile",x+2,y,w-5,TEXT,.96f);y+=14;
            for(int i=0;i<4;i++){
                final int tier=i;
                int reviewer=Review.model(i);
                boolean selected=LocalModel.tier==i;
                String id="model"+i;
                float old=alpha;
                int h=w<200?56:Math.min(56,Math.max(43,(bottom-view-78)/4));
                tile(id,i,x,y,w,h,selected,selected?SUCCESS:ACCENT,selection);
                int action=w<200?0:68;
                int shift=w<255?0:36;
                if(shift>0){
                    float cy=y+h/2f;
                    GuiDraw.circle(x+22,cy,14,GuiDraw.withAlpha(GuiDraw.alpha(selected?SUCCESS:ACCENT,44),alpha));
                    if(selected)GuiIcons.draw(GuiIcons.CHECK,x+22,cy,14,GuiDraw.withAlpha(SUCCESS,alpha));
                    else for(int k=0;k<4;k++){
                        float bx=x+14+k*4.5f;
                        GuiDraw.roundedRect(bx,cy+4-k*3,bx+3,cy+7,1,GuiDraw.withAlpha(k<=i?ACCENT:TEXT_FAINT,alpha));
                    }
                }
                int mid=w<200?0:(h-43)/2;
                text(Ollama.TIERS[i],x+9+shift,y+6+mid,w-17-action-shift,TEXT,.98f);
                text("Writer   "+Ollama.MODELS[i]+"   /   "+Ollama.SIZES[i],x+9+shift,y+19+mid,w-17-action-shift,TEXT_DIM,.8f);
                text("Reviewer   "+Ollama.MODELS[reviewer]+"   /   "+Ollama.SIZES[reviewer],x+9+shift,y+30+mid,w-17-action-shift,TEXT_MUTED,.78f);
                int ax=action==0?x+9:x+w-65,ay=action==0?y+40:y+13+mid;
                String label=busy?"Busy":selected?"Selected":"Install";
                GuiChrome.button(label,ax,ay,57,15,hovers.update(id,hit(x,y,w,h),dt),presses.get(id),selected?SUCCESS:ACCENT,alpha);
                GuiDraw.popMatrix();alpha=old;
                if(!busy&&!selected)area(x,y,w,h,id,()->LocalModel.install(tier));
                y+=h+4;
            }
        }else if(page==1){
            for(int i=0;i<modes.size();i++){
                ModeComponent mode=modes.get(i);
                mode.updatePosition(x,y,w,19);
                float t=GuiAnim.outCubic(GuiAnim.stagger(selection,i,modes.size(),.48f));
                mode.setRowAnim(alpha*t,0);
                if(y+34>view&&y<bottom){
                    GuiDraw.pushTranslate(0,4*(1-t));
                    mode.render(mx,my);
                    text(LocalModel.HELP[i],x+6,y+20,w-12,TEXT_MUTED,.75f);
                    GuiChrome.separator(x+4,y+32,w-8,alpha*.65f);
                    GuiDraw.popMatrix();
                }
                y+=34;
            }
        }else{
            GuiChrome.button("Open full activity log",x,y,w,18,hovers.update("log",hit(x,y,w,18),dt),presses.get("log"),ACCENT,alpha);
            area(x,y,w,18,"log",()->mc.displayGuiScreen(new ActivityLog()));y+=25;
            List<String> events=ActivityLog.snapshot(50);
            if(events.isEmpty())text("No events yet",x+4,y+4,w-8,TEXT_MUTED,.9f);
            for(String s:events){
                text(s.substring(0,8),x+2,y+4,42,INFO,.8f);
                for(String part:GuiDraw.font().listFormattedStringToWidth(s.substring(10),w-50)){
                    text(part,x+46,y+4,w-48,TEXT_DIM,.85f);y+=11;
                }
                y+=6;
            }
        }
    }
    private void snap(float pos){target=pos;scroll.snapTo(pos);}
    private ModeComponent modeAt(int a,int b){
        if(selection>.05f&&page==1&&b>=view&&b<bottom-5)for(ModeComponent mode:modes)if(mode.isHovered(a,b))return mode;
        return null;
    }
    private void chooseModule(ModuleButton button){
        if(palette.getTarget()==button)palette.close();else palette.setTarget(button);
    }
    @Override protected void mouseClicked(int a,int b,int key){
        if(chrome.ownsPointer())return;
        mx=a;my=b;
        if(Component.capturingText())Component.releaseTextCapture();
        if(chrome.mouseClicked(a,b,key,mc,GuiDraw.font())){InputComponent.clearFocus();return;}
        chrome.stopTyping();
        if(!ai){
            if(key==0&&chrome.isFooterActionHovered(a,b)){arrange();return;}
            if(InputComponent.isTyping()&&palette.getTarget()!=null){
                boolean overInput=false;
                for(Component c:palette.getTarget().components)if(c instanceof InputComponent&&c.isHovered(a,b))overInput=true;
                if(!overInput)InputComponent.clearFocus();
            }
            if(palette.mouseClicked(a,b,key))return;
            InputComponent.clearFocus();
            for(int i=frames.size()-1;i>=0;i--){
                Frame f=frames.get(i);
                if(!f.hasVisibleButtons(chrome.getQuery()))continue;
                if(key==2){
                    ModuleButton btn=f.getHoveredModuleButton(a,b,chrome.getQuery());
                    if(btn!=null){
                        String name=btn.module.getName();
                        if(!pinned.add(name))pinned.remove(name);
                        arrange();return;
                    }
                }
                if(f.mouseClicked(a,b,key,chrome.getQuery(),this::chooseModule))return;
            }
            return;
        }
        if(bar.press(a,b,key)){snap(bar.position());return;}
        if(a>=right&&(b<view||b>=bottom-5))return;
        ModeComponent m=modeAt(a,b);
        if(m!=null){
            if(key==2)((SimpleModeSetting)m.setting).setSelected(((SimpleModeSetting)m.setting).getOptions()[0]);else m.mouseClicked(a,b,key);
            return;
        }
        if(key==0)for(Runnable action:new ArrayList<>(actions))action.run();
    }
    @Override protected void mouseClickMove(int a,int b,int key,long time){
        chrome.mouseClickMove(a,key,GuiDraw.font());
        if(bar.captured())snap(bar.drag(b));
        if(!ai)palette.mouseClickMove(a,b,key,time);
    }
    @Override protected void mouseReleased(int a,int b,int key){
        bar.release();
        if(chrome.mouseReleased(a,b,key))return;
        if(!ai){
            palette.mouseReleased(a,b,key);
            for(Frame f:frames)f.mouseReleased(a,b,key);
            if(!InputComponent.isTyping())Config.save();
        }
    }
    @Override public void handleMouseInput()throws IOException{
        super.handleMouseInput();
        int wheel=Integer.signum(Mouse.getEventDWheel());
        if(wheel==0||chrome.ownsPointer())return;
        int a=Mouse.getEventX()*width/mc.displayWidth,b=height-Mouse.getEventY()*height/mc.displayHeight-1;
        if(ai){
            ModeComponent m=modeAt(a,b);
            if(m!=null&&isCtrlKeyDown())m.nudge(wheel,isShiftKeyDown());
            else if(!bar.captured())target=Math.min(maximum,Math.max(0,target-wheel*36));
        }else{
            if(isCtrlKeyDown()&&palette.nudge(a,b,wheel,isShiftKeyDown())){Config.save();return;}
            float amount=-wheel*ROW_H*2f;
            if(palette.scroll(a,b,amount)||palette.isPanelHovered(a,b))return;
            for(Frame f:frames)if(f.scroll(a,b,amount)||f.isPanelHovered(a,b))return;
        }
    }
    @Override protected void keyTyped(char c,int key)throws IOException{
        if(InputComponent.isTyping()){palette.keyTyped(c,key);return;}
        if(chrome.keyTyped(c,key))return;
        if(key==Keyboard.KEY_ESCAPE&&palette.getTarget()!=null){palette.close();return;}
        if(key==Keyboard.KEY_ESCAPE||GuiChrome.isCloseKey(key,opened)){
            GuiExitAnimator.play(this);mc.displayGuiScreen(null);
        }
        else super.keyTyped(c,key);
    }
}
