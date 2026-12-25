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
    private static final String[] IDS={"focus","relax","sleep","nature","dawn"};
    private static final String[] TITLES={"Фокус","Отдых","Сон","Природа","Пробуждение"};
    private static final int PAPER=0x14151a, INK=0xe6e1dd, MUTED=0xaaa6ad;
    private static final Font TITLE=new Font(Font.SANS_SERIF,Font.BOLD,22);
    private static final Font LABEL=new Font(Font.SANS_SERIF,Font.PLAIN,14);
    private static final Font SMALL=new Font(Font.SANS_SERIF,Font.PLAIN,12);
    private final ImmersionArt[] arts=new ImmersionArt[IDS.length];
    ImmersionPreview(){
        for(int i=0;i<IDS.length;i++){
            boolean wake=i==4;
            MixProfile p=new MixProfile();
            if(wake)p.useWake("relax",null,.55f);else p.usePreset(IDS[i],true);
            arts[i]=new ImmersionArt(MixProfile.KEYS);arts[i].update(p.scene,wake,.85f,p.baseLevels());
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
        BufferedImage portrait=new BufferedImage(1020,890,BufferedImage.TYPE_INT_RGB);
        BufferedImage landscape=new BufferedImage(830,1080,BufferedImage.TYPE_INT_RGB);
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
        final int fps=28,w=960,h=540;
        Process encoder=new ProcessBuilder("ffmpeg","-v","error","-y","-f","rawvideo","-pix_fmt","bgr24",
                "-s",w+"x"+h,"-r",""+fps,"-i","pipe:0","-an","-c:v","libx264","-threads","2","-crf","20",
                "-pix_fmt","yuv420p","-movflags","+faststart",out.resolve("stillwave-immersion-1.3.mp4").toString())
                .redirectError(ProcessBuilder.Redirect.INHERIT).start();
        BufferedImage image=new BufferedImage(w,h,BufferedImage.TYPE_3BYTE_BGR);
        Graphics2D g=paper(image);title(g,"Четыре сцены  ·  рендер на компьютере, без звука");
        for(int i=0;i<4;i++)label(g,TITLES[i],16+i*236,94,LABEL,INK);
        try(OutputStream output=encoder.getOutputStream()){
            for(int n=0;n<fps*5;n++){
                for(int i=0;i<4;i++)g.drawImage(ImmersionArtTest.render(arts[i],222,414,6f+n/(float)fps),16+i*236,105,null);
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
