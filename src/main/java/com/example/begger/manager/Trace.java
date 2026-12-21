package com.example.begger.manager;
import java.util.logging.*;
import java.io.File;
public final class Trace {
    private static final Logger LOG=Logger.getLogger("RankBegger.diagnostics");
    static {
        LOG.setUseParentHandlers(false);
        try {
            File dir=new File(net.minecraft.client.Minecraft.getMinecraft().mcDataDir,"logs/rankbegger");
            dir.mkdirs();
            FileHandler out=new FileHandler(new File(dir,"events-%g.log").getPath(),2097152,6,true);
            out.setFormatter(new java.util.logging.Formatter(){
                public String format(LogRecord r){return java.time.Instant.ofEpochMilli(r.getMillis())+" "+r.getMessage()+"\n";}
            });
            LOG.addHandler(out);
        } catch(Exception ex){System.err.println("RankBegger log unavailable: "+ex.getClass().getName());}
    }
    public static volatile java.util.function.Consumer<String> listener=s->{};
    public static void log(String s){LOG.info(s);listener.accept(s);}
}


