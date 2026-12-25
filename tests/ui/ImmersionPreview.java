package io.domc.stillwave;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.io.File;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Optional silent host contact proofs. Uses the same Ink geometry with the real scene
 * presets; frames are vector renders, never described as screenshots or device data. */
final class ImmersionPreview{
    private static final String[] IDS={"focus","relax","sleep","nature","dawn","walk"};
    private static final String[] TITLES={"Фокус","Отдых","Сон","Природа","Пробуждение","Прогулка"};
    private static final int PAPER=0x14151a, INK=0xe6e1dd, MUTED=0xaaa6ad;
    private static final Font TITLE=new Font(Font.SANS_SERIF,Font.BOLD,22);
    private static final Font LABEL=new Font(Font.SANS_SERIF,Font.PLAIN,14);
    private static final Font SMALL=new Font(Font.SANS_SERIF,Font.PLAIN,12);
    private final ImmersionArt[] arts=new ImmersionArt[IDS.length];
    ImmersionPreview(){
        for(int i=0;i<IDS.length;i++){
            boolean wake=i==4;
            MixProfile p=new MixProfile();
            if(!(wake?p.useWake("relax",null,.55f):p.usePreset(IDS[i],true)))throw new IllegalStateException("Missing preview preset: "+IDS[i]);
            arts[i]=new ImmersionArt(MixProfile.KEYS);arts[i].update(IDS[i],wake,.85f,p.baseLevels());
        }
    }
    private static Graphics2D paper(BufferedImage image){
        Graphics2D g=image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(PAPER));g.fillRect(0,0,image.getWidth(),image.getHeight());return g;
    }
    private static void label(Graphics2D g,String value,int x,int y,Font font,int color){
        g.setFont(font);g.setColor(new Color(color));g.drawString(value,x,y);
    }
    private static void title(Graphics2D g,String sub){
        label(g,"Stillwave   /   Погружение",16,33,TITLE,INK);
        label(g,sub,16,56,SMALL,MUTED);
    }
    private void sheets(Path out)throws Exception{
        BufferedImage portrait=new BufferedImage(1220,890,BufferedImage.TYPE_INT_RGB);
        BufferedImage landscape=new BufferedImage(830,1280,BufferedImage.TYPE_INT_RGB);
        Graphics2D p=paper(portrait),l=paper(landscape);
        title(p,"Вертикальный формат  ·  рендер на компьютере, не снимки с телефона");
        title(l,"Горизонтальный формат  ·  рендер на компьютере, не снимки с телефона");
        for(int j=0;j<2;j++)for(int i=0;i<IDS.length;i++){
            int t=j==0?2:10,x=16+i*200,y=107+j*393,lx=16+j*404,ly=96+i*195;
            String suffix=j==0?"":"-t10";
            BufferedImage a=ImmersionArtTest.render(arts[i],360,760,t);
            BufferedImage b=ImmersionArtTest.render(arts[i],760,360,t);
            ImageIO.write(a,"png",out.resolve(IDS[i]+"-portrait"+suffix+".png").toFile());
            ImageIO.write(b,"png",out.resolve(IDS[i]+"-landscape"+suffix+".png").toFile());
            // Render at each final cell's exact dimensions, retaining sharp engravings.
            p.drawImage(ImmersionArtTest.render(arts[i],190,350,t),x,y,null);
            label(p,TITLES[i]+"  /  "+t+" с",x,y-9,LABEL,INK);
            l.drawImage(ImmersionArtTest.render(arts[i],392,166,t),lx,ly,null);
            label(l,TITLES[i]+"  /  "+t+" с",lx,ly-8,LABEL,INK);
        }
        p.dispose();l.dispose();
        ImageIO.write(portrait,"png",out.resolve("contact-portrait.png").toFile());
        ImageIO.write(landscape,"png",out.resolve("contact-landscape.png").toFile());
        arts[2].night(true);
        ImageIO.write(ImmersionArtTest.render(arts[2],360,760,6),"png",out.resolve("sleep-night.png").toFile());
        arts[2].night(false);
    }
    private void video(Path out)throws Exception{
        final int fps=30,w=960,h=576;
        Process encoder=new ProcessBuilder("ffmpeg","-v","error","-y","-f","rawvideo","-pix_fmt","bgr24",
                "-s",w+"x"+h,"-r",""+fps,"-i","pipe:0","-an","-c:v","libx264","-threads","2","-crf","20",
                "-pix_fmt","yuv420p","-movflags","+faststart",out.resolve("stillwave-immersion-1.4.mp4").toString())
                .redirectError(ProcessBuilder.Redirect.INHERIT).start();
        BufferedImage image=new BufferedImage(w,h,BufferedImage.TYPE_3BYTE_BGR);
        Graphics2D g=paper(image);label(g,"Stillwave    /    Погружение",24,36,TITLE,INK);
        label(g,"Рендер на компьютере · синтетический сигнал, без звука · не запись с телефона",24,59,LABEL,MUTED);
        label(g,"01    ПРОГУЛКА",24,93,SMALL,INK);
        label(g,"02    ФОКУС",548,93,SMALL,INK);
        label(g,"03    ОТДЫХ",548,312,SMALL,INK);
        String[] channels={"RMS","НИЗ","ВЕРХ","ПИК"};float[] f=new float[4];
        int[] bands={0xd5ad7f,0x68b4ad,0xb296c5,0xd18d81};
        try(OutputStream output=encoder.getOutputStream()){
            for(int n=0;n<fps*6;n++){
                float t=n/(float)fps;double beat=(t*1.72)%1,attack=Math.exp(-5*beat);
                f[0]=(float)(.085+.24*attack+.1*(1+Math.sin(1.13*t)));
                f[1]=(float)(.04+.64*attack);
                f[2]=(float)(.05+.47*Math.pow(.5+.5*Math.sin(6.6*t+.4),4));
                f[3]=(float)(.13+.66*attack);
                for(int id:new int[]{5,0,1})arts[id].advance(1f/fps,f[0],f[1],f[2],f[3]);
                if(n>=45&&n<100)arts[5].aim((n-45)/65f,-(n-45)/80f);
                if(n==103){arts[5].aim(0,0);arts[5].ripple(.64f,.41f);}
                g.drawImage(ImmersionArtTest.render(arts[5],508,412,t),24,103,null);
                g.drawImage(ImmersionArtTest.render(arts[0],388,188,t),548,103,null);
                g.drawImage(ImmersionArtTest.render(arts[1],388,192,t),548,323,null);
                g.setColor(new Color(PAPER));g.fillRect(0,516,w,h-516);
                label(g,n<45?"Поток":n<103?"Жест: сдвиг узора":n<150?"Касание: волна и возврат":"Поток",24,549,LABEL,INK);
                for(int ch=0;ch<4;ch++){
                    int x=280+ch*161;
                    label(g,channels[ch],x,547,SMALL,MUTED);g.setColor(new Color(0x302f38));g.fillRoundRect(x+48,537,82,9,8,8);
                    g.setColor(new Color(bands[ch]));g.fillRoundRect(x+48,537,Math.round(82*f[ch]),9,8,8);
                }
                output.write(((DataBufferByte)image.getRaster().getDataBuffer()).getData());
            }
        }finally{g.dispose();}
        if(encoder.waitFor()!=0)throw new IllegalStateException("ffmpeg could not finish silent preview");
    }
    public static void main(String[] args)throws Exception{
        Path out=new File(args[0]).toPath();Files.createDirectories(out);
        ImmersionPreview p=new ImmersionPreview();p.sheets(out);
        if(args.length>1&&"--video".equals(args[1]))p.video(out);
    }
}
