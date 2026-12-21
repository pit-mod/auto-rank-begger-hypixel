package com.example.begger.manager;

import com.example.begger.RankBegger;
import com.example.begger.context.BeggerContext;
import com.example.begger.context.FailsafeState;
import com.example.begger.system.impl.RankBeggerModule;
import com.example.begger.util.McUtil;
import net.minecraft.util.EnumChatFormatting;
import net.minecraftforge.client.event.ClientChatReceivedEvent;

import java.util.LinkedHashMap;

/**
 * Handles all incoming chat events: gift detection, lobby detection,
 * player identification, and gifter GG-message queuing.
 */
public class ChatManager {

    private final BeggerContext ctx;
    private final RankDetector rankDetector;
    private final MessageGenerator messageGenerator;
    private final TypingSimulator typingSimulator;

    private final LinkedHashMap<String, Integer> gifterQueue = new LinkedHashMap<>();
    private long firstReplyAt;

    public ChatManager(BeggerContext ctx, RankDetector rankDetector,
                       MessageGenerator messageGenerator, TypingSimulator typingSimulator) {
        this.ctx = ctx;
        this.rankDetector = rankDetector;
        this.messageGenerator = messageGenerator;
        this.typingSimulator = typingSimulator;
    }

    public void reset(){gifterQueue.clear();firstReplyAt=0;}
    public void handleChat(ClientChatReceivedEvent event) {
        if(event.message==null)return;
        String text=net.minecraft.util.StringUtils.stripControlCodes(event.message.getUnformattedText());
        // Lobby detection
        if (text.contains("already in Bed Wars Lobby #1")) {
            ctx.reachedLobby1 = true;
            if (ctx.failsafeState != FailsafeState.BEGGING) {
                ctx.failsafeState = FailsafeState.BEGGING;
                McUtil.addClientMessage("Begger", EnumChatFormatting.GREEN + "Reached Lobby #1! Resuming...");
            }
        }

        // Gift detection -> queue GG messages
        if (!text.contains(":") && text.contains(" gifted ") && text.contains(" to ")) {
            ctx.lastGiftTime = System.currentTimeMillis();

            String[] parts = text.split(" gifted ");
            if (parts.length > 0) {
                String gifterPart = parts[0].trim();
                String[] nameParts = gifterPart.split(" ");
                String lastGifterName = nameParts[nameParts.length - 1];
                if(!lastGifterName.matches("[a-zA-Z0-9_]{1,16}"))return;
                ctx.lastGifterName = lastGifterName;

                RankBeggerModule mod = RankBegger.moduleManager.getModuleByClass(RankBeggerModule.class);
                if (mod != null && mod.toggled) {
                    boolean isNewGifter = !gifterQueue.containsKey(lastGifterName);
                    boolean queueWasEmpty = gifterQueue.isEmpty();

                    if (isNewGifter) {
                        gifterQueue.put(lastGifterName, 3);
                    } else {
                        gifterQueue.put(lastGifterName, gifterQueue.get(lastGifterName) + 1);
                    }

                    if (queueWasEmpty) firstReplyAt = ctx.lastGiftTime + 3000 + ctx.random.nextInt(1000);
                }
            }
        }
    }

    public boolean tickFirstReply(long now) {
        if (firstReplyAt == 0) return false;
        if (now >= firstReplyAt) {
            firstReplyAt = 0;
            processGifterQueue(now);
        }
        return true;
    }

    private void processGifterQueue(long now) {
        if (!gifterQueue.isEmpty()) {
            java.util.Map.Entry<String, Integer> firstEntry = gifterQueue.entrySet().iterator().next();
            String gifterName = firstEntry.getKey();
            int remaining = firstEntry.getValue();

            String nextRank = rankDetector.getTargetRank(ctx.currentRank).getName();
            String chosenMsg = messageGenerator.getRandomGiftResponse(gifterName, nextRank);

            if (chosenMsg.isEmpty()) {
                gifterQueue.remove(gifterName);
                return;
            }
            if (!com.example.begger.local.LocalModel.request(chosenMsg,ctx,now)) {
                McUtil.sendChat(chosenMsg);
                ctx.messageHistory.put(chosenMsg, now);
                ctx.lastBegTime = now;
                ctx.firstBegSent = true;
                ctx.currentJitter = ctx.random.nextInt(6000) - 3000;
                ctx.recordSend(chosenMsg,true,now);
            }

            remaining--;
            if (remaining <= 0) {
                gifterQueue.remove(gifterName);
            } else {
                gifterQueue.put(gifterName, remaining);
            }

        }
    }

    public void sendBegMessage(long now, RankBeggerModule mod) {
        if (!gifterQueue.isEmpty()) {
            processGifterQueue(now);
            return;
        }

        String msg = messageGenerator.getRandomBegMessage(ctx.currentRank);
        if (msg != null && !msg.isEmpty()) {
            if(com.example.begger.local.LocalModel.request(msg,ctx,now))return;
            typingSimulator.sendHumanMessage(msg, mod);
            if (!mod.simulateTyping.isEnabled()) {
                ctx.lastBegTime = now;
                ctx.firstBegSent = true;
                ctx.currentJitter = ctx.random.nextInt(6000) - 3000;
            }
        }
    }
}