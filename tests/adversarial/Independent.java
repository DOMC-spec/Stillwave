package io.domc.stillwave;
import java.util.*;
public class Independent {
  static final int CHANNELS=18;
  static final Random r=new Random(104391);
  static final String[] scenes={"focus","relax","sleep","nature"};
  static void ck(boolean ok,String m){if(!ok)throw new AssertionError(m);}
  static void near(float v,float w){ck(Math.abs(v-w)<.00001f,v+" vs "+w);}
  static float rv(){int x=r.nextInt(5);return x==0?0:x==1?1:r.nextFloat();}
  static float[] values(){float[] v=new float[CHANNELS];for(int i=0;i<CHANNELS;i++)v[i]=rv();return v;}
  static String scene(){return scenes[r.nextInt(4)];}
  static void ratio(){
    MixProfile p=new MixProfile();float[] v=new float[CHANNELS];v[4]=.03f;v[1]=.04f;p.apply("sleep",v);p.adaptive=true;
    float[] real=p.levels(22);BalanceAxes a=new BalanceAxes();a.sync(real[4],real[1],0,0);
    int expected=Math.round(100f*real[1]/(real[4]+real[1]));
    ck(a.x()==expected,"Saved 3% white, 4% ocean, night: white="+real[4]+" ocean="+real[1]+" actual X="+a.x()+" expected="+expected);
  }
  static void fuzz(){
    MixProfile p=new MixProfile();GainRamp g=new GainRamp(CHANNELS);BalanceAxes a=new BalanceAxes();long n=0;
    for(int k=0;k<100000;k++){long t=n+r.nextInt(24);n=t;int i=r.nextInt(CHANNELS);float f=rv();int hour=r.nextInt(24);int op=r.nextInt(10);float[] last=g.at(n).clone();float[] old=p.baseLevels();
      if(op==0){p.select(scene(),true);g.to(p.levels(hour),n,4000);}
      if(op==1){ck(p.set(i,f),"set");g.toLayer(i,f,n,160);for(int j=0;j<CHANNELS;j++)if(j!=i)near(p.baseLevels()[j],old[j]);}
      if(op==2){float[] custom=r.nextBoolean()?values():null;ck(p.useWake(scene(),custom,f),"wake");near(p.levels(hour)[7],f);near(p.levels(hour)[6],0);g.to(p.levels(hour),n,4000);}
      if(op==3){p.adaptive=!p.adaptive;g.to(p.levels(hour),n,4000);}
      if(op==4){float[] v=values();String sc=scene();MixPreset x=MixPreset.parse(MixPreset.encode(sc,v));ck(x.scene.equals(sc),"scene");for(int l=0;l<CHANNELS;l++)near(x.levels[l],Math.round(v[l]*100)/100f);p.apply(sc,x.levels);g.to(p.levels(hour),n,4000);}
      if(op==5){StringBuilder b=new StringBuilder("1|sleep|");float[] exp=new float[CHANNELS];for(int j=0;j<6;j++){int q=r.nextInt(101);if(j>0)b.append(",");b.append(q);exp[j]=q/100f;}MixPreset x=MixPreset.parse(b.toString());ck(Arrays.equals(exp,x.levels),"v1");ck(p.apply("sleep",x.levels),"apply v1");for(int h=0;h<24;h++){near(p.levels(h)[6],0);near(p.levels(h)[7],0);}g.to(p.levels(hour),n,4000);}
      if(op==6){float bad=new float[]{Float.NaN,Float.NEGATIVE_INFINITY,Float.POSITIVE_INFINITY,-.01f,1.01f,-1,2}[r.nextInt(7)];ck(!p.set(i,bad),"invalid");ck(!p.useWake(scene(),null,bad),"invalid wake");float[] v=values();v[i]=bad;ck(!p.apply("sleep",v),"bad mix");ck(Arrays.equals(old,p.baseLevels()),"invalid edit leaked");}
      if(op==7){float[] v=p.levels(hour);a.sync(v[4],v[1],v[6],v[7]);int x=a.x(),w=a.white(),o=a.ocean();a.wouldMoveY(r.nextInt(101));ck(a.x()==x&&a.white()==w&&a.ocean()==o,"Y changed X");int y=a.y();a.wouldMoveX(r.nextInt(101));ck(a.y()==y,"X changed Y");}
      if(op==8){a.sync(Float.NaN,Float.POSITIVE_INFINITY,Float.NEGATIVE_INFINITY,Float.NaN);ck(a.x()==50&&a.y()==0,"nonfinite");}
      if(op==9){float[] v=p.baseLevels();v[0]=!Float.isNaN(v[0])?Float.NaN:1;ck(Arrays.equals(old,p.baseLevels()),"exposed backing store");}
      float[] now=g.at(n);for(int j=0;j<CHANNELS;j++){near(now[j],last[j]);ck(Float.isFinite(now[j])&&now[j]>=0&&now[j]<=1,"ramp");}
      boolean[] avail=new boolean[CHANNELS];for(int j=0;j<CHANNELS;j++)avail[j]=j%3!=0;float[] gains=p.gains(hour,avail);
      for(int j=0;j<CHANNELS;j++){ck(Float.isFinite(gains[j])&&gains[j]>=0&&gains[j]<=MixProfile.TRACK_GAIN,"gains");if(!avail[j])near(gains[j],0);}
    }
    String[] basics={"focus","relax","sleep","nature"}; String[] malformed={"","NaN","-1","101","1e3","1.5","9999999999999","Infinity","2|x"};
    for(int k=0;k<20000;k++){
       int len=new int[]{6,8,CHANNELS}[r.nextInt(3)],idx=r.nextInt(len);String[] fields=new String[len];
       for(int j=0;j<len;j++)fields[j]=j==idx?malformed[r.nextInt(malformed.length)]:Integer.toString(r.nextInt(101));
       ck(MixPreset.parse((len==6?"1":len==8?"2":"3")+"|"+basics[k%4]+"|"+String.join(",",fields))==null,"accepted malformed preset");
    }
    System.out.println("PASS: 20000 malformed v1/v2/v3 named mixes");
    System.out.println("PASS: seed 104391; 100000 contiguous randomized state/ramp operations over 18 channels.");
  }
  public static void main(String[] args){if(args.length==0)fuzz();else ratio();}
}
