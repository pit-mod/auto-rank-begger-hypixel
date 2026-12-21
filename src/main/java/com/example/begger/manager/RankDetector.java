package com.example.begger.manager;

import com.example.begger.context.BeggerContext;
import com.example.begger.system.Rank;
import com.example.begger.util.McUtil;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.StringUtils;

public class RankDetector {

    private final BeggerContext ctx;

    public RankDetector(BeggerContext ctx) {
        this.ctx = ctx;
    }

    public static Rank extract(String text) {
        String clean=StringUtils.stripControlCodes(text).toUpperCase(java.util.Locale.ROOT);
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?<![A-Z0-9_])(?:MVP\\+\\+|MVP\\+|MVP|VIP\\+|VIP)(?![A-Z0-9_+])").matcher(clean);
        Rank best=Rank.NON;
        while(m.find()) for(Rank r:Rank.values()) if(r.getName().equals(m.group()) && r.ordinal()>best.ordinal()) best=r;
        return best;
    }
    private long conflict;
    public void observe(Rank r,String source) {
        if(r.ordinal()<ctx.currentRank.ordinal() && System.currentTimeMillis()-conflict>30000){
            Trace.log("ignored lower rank="+r+" confirmed="+ctx.currentRank+" source="+source);
            conflict=System.currentTimeMillis();
        }
        if(r.ordinal()<=ctx.currentRank.ordinal())return;
        Trace.log("rank "+ctx.currentRank+" -> "+r+" source="+source);
        ctx.currentRank=r;
        ctx.firstBegSent=false;
        ctx.messageHistory.clear();
    }
    public void updateCurrentRankFromScoreboard() {
        if(McUtil.mc().theWorld==null || ctx.targetUsername==null)return;
        ScorePlayerTeam team=McUtil.mc().theWorld.getScoreboard().getPlayersTeam(ctx.targetUsername);
        if(team!=null) observe(extract(team.getColorPrefix()),"team");
        if(McUtil.mc().getNetHandler()!=null){
            NetworkPlayerInfo info=McUtil.mc().getNetHandler().getPlayerInfo(McUtil.player().getUniqueID());
            if(info!=null && info.getDisplayName()!=null){
                String display=info.getDisplayName().getUnformattedText();
                int p=display.indexOf(ctx.targetUsername);
                if(p>=0)observe(extract(display.substring(0,p)),"tab");
            }
        }
    }

    public Rank getTargetRank(Rank current) {
        switch (current) {
            case NON: return Rank.VIP;
            case VIP: return Rank.VIP_PLUS;
            case VIP_PLUS: return Rank.MVP;
            case MVP: return Rank.MVP_PLUS;
            case MVP_PLUS: return Rank.MVP_PLUS_PLUS;
            case MVP_PLUS_PLUS: return Rank.MVP_PLUS_PLUS;
            default: return Rank.VIP;
        }
    }
}

