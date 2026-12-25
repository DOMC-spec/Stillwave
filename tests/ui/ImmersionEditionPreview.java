package io.domc.stillwave;

import java.awt.*;
import java.awt.image.*;
import java.io.*;
import java.nio.file.*;
import javax.imageio.ImageIO;

/** Production geometry + production music lane + its actual per-block energy tap. No recorded
 * phone screen, external audio, manually programmed beat/light cues or external generator. */
final class ImmersionEditionPreview {
    static final int RATE=24000,FPS=30,SECONDS=14,W=480,H=854,N=RATE/FPS;
    final short[] pcm=new short[2*N];final byte[] bytes=new byte[4*N];
    final AudioVisualSignal.Frame[] energy=new AudioVisualSignal.Frame[SECONDS*FPS];
    void soundtrack(Path raw)throws IOException{
        SceneScore score=new SceneScore(905432L,false);score.scene("focus",false);score.activity(1f,false,92);
        for(int i=0;i<60;i++)score.render(pcm,N);
        AudioVisualSignal.Meter meter=new AudioVisualSignal.Meter();AudioVisualSignal.Mix mix=new AudioVisualSignal.Mix();
        try(OutputStream out=new BufferedOutputStream(Files.newOutputStream(raw))){
            for(int i=0;i<energy.length;i++){
                score.render(pcm,N);
                for(int j=0;j<N;j++){
                    int frame=i*N+j;float fade=Math.min(1,Math.min(frame/(float)(RATE*.32),(SECONDS*RATE-1-frame)/(float)(RATE*.85)));
                    fade=fade*fade*(3-2*fade);
                    for(int ch=0;ch<2;ch++){
                        int k=2*j+ch;
                        pcm[k]=(short)Math.round(pcm[k]*fade);
                        bytes[2*k]=(byte)pcm[k];bytes[2*k+1]=(byte)(pcm[k]>>>8);
                    }
                }
                out.write(bytes);long now=Math.round(1000.*i/FPS);
                meter.accept(pcm,0,pcm.length,1,now);mix.clear();meter.addTo(mix,1,now,.53f);energy[i]=mix.frame();
            }
        }
    }
    void render(Path out,Path raw,boolean print)throws Exception{
        String name=print?"Stillwave-15-Print":"Stillwave-15-Cloth";
        Process encoder=new ProcessBuilder("ffmpeg","-v","error","-nostdin","-y","-f","rawvideo","-pix_fmt","bgr24",
            "-s",W+"x"+H,"-r",""+FPS,"-i","pipe:0","-f","s16le","-ar",""+RATE,"-ac","2","-i",raw.toString(),
            "-c:v","libx264","-preset","fast","-threads","2","-crf","23","-pix_fmt","yuv420p",
            "-c:a","aac","-b:a","96k","-af","volume=6dB","-movflags","+faststart",out.resolve(name+".mp4").toString())
            .redirectError(ProcessBuilder.Redirect.INHERIT).start();
        BufferedImage image=new BufferedImage(W,H,BufferedImage.TYPE_3BYTE_BGR);
        Graphics2D g=image.createGraphics();g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        ImmersionArt a=new ImmersionArt(MixProfile.KEYS);MixProfile profile=new MixProfile();profile.usePreset("focus",true);
        a.update("focus",false,.8f,profile.baseLevels());a.printed(print);
        Font small=new Font(Font.SANS_SERIF,Font.PLAIN,15),title=new Font(Font.SANS_SERIF,Font.BOLD,22);
        try(OutputStream output=encoder.getOutputStream()){
            for(int i=0;i<energy.length;i++){
                float t=i/(float)FPS;
                // Same example interaction in both samples, separate from the music meter.
                if(i>=183&&i<=231){float u=(i-183)/48f;a.aim(.91f*u,-.67f*u);}
                if(i==232)a.release();
                AudioVisualSignal.Frame f=energy[i];a.advance(1f/FPS,f.rms,f.low,f.high,f.peak);
                g.drawImage(ImmersionArtTest.render(a,W,H,t),0,0,null);
                float caption=Math.max(0,Math.min(1,3.8f-t));float drag=Math.max(0,Math.min(Math.min((t-5.8f)*2,1),(8.6f-t)*2));
                if(caption>0){
                    g.setComposite(AlphaComposite.SrcOver.derive(caption));
                    g.setColor(new Color(22,21,29,203));g.fillRoundRect(11,10,285,58,14,14);
                    g.setColor(new Color(0xe4dfe2));g.setFont(title);g.drawString(print?"Печатный ритм":"Полотно",22,37);
                    g.setColor(new Color(0xc8bdc7));g.setFont(small);g.drawString("Stillwave  /  по звучащей дорожке",22,60);
                }
                if(drag>0){
                    g.setComposite(AlphaComposite.SrcOver.derive(drag));g.setColor(new Color(0xe4dfe2));g.setFont(small);
                    g.drawString(t<7.7f?"Демонстрация жеста: сдвиг":"Отпускание",22,H-22);
                }
                g.setComposite(AlphaComposite.SrcOver);
                if(i==143)ImageIO.write(image,"png",out.resolve(name+".png").toFile());
                output.write(((DataBufferByte)image.getRaster().getDataBuffer()).getData());
            }
        }finally{g.dispose();}
        if(encoder.waitFor()!=0)throw new IOException("Unable to encode "+name);
    }
    public static void main(String[] args)throws Exception{
        Path out=Paths.get(args[0]);Files.createDirectories(out);Path raw=Files.createTempFile("stillwave-preview-",".s16le");
        try{ImmersionEditionPreview p=new ImmersionEditionPreview();p.soundtrack(raw);p.render(out,raw,false);p.render(out,raw,true);}
        finally{Files.deleteIfExists(raw);}
    }
}
