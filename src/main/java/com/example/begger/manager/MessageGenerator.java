package com.example.begger.manager;

import com.example.begger.Config;
import com.example.begger.context.BeggerContext;
import com.example.begger.data.MessageLoader;
import com.example.begger.system.Rank;

import java.util.ArrayList;
import java.util.List;

/**
 * Generates rank requests and gift responses.
 * All templates are loaded from JSON resources via MessageLoader.
 */
public class MessageGenerator {

    private final BeggerContext ctx;
    private final RankDetector rankDetector;
    private final List<String> giftResponseMessages;

    public MessageGenerator(BeggerContext ctx, RankDetector rankDetector) {
        this.ctx = ctx;
        this.rankDetector = rankDetector;
        this.giftResponseMessages = MessageLoader.loadGiftResponses();

        loadRankMessages();
    }

    private void loadRankMessages() {
        List<String> baseMessages = MessageLoader.loadBegMessages();

        for (Rank r : Rank.values()) {
            if (r == Rank.MVP_PLUS_PLUS) continue;
            Rank targetRank = rankDetector.getTargetRank(r);
            List<String> msgs = new ArrayList<>();
            for (String base : baseMessages) {
                msgs.add(base.replaceAll("(?i)\\b(?:VIP|MVP)\\+{0,2}(?![a-z0-9_+])",targetRank.getName()).replace("[RANK]", targetRank.getName()));
            }
            Config.rankMessages.put(r, msgs);
        }

    }

    public String getRandomBegMessage(Rank rank) {
        if (rank == Rank.MVP_PLUS_PLUS) return "";
        List<String> msgs = Config.rankMessages.get(rank);
        if(!Config.messages.isEmpty()){
            List<String> custom=new ArrayList<>();
            for(String template:Config.messages)if(template!=null && !template.trim().isEmpty() && !template.trim().startsWith("/"))
                custom.add(template.replace("[RANK]",rankDetector.getTargetRank(rank).getName()).replaceAll("(?i)\\b(?:VIP|MVP)\\+{0,2}(?![a-z0-9_+])", rankDetector.getTargetRank(rank).getName()));
            if (!custom.isEmpty()) msgs=custom;
        }
        if (msgs != null && !msgs.isEmpty()) {
            int attempts = 0;
            while (attempts < 10) {
                String msg = msgs.get(ctx.random.nextInt(msgs.size()));
                long lastSent = ctx.messageHistory.getOrDefault(msg, 0L);
                if (System.currentTimeMillis() - lastSent > 60000L) {
                    return msg;
                }
                attempts++;
            }
        }
        return "";
    }

    public String getRandomGiftResponse(String gifterName, String nextRank) {
        if(giftResponseMessages.isEmpty())return "";
        int attempts = 0;
        while (attempts < 10) {
            String baseMsg = giftResponseMessages.get(ctx.random.nextInt(giftResponseMessages.size()));
            String chosenMsg = baseMsg.replace("[Player]", gifterName).replace("[Next rank]", nextRank);
            long lastSent = ctx.messageHistory.getOrDefault(chosenMsg, 0L);
            if (System.currentTimeMillis() - lastSent > 60000L) {
                return chosenMsg;
            }
            attempts++;
        }
        return "";
    }

}