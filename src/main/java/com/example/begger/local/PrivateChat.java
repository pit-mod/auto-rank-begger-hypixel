package com.example.begger.local;

import io.netty.channel.*;
import net.minecraft.network.play.client.C01PacketChatMessage;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraft.client.Minecraft;

public final class PrivateChat {
    private static final String NAME="rankbegger_private_test";
    private Channel installed;
    @SubscribeEvent public void onConnect(FMLNetworkEvent.ClientConnectedToServerEvent event){
        attach(event.manager.channel());
    }
    @SubscribeEvent public void onTick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.START)return;
        Minecraft mc=Minecraft.getMinecraft();
        if(mc.getNetHandler()==null){installed=null;return;}
        Channel ch=mc.getNetHandler().getNetworkManager().channel();
        if(ch!=installed){attach(ch);installed=ch;}
    }
    static void attach(Channel channel){
        if(channel==null)return;
        ChannelPipeline pipe=channel.pipeline();
        if(pipe.get(NAME)==null)pipe.addLast(NAME,new Gate());
    }
    static class Gate extends ChannelOutboundHandlerAdapter {
        void local(String s){LocalModel.main(()->LocalModel.test(s));}
        @Override public void write(ChannelHandlerContext ctx,Object msg,ChannelPromise promise)throws Exception{
            if(msg instanceof C01PacketChatMessage){
                String line=((C01PacketChatMessage)msg).getMessage().trim();
                if(line.regionMatches(true,0,"!ai",0,3) && (line.length()==3||Character.isWhitespace(line.charAt(3))||line.charAt(3)==34)){
                    promise.trySuccess();
                    local(line.substring(3).trim());
                    return;
                }
            }
            ctx.write(msg,promise);
        }
    }
}

