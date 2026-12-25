package io.domc.stillwave;

import java.util.*;
import java.util.zip.CRC32;

/** Black-box diagnostics for streamed output. No captured samples are retained or published. */
public final class LongScoreProbe {
  static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
  static long scan(long seed,boolean wake){
    final int rate=EndlessScore.RATE, minutes=12;
    EndlessScore score=new EndlessScore(seed,wake);
    Random chunks=new Random(92017);
    short[] buf=new short[4096];
    Set<Long> epochs=new HashSet<>();
    long energy=0,mono=0,side=0,total=0;
    int peak=0,leap=0,lastL=0,lastR=0;
    for(int second=0;second<60*minutes;second++){
      if(second%137==0)score.scene(new String[]{"sleep","nature","focus","relax"}[(second/137)%4]);
      CRC32 crc=new CRC32();
      long sse=0;
      for(int remaining=rate;remaining>0;){
        int frames=Math.min(remaining,1+chunks.nextInt(2048));
        score.render(buf,frames);
        for(int i=0;i<frames;i++){
          int l=buf[2*i],r=buf[2*i+1];
          peak=Math.max(peak,Math.max(Math.abs(l),Math.abs(r)));
          leap=Math.max(leap,Math.max(Math.abs(l-lastL),Math.abs(r-lastR)));
          lastL=l;lastR=r;
          long e=(long)l*l+(long)r*r;
          energy+=e;sse+=e;mono+=(long)(l+r)*(l+r);side+=(long)(l-r)*(l-r);total+=2;
          crc.update(l);crc.update(l>>>8);crc.update(r);crc.update(r>>>8);
        }
        remaining-=frames;
      }
      check(sse>1e5,"unexpected silent second "+second);
      check(epochs.add(crc.getValue()),"identical 1-second PCM segment: "+second);
    }
    check(peak>200&&peak<.12*32768,"score absent or exceeds advertised budget: "+peak);
    check(leap<.035*32768,"impulse-like adjacent sample jump: "+leap);
    check(mono/(2.*energy)>.40,"destructive mono downmix");
    check(side/(2.*energy)>.0005,"stereo cue absent");
    System.out.printf(Locale.ROOT,"seed=%d %s %d different seconds; peak %.5f, max step %.5f, RMS %.5f FS, mono-energy ratio %.4f%n",seed,wake?"wake":"sleep",epochs.size(),peak/32768.,leap/32768.,Math.sqrt(energy/(double)total)/32768.,mono/(2.*energy));
    long fingerprint=0;for(long c:epochs)fingerprint+=c;return fingerprint;
  }
  public static void main(String[] args){
    long s=scan(8972219L,false),w=scan(8972219L,true),b=scan(823L,false);
    check(s!=w&&s!=b,"identical score across modes/seeds");
  }
}
