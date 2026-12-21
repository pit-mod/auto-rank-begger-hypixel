package com.example.begger.manager;

import com.example.begger.context.BeggerContext;
import com.example.begger.system.Rank;
import com.example.begger.util.McUtil;
import com.example.begger.util.ReflectionCache;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.event.ClickEvent;
import net.minecraft.inventory.*;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.*;
import net.minecraft.util.*;
import java.util.*;
import java.util.regex.Pattern;

public class GiftManager {
    private final BeggerContext ctx;
    private final RankDetector ranks;
    private long waitUntil, nextScan, nextClick;
    private int attempts;
    private Object lastScreen;
    private String previous="";
    private Rank expected=Rank.NON;
    public GiftManager(BeggerContext ctx,RankDetector r){this.ctx=ctx;ranks=r;}
    public void reset(){
        captured=null;bookScan=0;waitUntil=nextScan=nextClick=0;attempts=0;lastScreen=null;previous="";expected=Rank.NON;
    }
    private static String clean(String s){
        return StringUtils.stripControlCodes(s).toLowerCase(Locale.ROOT).replaceAll("\\s+"," ").trim();
    }
    public static boolean offer(String s){
        String t=clean(s);
        return (t.contains("wants to gift you") || t.contains("rank gift") || t.contains("gift you a rank"))
          && !t.contains("party invite") && !t.contains("guild invite");
    }
    private void pending(String text,long now){
        if(waitUntil!=0 && expected==Rank.NON && text.contains("gift you"))
            expected=RankDetector.extract(text.substring(text.indexOf("gift you")+8));
        if(waitUntil==0){
            attempts=0;nextClick=0;
            waitUntil=now+45000;
            int p=text.indexOf("gift you");
            expected=p<0?Rank.NON:RankDetector.extract(text.substring(p+8));
            Trace.log("gift pending expected="+expected);
        }
    }
    public boolean busy(){return waitUntil!=0;}
    public static boolean affirmative(String s){
        String label=clean(s).replaceAll("[\\[\\]!✓]","").trim();
        return label.matches("(yes|accept|confirm|click here to accept|accept gift|accept rank gift|yes,? accept|yes,? i accept|click to accept)");
    }
    private boolean run(IChatComponent c,long now){
        if(c==null || now<nextClick || attempts>=4)return false;
        ClickEvent ev=c.getChatStyle().getChatClickEvent();
        if(ev!=null && affirmative(c.getUnformattedTextForChat())){
            String verb=ev.getValue().split(" ",2)[0];
            change("YES action="+ev.getAction()+" verb="+(verb.matches("/[A-Za-z_]{1,32}")?verb:"redacted")+" args="+ev.getValue().split(" ").length);
        }
        if(ev!=null && ev.getAction()==ClickEvent.Action.RUN_COMMAND){
            String cmd=ev.getValue();
            String label=c.getUnformattedTextForChat();
            boolean allowed=cmd.matches("(?i)^/(?:rankgift|gift|giftaccept|acceptgift|rankgiftaccept|acceptrankgift|gifts|giftrank)(?: [a-z0-9_:+./=-]+)*$");
            boolean pageYes=lastScreen instanceof GuiScreenBook && affirmative(label) && cmd.matches("(?i)^/[a-z0-9_]*gift[a-z0-9_]*(?: [a-z0-9_:+./=-]+)*$");
            if((allowed||pageYes) && (!(lastScreen instanceof GuiScreenBook)||affirmative(label)) && !clean(label).matches(".*\\b(no|deny|reject|decline|cancel)\\b.*")
                && !clean(cmd).matches(".*\\b(no|deny|reject|decline|cancel)\\b.*")
                && (affirmative(label)||clean(cmd).contains("accept"))){
                McUtil.sendChat(cmd);clicked("command",now);
                if(lastScreen instanceof GuiScreenBook && McUtil.mc().currentScreen==lastScreen)McUtil.mc().displayGuiScreen(null);
                return true;
            }
            change("component allowed="+allowed+" yes="+affirmative(label)+" commandLength="+cmd.length());
        }
        for(IChatComponent child:c.getSiblings())if(run(child,now))return true;
        return false;
    }
    public void chat(IChatComponent c,long now){
        String t=clean(c.getUnformattedText());
        String me=ctx.targetUsername.toLowerCase(Locale.ROOT);
        int colon=t.indexOf(':');
        if(colon>=0){
            String header=t.substring(0,colon).trim();
            if(header.endsWith(" "+me)||header.equals(me))ranks.observe(RankDetector.extract(header.substring(0,header.length()-me.length())),"self-chat");
            return;
        }
        String join=" "+me+" joined the lobby!";
        if(t.endsWith(join))ranks.observe(RankDetector.extract(t.substring(0,t.length()-join.length())),"self-join");
        if(t.contains("gift")||t.contains("rank")||t.contains("upgrade")){
            Trace.log("system message length="+t.length()+" offer="+offer(t)+" self="+t.contains(me)+" ranks="+RankDetector.extract(t)+" children="+c.getSiblings().size());
        }
        int g=t.indexOf(" gifted ");
        if(g>=0 && colon<0){
            String body=t.substring(g+8);
            java.util.regex.Matcher m=Pattern.compile("\\bto\\s+(?:\\[[^]]+\\]\\s*)?("+Pattern.quote(me)+"|you)\\b").matcher(body);
            if(m.find()){
                Rank given=RankDetector.extract(body.substring(0,m.start()));
                if(given==Rank.NON && attempts>0)given=expected;
                ranks.observe(given,"gift-broadcast");
            }
        }
        if(colon<0 && (t.startsWith("you received ")||t.startsWith("you have received ")||t.startsWith("your rank has been upgraded to ")||t.startsWith("you are now ")||t.startsWith("you were gifted "))){
            ranks.observe(RankDetector.extract(t.split(" from ",2)[0]),"server-receipt");
        }
        if(offer(t) && colon<0 && !(McUtil.mc().currentScreen instanceof GuiScreenBook)){
            Trace.log("offer chat length="+t.length()+" children="+c.getSiblings().size());
            pending(t,now);run(c,now);
        }else if(!(McUtil.mc().currentScreen instanceof GuiScreenBook) && busy() && t.contains("click here to accept"))run(c,now);
    }
    private void clicked(String mode,long now){
        attempts++;nextClick=now+2500;
        Trace.log("accept attempted via="+mode+" attempt="+attempts);
    }
    private void change(String text){if(!previous.equals(text)){Trace.log(text);previous=text;}}
    public void tick(long now){
        if(waitUntil!=0 && now>=waitUntil && !(McUtil.mc().currentScreen instanceof GuiScreenBook)){
            if(attempts>0 && expected.ordinal()>ctx.currentRank.ordinal()){
                Trace.log("awaiting confirmation, suppressing stale requests expected="+expected+" current="+ctx.currentRank);
                waitUntil=now+45000;
                return;
            }
            Trace.log("gift unconfirmed attempts="+attempts+" observed="+ctx.currentRank+" expected="+expected);
            waitUntil=0;expected=Rank.NON;
        }
        Object screen=McUtil.mc().currentScreen;
        if(screen!=lastScreen){
            if(screen==null)captured=null;
            lastScreen=screen;attempts=0;nextScan=nextClick=0;previous="";
            Trace.log("screen="+(screen==null?"game":screen.getClass().getSimpleName()));
        }
        if(now<nextScan)return;
        nextScan=now+250;
        try{
            if(screen instanceof GuiChest) chest((GuiChest)screen,now);
            
        }catch(Exception ex){change("gift scan failed "+ex.getClass().getSimpleName());}
    }
    private void chest(GuiChest gui,long now){
        ContainerChest box=(ContainerChest)gui.inventorySlots;
        if(McUtil.player().openContainer!=box)return;
        IInventory inv=box.getLowerChestInventory();
        StringBuilder text=new StringBuilder(inv.getDisplayName().getUnformattedText());
        int yes=-1,count=0,filled=0;
        for(Slot slot:box.inventorySlots){
            if(slot.inventory!=inv || !slot.getHasStack())continue;
            filled++;
            ItemStack item=slot.getStack();
            text.append(' ').append(item.getDisplayName());
            if(affirmative(item.getDisplayName())){yes=slot.slotNumber;count++;}
            NBTTagCompound tag=item.getTagCompound();
            if(tag!=null){
                NBTTagList lore=tag.getCompoundTag("display").getTagList("Lore",8);
                for(int i=0;i<lore.tagCount();i++)text.append(' ').append(lore.getStringTagAt(i));
            }
        }
        String t=clean(text.toString());
        change("chest id="+box.windowId+" filled="+filled+" gift="+offer(t)+" affirmative="+count+" slot="+yes);
        if(!offer(t))return;
        pending(t,now);
        if(count==1 && now>=nextClick && attempts<4){
            McUtil.mc().playerController.windowClick(box.windowId,yes,0,0,McUtil.player());
            clicked("chest",now);
        }
    }
    private Object captured;
    private long bookScan;
    public void promoted(){
        if(busy() && expected!=Rank.NON && ctx.currentRank.ordinal()>=expected.ordinal()){
            Trace.log("promotion confirmed "+ctx.currentRank);waitUntil=0;
        }
    }
    public void drawBook(GuiScreenBook gui,long now){
        if(now<bookScan && lastScreen==gui)return;
        bookScan=now+300;
        if(lastScreen!=gui){lastScreen=gui;attempts=0;nextClick=0;previous="";}
        try{book(gui,now);}catch(Exception ex){change("book error "+ex.getClass().getSimpleName());}
    }
    public static boolean giftPage(String t){
        t=clean(t);
        return offer(t)&&t.contains("will you accept")&&t.contains("yes")&&t.contains("no")&&RankDetector.extract(t.substring(Math.max(0,t.indexOf("gift you"))))!=Rank.NON;
    }
    private boolean hasYes(IChatComponent part){
        if(affirmative(part.getUnformattedTextForChat()) && part.getChatStyle().getChatClickEvent()!=null)return true;
        for(IChatComponent next:part.getSiblings())if(hasYes(next))return true;
        return false;
    }
    private void book(GuiScreenBook gui,long now)throws Exception{
        for(java.lang.reflect.Field field:GuiScreenBook.class.getDeclaredFields()){
            if(field.getType()!=List.class)continue;
            field.setAccessible(true);
            List<?> lines=(List<?>)field.get(gui);
            if(lines==null || lines.isEmpty())continue;
            List<IChatComponent> visible=new ArrayList<>();
            StringBuilder page=new StringBuilder();
            for(Object line:lines)if(line instanceof IChatComponent){
                IChatComponent part=(IChatComponent)line;
                visible.add(part);page.append(' ').append(part.getUnformattedText());
            }
            if(giftPage(page.toString()) && visible.stream().anyMatch(x->hasYes(x))){
                handlePage(gui,now,visible,clean(page.toString()));
                return;
            }
        }
        if(ReflectionCache.BOOK_STACK_FIELD==null){change("book missing field");return;}
        ItemStack stack=(ItemStack)ReflectionCache.BOOK_STACK_FIELD.get(gui);
        if(stack==null || stack.getTagCompound()==null){change("book missing data");return;}
        NBTTagList pages=stack.getTagCompound().getTagList("pages",8);
        List<IChatComponent> parts=new ArrayList<>();
        StringBuilder b=new StringBuilder();
        for(int i=0;i<pages.tagCount();i++){
            String json=pages.getStringTagAt(i);
            try{
                IChatComponent part=IChatComponent.Serializer.jsonToComponent(json);
                if(part!=null){parts.add(part);b.append(' ').append(part.getUnformattedText());}
            }catch(RuntimeException malformed){b.append(' ').append(json);}
        }
        String t=clean(b.toString());
        change("book pages="+pages.tagCount()+" decoded="+parts.size()+" gift="+offer(t));
        if(pages.tagCount()==1 && giftPage(t))handlePage(gui,now,parts,t);
    }
    void handlePage(GuiScreenBook gui,long now,List<IChatComponent> parts,String t){
        if(gui!=McUtil.mc().currentScreen||!giftPage(t))return;
        pending(t,now);
        if(captured!=gui){
            captured=gui;
            java.io.File file=com.example.begger.utils.WebhookUtil.captureScreenshot();
            Trace.log("gift page captured="+(file!=null));
            String url=com.example.begger.RankBegger.moduleManager.getModuleByClass(com.example.begger.system.impl.RankBeggerModule.class).webhookUrl.getContent();
            if(file!=null && url!=null && url.startsWith("https://discord.com/api/webhooks/"))
                com.example.begger.utils.WebhookUtil.sendWebhook(url,"Rank offer shown. Current rank "+ctx.currentRank,file);
        }
        if(now<nextClick || attempts>=4)return;
        for(IChatComponent part:parts)if(run(part,now))return;
        bookScan=now+2000;change("no supported YES action on gift book");

    }
}

