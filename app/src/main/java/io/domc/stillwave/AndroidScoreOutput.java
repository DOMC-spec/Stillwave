package io.domc.stillwave;

import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Process;

/** Native sink. Same media attributes and route as the app's recorded layers. */
final class AndroidScoreOutput implements MusicStream.Sink {
    private final AudioTrack track;
    AndroidScoreOutput(){
        try{Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO);}catch(SecurityException ignored){}
        int channels=AudioFormat.CHANNEL_OUT_STEREO,encoding=AudioFormat.ENCODING_PCM_16BIT;
        int min=AudioTrack.getMinBufferSize(EndlessScore.RATE,channels,encoding);
        if(min<=0)throw new IllegalStateException("Unsupported music output format");
        track=new AudioTrack.Builder().setAudioAttributes(MixerEngine.ATTRIBUTES)
            .setAudioFormat(new AudioFormat.Builder().setEncoding(encoding).setSampleRate(EndlessScore.RATE)
                .setChannelMask(channels).build())
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(Math.max(min,MusicStream.FRAMES*4*3)).build();
        if(track.getState()!=AudioTrack.STATE_INITIALIZED){track.release();throw new IllegalStateException("Music output unavailable");}
    }
    public void start(){track.play();}
    public void pause(){track.pause();}
    public void gain(float v){if(track.setVolume(v)!=AudioTrack.SUCCESS)throw new IllegalStateException("Music gain unavailable");}
    public int write(short[] pcm,int off,int n){return track.write(pcm,off,n,AudioTrack.WRITE_NON_BLOCKING);}
    public void close(){track.release();}
}
