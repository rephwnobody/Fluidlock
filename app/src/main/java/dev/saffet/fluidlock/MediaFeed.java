package dev.saffet.fluidlock;
import android.content.Context;
import android.media.MediaMetadata;
import android.media.session.*;
import android.graphics.Bitmap;
import android.os.SystemClock;
import java.util.List;

final class MediaFeed {
    record Snapshot(MediaController controller,String title,String artist,Bitmap art,long position,long duration,boolean playing,long actions) {
        String key(){return controller==null?"":controller.getPackageName()+":"+controller.getSessionToken().hashCode();}
        static Snapshot empty(){return new Snapshot(null,"","",null,0,0,false,0);}
        boolean exists(){return controller!=null;}
    }

    static Snapshot read(Context c,boolean reveal,boolean artwork) {
        try {
            MediaSessionManager mgr=c.getSystemService(MediaSessionManager.class);
            List<MediaController> sessions=mgr.getActiveSessions(null);
            MediaController best=null; PlaybackState state=null;
            for(MediaController candidate:sessions){
                PlaybackState s=candidate.getPlaybackState();
                if(s==null)continue;
                int st=s.getState();
                if(st==PlaybackState.STATE_PLAYING){state=s;best=candidate;break;}
                if(best==null && (st==PlaybackState.STATE_PAUSED||st==PlaybackState.STATE_BUFFERING)){state=s;best=candidate;}
            }
            if(best==null)return Snapshot.empty();
            MediaMetadata m=best.getMetadata();
            boolean playing=state.getState()==PlaybackState.STATE_PLAYING;
            long position=state.getPosition();
            if(playing && position>=0 && state.getLastPositionUpdateTime()>0)
                position+=(long)((SystemClock.elapsedRealtime()-state.getLastPositionUpdateTime())*state.getPlaybackSpeed());
            long duration=m==null?0:Math.max(0,m.getLong(MediaMetadata.METADATA_KEY_DURATION));
            Bitmap art=null; String title="Müzik", artist="";
            if(m!=null && reveal){
                title=shortText(m.getString(MediaMetadata.METADATA_KEY_TITLE),"Müzik");
                artist=shortText(m.getString(MediaMetadata.METADATA_KEY_ARTIST),"");
                if(artwork){art=m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);if(art==null)art=m.getBitmap(MediaMetadata.METADATA_KEY_ART);}
            }
            return new Snapshot(best,title,artist,art,Math.max(0,position),duration,playing,state.getActions());
        } catch(RuntimeException e){return Snapshot.empty();}
    }
    static String shortText(String s,String fallback){
        return s==null||s.isBlank()?fallback:s.replace('\n',' ').replace('\r',' ').substring(0,Math.min(120,s.length()));
    }
    static boolean supports(Snapshot s,long action){return (s.actions()&action)!=0;}
    static void action(Snapshot s,int which,long position){
        if(!s.exists())return;
        try {
            var ctl=s.controller().getTransportControls();
            switch(which){
                case 0 -> {if(supports(s,PlaybackState.ACTION_SKIP_TO_PREVIOUS))ctl.skipToPrevious();}
                case 1 -> {
                    if(s.playing() && supports(s,PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY_PAUSE))ctl.pause();
                    else if(!s.playing() && supports(s,PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PLAY_PAUSE))ctl.play();
                }
                case 2 -> {if(supports(s,PlaybackState.ACTION_SKIP_TO_NEXT))ctl.skipToNext();}
                case 3 -> {if(supports(s,PlaybackState.ACTION_SEEK_TO))ctl.seekTo(Math.max(0,Math.min(position,s.duration())));}
            }
        } catch(RuntimeException ignored) {}
    }
}
