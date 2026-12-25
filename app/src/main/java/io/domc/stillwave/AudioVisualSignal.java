package io.domc.stillwave;

/** Read-only, app-local visual energy, NOT a sample of the final Android/device mix. */
public final class AudioVisualSignal {
    private AudioVisualSignal(){}
    public static final Frame SILENT=Frame.SILENT;
    public static final class Frame {
        public static final Frame SILENT=new Frame(0,0,0,0);
        public final float rms,low,high,peak;
        public Frame(float rms,float low,float high,float peak){
            this.rms=unit(rms);this.low=unit(low);this.high=unit(high);this.peak=unit(peak);
        }
        private static float unit(float x){return x>0?Math.min(1,x):0;}
    }

    /** Service-looper accumulator. Energy adds without assuming identical phase. Peak is an upper
     * estimate. Fixed display sensitivities make the deliberately quiet sources visible, while
     * preserving the relationship to the actual per-track gain below visual saturation. */
    static final class Mix {
        private float energy,bass,treble,crest;
        void clear(){energy=bass=treble=crest=0;}
        void add(float rms,float low,float high,float peak,float gain){
            float r=rms*gain,l=low*gain,h=high*gain;
            energy+=r*r;bass+=l*l;treble+=h*h;crest+=peak*gain;
        }
        Frame frame(){
            if(!(crest>0))return SILENT;
            return new Frame(48*(float)Math.sqrt(energy),58*(float)Math.sqrt(bass),
                96*(float)Math.sqrt(treble),18*crest);
        }
    }

    /** One writer (PCM thread), any number of lock-free observers. No PCM escapes this tap. */
    static final class Meter {
        // One-pole 220 Hz low-pass and complementary 1.8 kHz high-pass, 24 kHz stereo.
        private static final float BASS=.05596954f,TREBLE=.37577157f;
        private float bassL,bassR,lpL,lpR;
        private long filterEpoch=Long.MIN_VALUE;
        private static final class Reading {
            final long epoch,time,frames;final float rms,low,high,peak;
            Reading(long epoch,long time,long frames,float rms,float low,float high,float peak){
                this.epoch=epoch;this.time=time;this.frames=frames;this.rms=rms;this.low=low;this.high=high;this.peak=peak;
            }
        }
        private volatile Reading latest;
        void accept(short[] pcm,int offset,int accepted,long epoch,long time){
            if(accepted==0)return;
            if(filterEpoch!=epoch){bassL=bassR=lpL=lpR=0;filterEpoch=epoch;}
            float squares=0,low=0,high=0,peak=0;
            for(int j=offset,end=offset+accepted;j<end;j+=2){
                float l=pcm[j]*(1f/32768),r=pcm[j+1]*(1f/32768);
                bassL+=BASS*(l-bassL);bassR+=BASS*(r-bassR);
                lpL+=TREBLE*(l-lpL);lpR+=TREBLE*(r-lpR);
                float hl=l-lpL,hr=r-lpR;
                squares+=l*l+r*r;low+=bassL*bassL+bassR*bassR;high+=hl*hl+hr*hr;
                peak=Math.max(peak,Math.max(Math.abs(l),Math.abs(r)));
            }
            Reading last=latest;
            long frames=(last==null||last.epoch!=epoch?0:last.frames)+(peak>0?accepted/2:0);
            latest=new Reading(epoch,time,frames,(float)Math.sqrt(squares/accepted),(float)Math.sqrt(low/accepted),
                (float)Math.sqrt(high/accepted),peak);
        }
        // The stats observer runs on the service looper. Consume only actual non-silent
        // samples accepted in this gain epoch. A stalled writer cannot advance the counter.
        private long observedEpoch=Long.MIN_VALUE,observedFrames;
        long pollFrames(long epoch,long now,float gain){
            Reading r=latest;
            if(observedEpoch!=epoch){observedEpoch=epoch;observedFrames=0;}
            if(r==null||r.epoch!=epoch)return 0;
            long count=r.frames-observedFrames;observedFrames=r.frames;
            return gain>0&&now>=r.time&&now-r.time<420?count:0;
        }
        void addTo(Mix mix,long epoch,long now,float gain){
            Reading reading=latest;
            if(gain<=0||reading==null||reading.epoch!=epoch)return;
            // Keep normal short native buffering stable. Failed/backpressured devices cannot
            // keep the picture moving indefinitely even before the transport reports a fault.
            long age=Math.max(0,now-reading.time);
            if(age>=420)return;
            float fresh=age<=110?1:(420-age)/310f;
            mix.add(reading.rms,reading.low,reading.high,reading.peak,gain*fresh);
        }
    }
}
