package com.example.begger.local;

import com.google.gson.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

final class Ollama {
    static final String[] MODELS={"qwen2.5:0.5b","qwen2.5:1.5b","qwen2.5:3b","qwen3:4b"};
    static final String[] TIERS={"Potato PC","Bad PC","Good PC","Really good PC"};
    static final String[] SIZES={"398 MB","986 MB","1.93 GB","2.50 GB"};
    private static Process owned;
    private static final String BASE="http://127.0.0.1:11434/api/";
    private static HttpURLConnection connect(String path,int timeout)throws IOException{
        HttpURLConnection c=(HttpURLConnection)new URL(BASE+path).openConnection(Proxy.NO_PROXY);
        c.setConnectTimeout(1500);c.setReadTimeout(timeout);c.setInstanceFollowRedirects(false);
        return c;
    }
    private static boolean online(){
        try{
            HttpURLConnection c=connect("version",1500);
            try(InputStream in=c.getInputStream()){return new JsonParser().parse(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject().has("version");}
            finally{c.disconnect();}
        }catch(Exception e){return false;}
    }
    static File executable(java.util.Map<String,String> env){
        for(String key:new String[]{"LOCALAPPDATA","ProgramFiles","ProgramW6432","ProgramFiles(x86)"}){
            String root=env.get(key);
            if(root==null||root.trim().isEmpty())continue;
            File exe=new File(root,key.equals("LOCALAPPDATA")?"Programs/Ollama/ollama.exe":"Ollama/ollama.exe");
            if(exe.isFile())return exe;
        }
        String path=env.get("PATH");
        if(path!=null)for(String dir:path.split(File.pathSeparator)){
            File folder=new File(dir.replace("\"","").trim());
            if(!folder.isAbsolute())continue;
            File exe=new File(folder,"ollama.exe");
            if(exe.isFile())return exe;
        }
        return null;
    }
    static boolean installed(java.util.Map<String,String> env,java.util.function.BooleanSupplier service){
        return executable(env)!=null||service.getAsBoolean();
    }
    static boolean installed(){return installed(System.getenv(),Ollama::online);}
    static void installRuntime(Consumer<String> status)throws Exception{
        if(online())return;
        if(!System.getProperty("os.name","").startsWith("Windows"))
            throw new IOException("Install Ollama from ollama.com/download");
        if(executable(System.getenv())==null){
            File winget=new File(System.getenv("LOCALAPPDATA"),"Microsoft/WindowsApps/winget.exe");
            if(!winget.isFile()){
                java.awt.Desktop.getDesktop().browse(new java.net.URI("https://ollama.com/download/windows"));
                throw new IOException("Finish setup in your browser and retry.");
            }
            status.accept("Installing Ollama. Check Windows for prompts.");
            Process install=new ProcessBuilder(winget.getAbsolutePath(),"install","--id","Ollama.Ollama","--exact",
                "--source","winget","--no-upgrade","--disable-interactivity")
                .redirectErrorStream(true).redirectOutput(new File("NUL")).start();
            if(!install.waitFor(20,TimeUnit.MINUTES)){
                install.destroy();throw new IOException("Setup timed out. Check Windows and retry.");
            }
            if(install.exitValue()!=0&&!installed())
                throw new IOException("Setup failed ("+install.exitValue()+"). Try ollama.com/download");
        }
        status.accept("Starting Ollama...");
        start();
    }
    static synchronized void start()throws Exception{
        if(online())return;
        if(owned==null||!owned.isAlive()){
            File exe=executable(System.getenv());
            ProcessBuilder pb=new ProcessBuilder(exe!=null?exe.getAbsolutePath():"ollama.exe","serve");
            pb.environment().put("OLLAMA_HOST","127.0.0.1:11434");
            pb.environment().put("OLLAMA_NO_CLOUD","1");
            pb.redirectErrorStream(true).redirectOutput(new File("NUL"));
            try{owned=pb.start();}catch(IOException e){throw new IOException("Install Ollama for Windows first");}
            final Process p=owned;
            Runtime.getRuntime().addShutdownHook(new Thread(()->p.destroy(),"RankBegger Ollama shutdown"));
        }
        for(int i=0;i<60;i++){Thread.sleep(250);if(online())return;}
        throw new IOException("Ollama did not start. Open Ollama and retry.");
    }
    private static void post(String path,JsonObject body,int timeout,Consumer<JsonObject> read)throws Exception{
        HttpURLConnection c=connect(path,timeout);
        try{
            c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");
            try(OutputStream out=c.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}
            int code=c.getResponseCode();
            if(code!=200)throw new IOException(code==404?"Model missing. Select Install again.":"Ollama error "+code);
            try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream(),StandardCharsets.UTF_8))){
                String line;
                while((line=r.readLine())!=null){
                    if(line.trim().isEmpty())continue;
                    JsonObject o=new JsonParser().parse(line).getAsJsonObject();
                    if(o.has("error"))throw new IOException(o.get("error").getAsString());
                    read.accept(o);
                }
            }
        }finally{c.disconnect();}
    }
    static void install(int tier,Consumer<String> status)throws Exception{
        status.accept("Starting Ollama...");start();
        JsonObject req=new JsonObject();req.addProperty("model",MODELS[tier]);req.addProperty("stream",true);
        boolean[] done={false};
        post("pull",req,180000,o->{
            String s=o.get("status").getAsString();
            if(o.has("completed")&&o.has("total"))s="Downloading "+(100*o.get("completed").getAsLong()/Math.max(1,o.get("total").getAsLong()))+"%";
            status.accept(s);done[0]="success".equals(s);
        });
        if(!done[0])throw new IOException("Incomplete download. Retry to resume.");
        status.accept("Testing local inference...");
        generate(tier,"Reply briefly in English.","Say hello");
    }
    static String generate(int tier,String system,String prompt)throws Exception{
        return generate(tier,system,prompt,null);
    }
    static String generate(int tier,String system,String prompt,String choices)throws Exception{
        start();
        JsonObject req=new JsonObject(),options=new JsonObject();
        if(choices!=null){
            JsonObject format=new JsonObject();format.addProperty("type","integer");
            com.google.gson.JsonArray values=new com.google.gson.JsonArray();
            for(char c:choices.toCharArray())values.add(new com.google.gson.JsonPrimitive(c-48));
            format.add("enum",values);req.add("format",format);
        }
        req.addProperty("model",MODELS[tier]);req.addProperty("system",system);req.addProperty("prompt",prompt);
        req.addProperty("think",false);req.addProperty("stream",false);req.addProperty("keep_alive","5m");
        options.addProperty("num_ctx",1024);options.addProperty("num_predict",48);options.addProperty("temperature",0.7);
        req.add("options",options);
        String[] answer={""};
        post("generate",req,45000,o->{if(o.has("response"))answer[0]=o.get("response").getAsString().trim();});
        if(answer[0].isEmpty())throw new IOException("Model returned no text");
        return answer[0];
    }
}
