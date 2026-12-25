package io.domc.stillwave;
import java.io.*;import java.util.*;import java.util.zip.CRC32;
/** Independent public-boundary probes; no access to fields or renderer internals. */
public final class ProfilePCM{
 static final int HZ=24000;static final long[] SEEDS={3817L,-2004318072L,0x1267acef21213711L};
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);}
 static void legacy(long seed,String id,boolean wake,File dir)throws Exception{
  SceneScore p=new SceneScore(seed,wake);LegacyOracle old=new LegacyOracle(seed,wake);
  boolean deep=!id.equals("sleep")||wake;p.scene(id,deep);old.scene(id);
  short[] a=new short[6302],b=a.clone();Random r=new Random(9098);long tested=0;
  boolean keep=id.equals("sleep");byte[] bytes=new byte[a.length*2];
  try(OutputStream stream=keep?new BufferedOutputStream(new FileOutputStream(new File(dir,wake?"Wake.s16":"A.s16"))):OutputStream.nullOutputStream()){
  for(int s=0;s<120;s++)for(int rem=HZ;rem>0;){int n=Math.min(rem,1+r.nextInt(3151));p.render(a,n);old.render(b,n);ok(Arrays.equals(a,b),"legacy mismatch "+id+"/"+wake+"@"+tested);tested+=n;rem-=n;
  if(keep){for(int i=0;i<2*n;i++){bytes[2*i]=(byte)a[i];bytes[2*i+1]=(byte)(a[i]>>8);}stream.write(bytes,0,n*4);}}}
  System.out.println("Legacy reference exact: "+id+"/wake="+wake+"/seed="+seed+" frames="+tested);
 }
 static final class Event {int f;String scene;boolean deep;Event(int f,String scene,boolean deep){this.f=f;this.scene=scene;this.deep=deep;}}
 static List<Event> timeline(boolean switches){List<Event> a=new ArrayList<>();a.add(new Event(0,"sleep",true));if(switches){Random r=new Random(11931);int t=9*HZ+191;for(int k=0;k<117;k++){
   a.add(new Event(t,k%9==6?"relax":k%11==5?"nature":"sleep",(k&1)==0));t+=1+r.nextInt((k%6+1)*HZ/4);
 } a.add(new Event(t,"sleep",false));a.add(new Event(t+8*HZ,"sleep",true));}return a;}
 static long scan(long seed,int duration,boolean switches,File out)throws Exception{
  long begin=System.nanoTime();long e=0,center=0,side=0,count=0;double smallest=1;int peak=0,maxStep=0,pl=0,pr=0;Set<Long> seconds=new HashSet<>();List<Event> es=timeline(switches);int at=0,ev=0;
  short[] x=new short[4096],p=new short[322],cmp=new short[x.length];byte[] bytes=new byte[x.length*2];SceneScore score=new SceneScore(seed,false),uneven=new SceneScore(seed,false);Random cuts=new Random(9574);
  CRC32 fingerprint=new CRC32();
  try(OutputStream stream=out==null?OutputStream.nullOutputStream():new BufferedOutputStream(new FileOutputStream(out))){
  for(int s=0;s<duration;s++){long se=0;CRC32 crc=new CRC32();for(int rem=HZ;rem>0;){
    if(ev<es.size()&&at==es.get(ev).f){Event event=es.get(ev++);score.scene(event.scene,event.deep);uneven.scene(event.scene,event.deep);}
    int n=Math.min(rem,Math.min(2048,ev==es.size()?Integer.MAX_VALUE:es.get(ev).f-at));score.render(x,n);
    // Deliberately awkward variable cut sizes across score controls, and zero-frame deliveries.
    if(s<120){uneven.render(p,0);for(int i=0;i<n;){int c=Math.min(n-i,1+cuts.nextInt(161));uneven.render(p,c);System.arraycopy(p,0,cmp,i*2,c*2);i+=c;}
    for(int i=0;i<2*n;i++)if(x[i]!=cmp[i])throw new AssertionError("render partition affected PCM at "+(at+i/2));}
    for(int i=0;i<n;i++){int l=x[2*i],r=x[2*i+1];peak=Math.max(peak,Math.max(Math.abs(l),Math.abs(r)));maxStep=Math.max(maxStep,Math.max(Math.abs(l-pl),Math.abs(r-pr)));pl=l;pr=r;long power=(long)l*l+(long)r*r;se+=power;e+=power;center+=(long)(l+r)*(l+r);side+=(long)(l-r)*(l-r);count+=2;
      bytes[4*i]=(byte)l;bytes[4*i+1]=(byte)(l>>8);bytes[4*i+2]=(byte)r;bytes[4*i+3]=(byte)(r>>8);}
    crc.update(bytes,0,n*4);fingerprint.update(bytes,0,n*4);if(s<120)stream.write(bytes,0,4*n);rem-=n;at+=n;
  }if(s>=5)smallest=Math.min(smallest,Math.sqrt(se/(2.0*HZ))/32768);ok(seconds.add(crc.getValue()),"Repeated PCM second @"+s);}}
  ok(peak<=3932&&maxStep<1147&&smallest>.001&&center/(2.*e)>.48&&side/(2.*e)>.0005,"level / discontinuity / stereo failure: "+peak+"/"+maxStep+"/"+smallest+" / "+center/(2.*e));
  System.out.printf(Locale.US,"seed=%d mode=%s uniqueSeconds=%d targetChanges=%d peak=%.6f step=%.6f rms=%.6f lowestPost5secRMS=%.6f monoFraction=%.5f sideFraction=%.5f elapsedHostSec=%.2f CRC32=%08x%n",seed,switches?"retarget":"deep",seconds.size(),ev,peak/32768.,maxStep/32768.,Math.sqrt(e/(double)count)/32768.,smallest,center/(2.*e),side/(2.*e),(System.nanoTime()-begin)/1e9,fingerprint.getValue());return fingerprint.getValue();
 }
 static void fade(long seed){
  SceneScore p=new SceneScore(seed,false);DeepSleepScore b=new DeepSleepScore(seed);LegacyOracle a=new LegacyOracle(seed,false);p.scene("sleep",true);a.scene("sleep");
  int hop=1200;short[] x=new short[hop*2],left=x.clone(),right=x.clone();for(int k=0;k<200;k++){p.render(x,hop);b.render(right,hop);ok(Arrays.equals(x,right),"fresh Sleep is not selected B");}
  int t=0;boolean deep=false;double w=1,min=1,max=0;double lastMid=-1,firstFlat=-1;
  for(int k=0;k<112;k++){p.scene("sleep",deep);p.render(x,hop);b.render(right,hop);a.render(left,hop);double n=0,d=0;
   for(int i=0;i<x.length;i++){int diff=right[i]-left[i];n+=(x[i]-left[i])*(double)diff;d+=diff*(double)diff;}
   double v=n/d;ok(v<=w+.002&&Math.abs(v-w)<.028,"B→A fade gain jumped "+w+"→"+v);w=v;if(w>.002&&w<.998)lastMid=(k+.5)*.05;
   if(firstFlat<0&&Arrays.equals(x,left))firstFlat=k*.05;
   if(k==48)ok(w>.3&&w<.7,"No intermediate fade "+w);
  }ok(firstFlat>=4&&firstFlat<=6,"Incorrect endpoint "+firstFlat);System.out.printf(Locale.US,"Direct PCM fade: starts from selected B, B→A measured monotonic, no >.028/50ms gain jumps, last intermediate window %.3fs, first sample-identical Classic window %.3fs.%n",lastMid,firstFlat);
 }
 public static void main(String[] args)throws Exception{File dir=new File(args[0]);Set<Long> hashes=new HashSet<>();for(long seed:SEEDS)ok(hashes.add(scan(seed,120,false,new File(dir,"B"+seed+".s16"))),"duplicate seed");scan(SEEDS[0],120,true,new File(dir,"X.s16"));scan(0x7f00aa55L,1200,false,null);for(String s:new String[]{"sleep","relax","focus","nature"})legacy(SEEDS[0],s,false,dir);legacy(SEEDS[0],"sleep",true,dir);fade(SEEDS[0]);}
}
