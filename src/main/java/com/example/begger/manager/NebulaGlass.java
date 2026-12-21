package com.example.begger.manager;

import java.nio.ByteBuffer;
import java.awt.image.BufferedImage;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.*;
import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL20.*;

final class NebulaGlass {
    private int scene, ink, program, width, height;
    private boolean disabled;
    private ByteBuffer pixels;
    private int panelW,panelH;
    private final boolean pink;
    NebulaGlass(){this(false);}
    NebulaGlass(boolean pink){this.pink=pink;}
    static NebulaGlass overlayOnly(){
        NebulaGlass layer=new NebulaGlass(true);
        layer.disabled=true;
        return layer;
    }
    private static final String FRAGMENT =
        "#version 120\n"+
        "uniform vec2 panel; uniform bool pink; uniform sampler2D scene; uniform vec2 size,offset; uniform float scale,bias;\n"+
        "void main(){ vec2 p=gl_TexCoord[0].xy; \n"+
        "vec2 halfSize=(panel-1.)*.5;\n"+
        "vec2 center=(panel-1.)*.5;\n"+
        "float r=pink?20.:10.; vec2 q=abs(p-center)-halfSize+r;\n"+
        "float d=length(max(q,0.))+min(max(q.x,q.y),0.)-r;\n"+
        "if(d>0.6) discard; vec3 acc=vec3(0.); float sum=0.;\n"+
        "for(int j=-3;j<=3;j++)for(int i=-3;i<=3;i++){vec2 v=vec2(float(i),float(j));\n"+
        "float w=exp(-dot(v,v)*0.20); vec2 uv=(gl_FragCoord.xy-offset+v*7.8*scale)/size;\n"+
        "acc+=texture2D(scene,uv,bias).rgb*w;sum+=w;}\n"+
        "vec3 base=mix(acc/sum,vec3(.043,.112,.148),.64);\n"+
        "base+=vec3(.006,.011,.014)*(p.y/440.);\n"+
        "if(pink){gl_FragColor=vec4(mix(acc/sum,vec3(.09,.12,.19),.30),1.-smoothstep(-.85,.35,d));return;} float edge=smoothstep(-1.6,-.45,d);\n"+
        "gl_FragColor=vec4(mix(base,vec3(.35,.64,.67),edge*.56),1.-smoothstep(-.85,.35,d));}";
    private void initShader(){
        int f=glCreateShader(GL_FRAGMENT_SHADER);
        try{
            glShaderSource(f,FRAGMENT);glCompileShader(f);
            if(glGetShaderi(f,GL_COMPILE_STATUS)==0)throw new IllegalStateException(glGetShaderInfoLog(f,1024));
            program=glCreateProgram();glAttachShader(program,f);glLinkProgram(program);
            if(glGetProgrami(program,GL_LINK_STATUS)==0)throw new IllegalStateException(glGetProgramInfoLog(program,1024));
            glDetachShader(program,f);
        }finally{glDeleteShader(f);}
    }
    private static int texture(){
        int id=glGenTextures();glBindTexture(GL_TEXTURE_2D,id);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL12.GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL12.GL_CLAMP_TO_EDGE);
        return id;
    }
    private void quad(float u,float v){
        glBegin(GL_QUADS);
        glTexCoord2f(0,0);glVertex2f(0,0);glTexCoord2f(0,v);glVertex2f(0,panelH);
        glTexCoord2f(u,v);glVertex2f(panelW,panelH);glTexCoord2f(u,0);glVertex2f(panelW,0);
        glEnd();
    }
    private void blur(int left,int top,int sw,int sh,float scale){
        if(program==0)initShader();
        if(scene==0)scene=texture();
        glBindTexture(GL_TEXTURE_2D,scene);
        int x=Math.max(0,left-32), y=Math.max(0,sh-top-(int)Math.ceil(panelH*scale)-32);
        int w=Math.min(sw,x+(int)Math.ceil(panelW*scale)+64),h=Math.min(sh,y+(int)Math.ceil(panelH*scale)+64);
        w-=x;h-=y;
        boolean mip=GLContext.getCapabilities().OpenGL30;
        if(width!=w||height!=h){
            glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,w,h,0,GL_RGBA,GL_UNSIGNED_BYTE,(ByteBuffer)null);
            if(mip)glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR_MIPMAP_LINEAR);
            width=w;height=h;
        }
        glCopyTexSubImage2D(GL_TEXTURE_2D,0,0,0,x,y,w,h);
        if(mip)GL30.glGenerateMipmap(GL_TEXTURE_2D);
        glUseProgram(program);
        glUniform1i(glGetUniformLocation(program,"scene"),0);
        glUniform1i(glGetUniformLocation(program,"pink"),pink?1:0);
        glUniform2f(glGetUniformLocation(program,"panel"),panelW,panelH);
        glUniform2f(glGetUniformLocation(program,"offset"),x,y);
        glUniform2f(glGetUniformLocation(program,"size"),w,h);
        glUniform1f(glGetUniformLocation(program,"scale"),scale);
        glUniform1f(glGetUniformLocation(program,"bias"),mip?(float)(3.15+Math.log(scale)/Math.log(2)):0);
        quad(panelW,panelH);
        glUseProgram(0);
    }
    boolean fallback(){return disabled;}
    void draw(int left,int top,int sw,int sh,float scale,int guiScale,BufferedImage layer,boolean changed,float progress){
        boolean resized=panelW!=layer.getWidth() || panelH!=layer.getHeight();
        panelW=layer.getWidth();panelH=layer.getHeight();
        boolean shaders=GLContext.getCapabilities().OpenGL20;
        int old=shaders?glGetInteger(GL_CURRENT_PROGRAM):0;
        int unit=glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        glPushAttrib(GL_ALL_ATTRIB_BITS);glPushMatrix();
        try{
            if(shaders)glUseProgram(0);
            glTranslatef((float)left/guiScale,(float)top/guiScale,0);
            glScalef(scale/guiScale,scale/guiScale,1);
            glDisable(GL_DEPTH_TEST);glDepthMask(false);glDisable(GL_LIGHTING);glDisable(GL_ALPHA_TEST);
            glDisable(GL_CULL_FACE);glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);
            glEnable(GL_TEXTURE_2D);glColor4f(1,1,1,1);
            if(!disabled){
                try{
                    if(!shaders)throw new IllegalStateException("GLSL unavailable");
                    blur(left,top,sw,sh,scale);
                }catch(RuntimeException error){
                    disabled=true;System.err.println("Nebula blur disabled: "+error);return;
                }
            }
            if(ink==0){ink=texture();resized=true;}
            glBindTexture(GL_TEXTURE_2D,ink);
            if(resized){glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,panelW,panelH,0,GL_RGBA,GL_UNSIGNED_BYTE,(ByteBuffer)null);changed=true;}
            glBindTexture(GL_TEXTURE_2D,ink);
            if(changed){
                if(pixels==null || pixels.capacity()<panelW*panelH*4)pixels=BufferUtils.createByteBuffer(panelW*panelH*4);
                pixels.clear();
                int[] data=((java.awt.image.DataBufferInt)layer.getRaster().getDataBuffer()).getData();
                pixels.asIntBuffer().put(data);
                glTexSubImage2D(GL_TEXTURE_2D,0,0,0,panelW,panelH,GL12.GL_BGRA,GL12.GL_UNSIGNED_INT_8_8_8_8_REV,pixels);
            }
            quad(1,1);
            if(pink)return;
            glDisable(GL_TEXTURE_2D);glEnable(GL_LINE_SMOOTH);
            glColor4f(.99f,.39f,.94f,1);glLineWidth(Math.max(1,scale*NebulaHud.HEADER_SCALE*2.7f));
            float center=NebulaHud.RING_CENTER*NebulaHud.HEADER_SCALE;
            float radius=NebulaHud.RING_RADIUS*NebulaHud.HEADER_SCALE;
            glBegin(GL_LINE_STRIP);
            for(int i=0;i<=80;i++){
                double a=i*progress*Math.PI/40;
                glVertex2d(center+radius*Math.sin(a),center-radius*Math.cos(a));
            }
            glEnd();
        }finally{
            if(shaders)glUseProgram(old);
            glPopMatrix();glPopAttrib();GL13.glActiveTexture(unit);
        }
    }
}




