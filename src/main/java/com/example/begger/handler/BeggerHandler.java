package com.example.begger.handler;

import com.example.begger.RankBegger;
import com.example.begger.local.LocalModel;
import com.example.begger.context.BeggerContext;
import com.example.begger.context.FailsafeState;
import com.example.begger.manager.*;

import com.example.begger.system.impl.RankBeggerModule;
import com.example.begger.util.McUtil;
import net.minecraft.util.EnumChatFormatting;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * Thin orchestrator that routes events to specialized managers.
 * Owns the current client session.
 */
public class BeggerHandler {

    private final BeggerContext ctx = new BeggerContext();

    private final RankDetector rankDetector;

    private final TypingSimulator typingSimulator;
    private final GiftManager giftManager;
    private final ChatManager chatManager;
    private final AntiAfkManager antiAfkManager;
    private final FailsafeManager failsafeManager;
    private final HudRenderer hudRenderer;

    private static BeggerHandler live;
    public static void resetNow(){if(live!=null)live.stop();}
    public BeggerHandler() {
        live=this;
        this.rankDetector = new RankDetector(ctx);
        MessageGenerator messageGenerator = new MessageGenerator(ctx, rankDetector);
        this.typingSimulator = new TypingSimulator(ctx);
        this.giftManager = new GiftManager(ctx, rankDetector);
        this.chatManager = new ChatManager(ctx, rankDetector, messageGenerator, typingSimulator);
        this.antiAfkManager = new AntiAfkManager(ctx.random);
        this.failsafeManager = new FailsafeManager(ctx);
        this.hudRenderer = new HudRenderer(ctx);
    }

    @SubscribeEvent
    public void onKeyInput(InputEvent.KeyInputEvent event) {
        if (RankBegger.guiKey.isPressed()) {
            McUtil.mc().displayGuiScreen(new com.example.begger.local.MenuScreen(com.example.begger.ui.menu.GuiChrome.Tab.MODULES));
        }
        if (RankBegger.toggleKey.isPressed()) {
            RankBeggerModule mod = RankBegger.moduleManager.getModuleByClass(RankBeggerModule.class);
            if (mod != null) {
                mod.toggle();
                com.example.begger.Config.save();
                String status = mod.toggled ? EnumChatFormatting.GREEN + "Enabled" : EnumChatFormatting.RED + "Disabled";
                McUtil.addClientMessage("Begger", status);
            }
        }
    }

    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent event) {
        if(!active() || event.message==null || event.type==2)return;
        giftManager.chat(event.message,System.currentTimeMillis());
        sync();
        if(!giftManager.busy() && ctx.currentRank!=com.example.begger.system.Rank.MVP_PLUS_PLUS){
            chatManager.handleChat(event);
            if(event.type==0 && (!typingSimulator.hasPending() || LocalModel.replyToEach()))LocalModel.receive(net.minecraft.util.StringUtils.stripControlCodes(event.message.getUnformattedText()),ctx,System.currentTimeMillis());
        }
    }
    private com.example.begger.system.Rank seen=com.example.begger.system.Rank.NON;
    private Object world;
    private java.util.UUID account;
    private com.example.begger.system.Rank confirmed=com.example.begger.system.Rank.NON;
    private long heartbeat;
    private boolean active(){
        return McUtil.hasPlayer() && world!=null && world==McUtil.mc().theWorld && ctx.targetUsername!=null &&
          RankBegger.moduleManager.getModuleByClass(RankBeggerModule.class).toggled && McUtil.hypixel();
    }
    private void stop(){
        antiAfkManager.releaseAllKeys();chatManager.reset();typingSimulator.reset();giftManager.reset();
        LocalModel.endSession();
        ctx.reset();world=null;heartbeat=0;seen=ctx.currentRank;
        Trace.log("session stopped");
    }
    private void sync(){
        LocalModel.updateRank(ctx.currentRank);
        if(giftManager.busy() || seen!=ctx.currentRank){
            LocalModel.reset();typingSimulator.reset();chatManager.reset();antiAfkManager.releaseAllKeys();
        }
        if(seen!=ctx.currentRank){
            if(giftManager.busy() || seen!=com.example.begger.system.Rank.NON){
                ctx.messagesSinceLastGift=0;ctx.lastGiftAcceptedTime=System.currentTimeMillis();
            }
            seen=ctx.currentRank;
            confirmed=seen;
            giftManager.promoted();
        }
    }
    @SubscribeEvent
    public void afterDraw(net.minecraftforge.client.event.GuiScreenEvent.DrawScreenEvent.Post event){
        if(active() && event.gui==McUtil.mc().currentScreen && event.gui instanceof net.minecraft.client.gui.GuiScreenBook)
            giftManager.drawBook((net.minecraft.client.gui.GuiScreenBook)event.gui,System.currentTimeMillis());
    }
    @SubscribeEvent
    public void onRenderHud(RenderGameOverlayEvent.Post event){if(active())hudRenderer.render(event,giftManager.busy());}
    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.START)return;
        RankBeggerModule mod=RankBegger.moduleManager.getModuleByClass(RankBeggerModule.class);
        if(world!=null && !active())stop();
        if(!McUtil.hasPlayer() || !mod.toggled || !McUtil.hypixel() || McUtil.mc().theWorld==null)return;
        long now=System.currentTimeMillis();
        if(world==null){
            world=McUtil.mc().theWorld;
            ctx.targetUsername=McUtil.player().getName();
            if(!McUtil.player().getUniqueID().equals(account))confirmed=com.example.begger.system.Rank.NON;
            account=McUtil.player().getUniqueID();
            ctx.currentRank=seen=confirmed;
            ctx.sessionStartTime=ctx.lastGiftAcceptedTime=now;
            Trace.log("session start");
        }
        if(now-heartbeat>=5000){
            Trace.log("state="+ctx.failsafeState+" rank="+ctx.currentRank+" pendingGift="+giftManager.busy()+" pendingText="+typingSimulator.hasPending()+" sent="+ctx.messagesSent);
            heartbeat=now;
            ctx.messageHistory.values().removeIf(t->now-t>60000);
        }
        if(now-ctx.lastRankUpdateTime>=500){
            rankDetector.updateCurrentRankFromScoreboard();ctx.lastRankUpdateTime=now;
        }
        giftManager.tick(now);
        sync();
        if(ctx.currentRank==com.example.begger.system.Rank.MVP_PLUS_PLUS || giftManager.busy() || McUtil.mc().currentScreen instanceof net.minecraft.client.gui.GuiScreenBook)return;
        if(mod.failsafe.isEnabled()){
            failsafeManager.tick(mod);failsafeManager.handleGuiClicks();
        }else ctx.failsafeState=FailsafeState.BEGGING;
        if(ctx.failsafeState!=FailsafeState.BEGGING || McUtil.mc().currentScreen!=null || now-ctx.sessionStartTime<5000){
            antiAfkManager.releaseAllKeys();return;
        }
        antiAfkManager.tick(now);
        if(typingSimulator.hasPending()){typingSimulator.tickPendingMessage(now);return;}
        if(LocalModel.tick(ctx,now))return;
        if(chatManager.tickFirstReply(now))return;
        if(!mod.smartMode.isEnabled() || now-ctx.lastGiftTime<=120000 || !ctx.firstBegSent){
            long delay=Math.max(1000,(long)(mod.delay.getValue()*1000)+ctx.currentJitter);
            if(!ctx.firstBegSent || now-ctx.lastBegTime>=delay)chatManager.sendBegMessage(now,mod);
        }
    }
}
