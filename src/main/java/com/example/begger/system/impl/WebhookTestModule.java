package com.example.begger.system.impl;

import com.example.begger.RankBegger;
import com.example.begger.system.Category;
import com.example.begger.system.Module;
import com.example.begger.utils.WebhookUtil;
import net.minecraft.util.EnumChatFormatting;

public class WebhookTestModule extends Module {

    public WebhookTestModule() {
        super("Test Webhook", Category.MISC);
    }

    @Override
    public void onEnable() {
        RankBeggerModule mainModule = RankBegger.moduleManager.getModuleByClass(RankBeggerModule.class);
        if (mainModule == null) {
            this.toggle();
            return;
        }

        String url = mainModule.webhookUrl.getContent();
        if (url == null || !url.startsWith("https://discord.com/api/webhooks/")) {
            if (mc.thePlayer != null) {
                mc.thePlayer.addChatMessage(new net.minecraft.util.ChatComponentText(EnumChatFormatting.RED + "[Begger] Webhook URL is empty!"));
            }
            this.toggle();
            return;
        }

        if (mc.thePlayer != null) {
            mc.thePlayer.addChatMessage(new net.minecraft.util.ChatComponentText(EnumChatFormatting.YELLOW + "[Begger] Sending test webhook..."));
        }

        WebhookUtil.sendWebhook(url, "Rank Begger notification test", null);
        toggled = false;
    }
}