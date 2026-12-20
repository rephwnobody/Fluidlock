package dev.saffet.fluidlock;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.media.session.PlaybackState;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.*;
import android.view.animation.*;
import android.widget.*;
import java.util.Date;
import java.util.Locale;

final class Surface extends LinearLayout {
    interface Handler{ void style(int style); }
    final ClockFace clock;
    final TextView date, pill, title, artist, position, badgeText;
    final ImageView art, badgeImage;
    final LinearLayout editor, expanded, controls;
    final SeekBar seek;
    final boolean preview;
    final Handler handler;
    final TextView previous,play,next;
    Bundle cfg;
    Bitmap glyphs, badge;
    MediaFeed.Snapshot media=MediaFeed.Snapshot.empty();
    String mode="", lastMediaKey="";
    private Bitmap previewArt;
    boolean open,editing,tracking;
    long stopwatchStart,stopwatchHeld,timerEnd;
    float dragY;
    float down;
    Surface(Context c,Bundle settings,boolean preview,Handler handler){
        super(c);
        this.preview=preview;this.handler=handler;this.cfg=settings;
        setOrientation(VERTICAL);setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        setClipChildren(false);setClipToPadding(false);setPadding(dp(8),dp(3),dp(8),dp(6));
        clock=new ClockFace(c);clock.setContentDescription("Saat stili");
        addView(clock,new LayoutParams(-1,dp(95)));
        date=text("",15,0xffffffff);addView(date,new LayoutParams(-1,dp(25)));
        editor=new LinearLayout(c);editor.setOrientation(VERTICAL);editor.setGravity(Gravity.CENTER);
        addView(editor,new LayoutParams(-1,-2));editor.setVisibility(GONE);
        TextView edHeader=text("Kilit ekranını düzenle",15,0xffffffff);
        editor.addView(edHeader,new LayoutParams(-1,dp(30)));
        LinearLayout row=new LinearLayout(c);row.setGravity(Gravity.CENTER);editor.addView(row,new LayoutParams(-1,dp(46)));
        for(int i=0;i<Config.STYLES.length;i++){
            final int style=i;
            TextView item=text(new String[]{"12:45","12 45","12:45","12:45"}[i],15,0xffffffff);
            item.setTypeface(Typeface.create(i==2?"serif":i==3?"monospace":"sans-serif",Typeface.NORMAL));
            item.setContentDescription(Config.STYLES[i]);row.addView(item,new LayoutParams(0,-1,1));
            item.setOnClickListener(v->{cfg.putInt("style",style);handler.style(style);showEditor(false);updateClock();});
        }
        setClockGestures();
        pill=text("",15,0xffffffff);pill.setPadding(dp(15),0,dp(15),0);
        pill.setSingleLine(true);pill.setEllipsize(TextUtils.TruncateAt.END);
        LayoutParams pillParams=new LayoutParams(-2,dp(44));pillParams.topMargin=dp(8);
        addView(pill,pillParams);pill.setOnClickListener(v->onPill());pill.setVisibility(GONE);
        expanded=new LinearLayout(c);expanded.setOrientation(VERTICAL);expanded.setGravity(Gravity.CENTER);
        LayoutParams ex=new LayoutParams(-1,-2);ex.topMargin=dp(7);
        addView(expanded,ex);expanded.setVisibility(GONE);
        art=new ImageView(c);art.setScaleType(ImageView.ScaleType.CENTER_CROP);art.setClipToOutline(true);
        LayoutParams a=new LayoutParams(-1,dp(154));a.bottomMargin=dp(8);expanded.addView(art,a);
        LinearLayout player=new LinearLayout(c);player.setOrientation(VERTICAL);player.setPadding(dp(10),dp(6),dp(10),dp(4));
        expanded.addView(player,new LayoutParams(-1,-2));
        title=text("",16,0xffffffff);title.setTypeface(Typeface.DEFAULT,Typeface.BOLD);player.addView(title,new LayoutParams(-1,dp(28)));
        artist=text("",12,0xffd0e7f2);player.addView(artist,new LayoutParams(-1,dp(19)));
        seek=new SeekBar(c);seek.setMax(1000);seek.setContentDescription("Parça konumu");
        player.addView(seek,new LayoutParams(-1,dp(24)));
        position=text("",11,0xffd0e7f2);player.addView(position,new LayoutParams(-1,dp(16)));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){tracking=true;}
            public void onProgressChanged(SeekBar s,int p,boolean u){}
            public void onStopTrackingTouch(SeekBar s){tracking=false;if(!preview)MediaFeed.action(media,3,media.duration()*s.getProgress()/1000);}
        });
        controls=new LinearLayout(c);controls.setGravity(Gravity.CENTER);
        player.addView(controls,new LayoutParams(-1,dp(39)));
        previous=control("⏮","Önceki parça",0);play=control("▶","Duraklat veya oynat",1);next=control("⏭","Sonraki parça",2);
        badgeImage=new ImageView(c);badgeImage.setScaleType(ImageView.ScaleType.FIT_CENTER);badgeImage.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(badgeImage,new LayoutParams(dp(25),dp(25)));badgeImage.setVisibility(GONE);
        badgeText=text("",23,0xffd8efff);badgeText.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(badgeText,new LayoutParams(dp(34),dp(34)));badgeText.setVisibility(GONE);
        apply(settings,null,null);
    }
    int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    TextView text(String s,int size,int color){
        TextView t=new TextView(getContext());t.setText(s);t.setTextColor(color);t.setTextSize(size);t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);t.setEllipsize(TextUtils.TruncateAt.END);return t;
    }
    TextView control(String icon,String label,int action){
        TextView t=text(icon,23,0xffffffff);t.setContentDescription(label);
        controls.addView(t,new LayoutParams(0,-1,1));
        t.setOnClickListener(v->{if(!preview)MediaFeed.action(media,action,0);});
        return t;
    }
    Glass glass(float radius){
        return new Glass(cfg.getInt("background"),cfg.getInt("accent"),dp(radius),cfg.getInt("strength"),
                Config.on(cfg,"glow"),Config.on(cfg,"glass"));
    }
    void apply(Bundle settings,Bitmap glyphs,Bitmap badge){
        cfg=new Bundle(settings);this.glyphs=glyphs;this.badge=badge;
        if(!Config.on(cfg,"editor"))showEditor(false);
        pill.setBackground(glass(24));editor.setBackground(glass(23));art.setBackground(glass(22));
        expanded.getChildAt(1).setBackground(glass(25));
        seek.setProgressTintList(ColorStateList.valueOf(cfg.getInt("accent")));
        seek.setThumbTintList(ColorStateList.valueOf(cfg.getInt("accent")));
        int b=cfg.getInt("badge");
        badgeImage.setImageBitmap(badge);badgeImage.setVisibility(b==3&&badge!=null?VISIBLE:GONE);
        badgeText.setText(b==1?"◉":"◎");badgeText.setVisibility(b==1||b==2?VISIBLE:GONE);
        updateClock();
    }
    void setClockGestures(){
        clock.setOnLongClickListener(v->{
            if(!Config.on(cfg,"editor")||Math.abs(dragY)>dp(10))return false;
            showEditor(!editing);return true;
        });
        clock.setOnTouchListener((v,e)->{
            if(!Config.on(cfg,"editor") && cfg.getInt("motion")==3)return false;
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN -> {down=e.getRawY();dragY=0;}
                case MotionEvent.ACTION_MOVE -> {
                    dragY=Math.max(-dp(28),Math.min(dp(42),(e.getRawY()-down)*.35f));
                    if(Math.abs(dragY)>dp(8)){v.cancelLongPress();if(cfg.getInt("motion")!=3)v.setTranslationY(dragY);}
                }
                case MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL -> {
                    if(cfg.getInt("motion")!=3) v.animate().translationY(open?-dp(8):0).setDuration(ms()).setInterpolator(interpolator()).start();
                    dragY=0;
                }
            }
            return false;
        });
    }
    void showEditor(boolean status){
        editing=status;editor.setVisibility(status?VISIBLE:GONE);
        if(status)setOpen(false);
    }
    void setOpen(boolean status){
        if(status==open)return;
        open=status; animateClock();
        if(open){
            expanded.animate().cancel();expanded.setAlpha(cfg.getInt("motion")==3?1:0);expanded.setTranslationY(dp(6));expanded.setVisibility(VISIBLE);
            expanded.animate().alpha(1).translationY(0).setDuration(ms()).setInterpolator(interpolator()).start();
        }else{
            expanded.animate().cancel();
            expanded.animate().alpha(0).translationY(dp(6)).setDuration(ms()/2).withEndAction(()->{
                if(!open){expanded.setVisibility(GONE);expanded.setAlpha(1);expanded.setTranslationY(0);}
            }).start();
        }
    }
    void animateClock(){
        clock.animate().cancel();
        clock.animate().translationY(open?-dp(8):0).scaleX(open?.85f:1).scaleY(open?.85f:1)
            .setDuration(ms()).setInterpolator(interpolator()).start();
    }
    long ms(){return cfg.getInt("motion")==3?0:cfg.getInt("duration",340);}
    android.view.animation.Interpolator interpolator(){
        return switch(cfg.getInt("motion")){
            case 1 -> new OvershootInterpolator(1.1f);
            case 2,3 -> new LinearInterpolator();
            default -> new PathInterpolator(.16f,.91f,.24f,1f);
        };
    }
    void onPill(){
        long now=SystemClock.elapsedRealtime();
        switch(mode){
            case "music" -> { showEditor(false);setOpen(!open); }
            case "watch" -> { if(stopwatchStart!=0){stopwatchHeld+=now-stopwatchStart;stopwatchStart=0;}else stopwatchStart=now; }
            case "timer" -> { if(timerEnd>now)timerEnd=0;else timerEnd=now+cfg.getInt("timer",300)*1000L; }
        }
        tick(media,"call".equals(mode));
    }
    void tick(MediaFeed.Snapshot current,boolean call){
        updateClock();
        if(preview && !current.exists())current=previewTrack();
        media=current;
        int select=cfg.getInt("mode");String newMode=switch(select){
            case 1 -> current.exists()||preview?"music":"";
            case 2 -> call||preview?"call":"";
            case 3 -> "watch";case 4 -> "timer";case 5 -> "";
            default -> call?"call":current.exists()||preview?"music":"";
        };
        if(!newMode.equals(mode)||!lastMediaKey.equals(current.key())){
            setOpen(false);mode=newMode;lastMediaKey=current.key();
        }
        long now=SystemClock.elapsedRealtime();
        pill.setVisibility(mode.isEmpty()?GONE:VISIBLE);pill.setOnLongClickListener(null);
        pill.setClickable(!mode.isEmpty()&&!"call".equals(mode));
        pill.setText(switch(mode){
            case "music" -> "♫   "+current.title();
            case "call" -> "●   Arama etkin";
            case "watch" -> "◷   "+formatDuration(stopwatchHeld+(stopwatchStart==0?0:now-stopwatchStart));
            case "timer" -> "◴   "+(timerEnd==0?"Başlat":timerEnd<=now?"Süre doldu":formatDuration(timerEnd-now));
            default -> "";
        });
        if("watch".equals(mode))pill.setOnLongClickListener(v->{stopwatchStart=stopwatchHeld=0;tick(media,false);return true;});
        if(!open||!"music".equals(mode))return;
        title.setText(current.title());artist.setText(current.artist());
        artist.setVisibility(current.artist().isEmpty()?GONE:VISIBLE);
        play.setText(current.playing()?"⏸":"▶");
        previous.setEnabled(preview||MediaFeed.supports(current,PlaybackState.ACTION_SKIP_TO_PREVIOUS));
        play.setEnabled(preview||MediaFeed.supports(current,PlaybackState.ACTION_PLAY_PAUSE|(current.playing()?PlaybackState.ACTION_PAUSE:PlaybackState.ACTION_PLAY)));
        next.setEnabled(preview||MediaFeed.supports(current,PlaybackState.ACTION_SKIP_TO_NEXT));
        seek.setEnabled(!preview&&current.duration()>0&&MediaFeed.supports(current,PlaybackState.ACTION_SEEK_TO));
        if(!tracking)seek.setProgress(current.duration()<=0?0:(int)Math.min(1000,current.position()*1000/current.duration()));
        position.setText(formatDuration(current.position())+"   /   "+formatDuration(current.duration()));
        art.setImageBitmap(preview?demoArt():current.art());
        art.setVisibility(Config.on(cfg,"art")&&(current.art()!=null||preview)?VISIBLE:GONE);
    }
    Bitmap demoArt(){
        if(previewArt!=null)return previewArt;
        previewArt=Bitmap.createBitmap(560,360,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(previewArt);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0,0,560,360,new int[]{0xff102646,0xff216cc8,0xff4bb7e6},null,Shader.TileMode.CLAMP));
        c.drawPaint(p);p.setShader(null);
        for(int i=0;i<12;i++){
            Path wave=new Path();float y=235+8*i;
            wave.moveTo(-15,y);
            wave.cubicTo(125,y-98,305,y+100,575,y-55);
            p.setColor(Glass.opacity(0xffa7e8ff,95-i*5));p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);
            c.drawPath(wave,p);
        }
        p.setStyle(Paint.Style.FILL);p.setColor(Color.WHITE);p.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD));
        p.setTextAlign(Paint.Align.CENTER); p.setTextSize(52);c.drawText("FLUID / LOCK",280,164,p);
        return previewArt;
    }
    MediaFeed.Snapshot previewTrack(){
        return new MediaFeed.Snapshot(null,"Örnek parça","FluidLock",null,24000,277000,true,0);
    }
    static String formatDuration(long ms){long s=Math.max(0,ms/1000);return String.format(Locale.ROOT,"%02d:%02d",s/60,s%60);}
    void updateClock(){
        Date n=new Date();
        clock.time=preview?"10:00":DateFormat.format(DateFormat.is24HourFormat(getContext())?"HH:mm":"h:mm",n).toString();
        date.setText(preview?"4 Aralık Cum":DateFormat.format("d MMMM EEE",n));
        clock.setContentDescription(clock.time+", saat stili için basılı tut");
        int height=dp(cfg.getInt("size",64)*(cfg.getInt("style")==1?2.08f:1.38f));
        if(clock.getLayoutParams().height!=height){clock.getLayoutParams().height=height;clock.requestLayout();}
        clock.invalidate();
    }
    final class ClockFace extends View {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        String time="";
        ClockFace(Context c){super(c);}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);
            if(cfg==null||time.isEmpty())return;
            int style=cfg.getInt("style"), font=cfg.getInt("font");
            String family=style==2&&font==0?"serif":style==3&&font==0?"monospace":Config.FAMILIES[font==10?0:font];
            p.setTypeface(Typeface.create(family,style==2?Typeface.NORMAL:Typeface.BOLD));p.setColor(Color.WHITE);
            float px=Math.min(dp(cfg.getInt("size",64)),getWidth()/3.2f);
            p.setTextSize(px);p.setTextAlign(Paint.Align.CENTER);
            if(Config.on(cfg,"glow"))p.setShadowLayer(dp(3)+cfg.getInt("strength")/20f,0,0,cfg.getInt("accent"));else p.clearShadowLayer();
            if(style==1){
                String[] l=time.split(":");
                line(c,l[0],getHeight()*.28f,px,font);
                if(l.length>1)line(c,l[1],getHeight()*.76f,px,font);
            }else line(c,time,getHeight()*.5f,px,font);
        }
        void line(Canvas c,String t,float y,float size,int font){
            float x=getWidth()/2f;
            if(font==10&&glyphs!=null){
                float w=Math.min(size*.67f,getWidth()/(float)t.length()),h=w*Assets.HEIGHT/Assets.CELL;
                float left=x-w*t.length()/2;
                for(int i=0;i<t.length();i++){
                    int n=Assets.CHARS.indexOf(t.charAt(i));if(n<0)continue;
                    c.drawBitmap(glyphs,new Rect(n*Assets.CELL,0,(n+1)*Assets.CELL,Assets.HEIGHT),
                        new RectF(left+i*w,y-h/2,left+(i+1)*w,y+h/2),p);
                }
            }else c.drawText(t,x,y-(p.ascent()+p.descent())/2,p);
        }
    }
}
