package dev.saffet.fluidlock;

import android.app.KeyguardManager;
import android.content.Context;
import android.database.ContentObserver;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;

import android.os.*;
import android.telecom.TelecomManager;
import android.view.*;
import android.widget.*;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import de.robv.android.xposed.*;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public final class Entry implements IXposedHookLoadPackage {
    @Override public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lp) throws Throwable {
        if(!Bridge.SYSTEM_UI.equals(lp.packageName)||!Bridge.SYSTEM_UI.equals(lp.processName))return;
        if(!"samsung".equalsIgnoreCase(Build.MANUFACTURER)||Build.VERSION.SDK_INT<36)return;
        final WeakHashMap<FrameLayout,WeakReference<Attach>> active=new WeakHashMap<>();
        try{
            Class<?> wmg=XposedHelpers.findClass("android.view.WindowManagerGlobal",null);
            XposedBridge.hookAllMethods(wmg,"addView",new XC_MethodHook(){
                @Override protected void afterHookedMethod(MethodHookParam p){
                    if(p.hasThrowable() || p.args.length==0 || !(p.args[0] instanceof FrameLayout root))return;
                    if(p.args.length<2 || !(p.args[1] instanceof WindowManager.LayoutParams lp))return;
                    String window=String.valueOf(lp.getTitle()).toLowerCase(Locale.ROOT);
                    if(lp.type!=2040 && !window.equals("notificationshade"))return;
                    root.post(()->{
                        try {
                            WeakReference<Attach> prior=active.get(root);
                            if(!root.isAttachedToWindow() || (prior!=null && prior.get()!=null))return;
                            Attach a=new Attach(root,()->active.remove(root));
                            active.put(root,new WeakReference<>(a));a.start();
                        } catch(RuntimeException e){XposedBridge.log("FluidLock: başlangıç atlandı: "+e.getClass().getSimpleName());}
                    });
                }
            });
        }catch(RuntimeException e){XposedBridge.log("FluidLock: SystemUI pencere kancası bulunamadı");}
    }

    static final class Attach implements Runnable,View.OnAttachStateChangeListener,ViewTreeObserver.OnPreDrawListener {
        static final String[] CLOCK={"lockscreen_clock_view_large","lockscreen_clock_view","keyguard_clock_view","animatable_clock_view_large","animatable_clock_view"};
        static final String[] PIN={"keyguard_pin_view","keyguard_pin_based_input_view"};
        static final String[] PROTECTED={"keyguard_pin_view","keyguard_pin_based_input_view","keyguard_pattern_view","keyguard_password_view",
            "bouncer_container","keyguard_bouncer_container","keyguard_security_container","keyguard_sim_pin_view","keyguard_sim_puk_view",
            "keyguard_biometric_prompt","occluding_app_biometric_prompt"};
        static final String[] ERR={"bouncer_message_text","keyguard_message_area","keyguard_bouncer_message"};
        static final String[] WRONG={"kg_wrong_pin","kg_wrong_pin_msg","kg_wrong_pin_msg_fingerprint"};
        static final String[] STOCK_MEDIA={"keyguard_now_bar_media","now_bar_media_container","keyguard_media_now_bar"};
        final FrameLayout root;
        final Context c;
        final Runnable dispose;
        final Handler ui=new Handler(Looper.getMainLooper());
        final ExecutorService worker=Executors.newSingleThreadExecutor();
        final KeyguardManager kg;
        final PowerManager power;
        final Map<String,Integer> ids=new HashMap<>();
        final IdentityHashMap<View,Drawable[]> pinFx=new IdentityHashMap<>();
        final Rect rect=new Rect();
        final int[] loc=new int[2], origin=new int[2];
        final ContentObserver observer=new ContentObserver(ui){@Override public void onChange(boolean s){readConfig();}};
        boolean live=true,locked,configBusy,configAgain,snapshotBusy,hadError,reported;
        int version;
        long lastRequest,lastMediaRequest,stopwatchStart,stopwatchHeld,timerEnd;
        Bundle b;
        Bitmap glyphs,badge;
        Surface surface;
        View stockClock,stockBar;
        float stockAlpha,barAlpha;
        MediaFeed.Snapshot media=MediaFeed.Snapshot.empty();
        boolean call;
        View falling;
        Attach(FrameLayout v,Runnable dispose){
            this.root=v;this.dispose=dispose;c=root.getContext();
            kg=c.getSystemService(KeyguardManager.class);power=c.getSystemService(PowerManager.class);
        }
        void start(){
            root.addOnAttachStateChangeListener(this);root.getViewTreeObserver().addOnPreDrawListener(this);
            try{c.getContentResolver().registerContentObserver(Config.URI,true,observer);}catch(RuntimeException ignored){}
            readConfig();ui.post(this);
        }
        void readConfig(){
            if(!live)return;
            if(configBusy){configAgain=true;return;}
            configBusy=true;lastRequest=SystemClock.elapsedRealtime();
            worker.execute(()->{
                Bundle n=null;Bitmap g=null,d=null;
                int detected=version==0?Config.oneUi(c):version;
                try {
                    if(Config.supported(detected)){
                        n=c.getContentResolver().call(Config.URI,"settings",null,null);
                        if(n!=null&&n.getInt("font")==10)g=Assets.load(c,Bridge.GLYPHS);
                        if(n!=null&&n.getInt("badge")==3)d=Assets.load(c,Bridge.BADGE);
                    }
                }catch(RuntimeException ignored){}
                Bundle next=n;Bitmap nextG=g,nextD=d;
                ui.post(()->{
                    if(!live)return;
                    configBusy=false;version=detected;
                    boolean updated=b==null||next==null||!sameConfig(b,next);
                    b=next;
                    if(updated){glyphs=nextG;badge=nextD;restorePin();if(surface!=null&&next!=null)surface.apply(next,glyphs,badge);}
                    if(configAgain){configAgain=false;readConfig();}
                });
            });
        }
        boolean sameConfig(Bundle a,Bundle b){
            for(String k:a.keySet())if(!Objects.equals(a.get(k),b.get(k)))return false;return a.size()==b.size();
        }
        void fetchMedia(){
            if(snapshotBusy||!live||b==null)return;
            snapshotBusy=true;lastMediaRequest=SystemClock.elapsedRealtime();
            boolean reveal=Config.on(b,"mediaNames"), art=Config.on(b,"art");
            worker.execute(()->{
                MediaFeed.Snapshot snapshot=MediaFeed.read(c,reveal,art);
                boolean inCall=false;
                try {TelecomManager t=c.getSystemService(TelecomManager.class);inCall=t!=null&&t.isInCall();}
                catch(RuntimeException ignored){}
                boolean result=inCall;
                ui.post(()->{
                    if(!live)return;
                    snapshotBusy=false;
                    if(locked&&b!=null&&reveal==Config.on(b,"mediaNames")&&art==Config.on(b,"art")){
                        media=snapshot;call=result;
                    }
                });
            });
        }
        @Override public void run(){
            if(!live||!root.isAttachedToWindow())return;
            try{
                long now=SystemClock.elapsedRealtime();
                if(now-lastRequest>6000)readConfig();
                boolean ok=b!=null&&Config.on(b,"enabled")&&Config.supported(version)&&canShow();
                if(!ok){locked=false;detachSurface();restorePin();media=MediaFeed.Snapshot.empty();call=false;}
                else{
                    locked=true;
                    View pin=findVisible(PIN,false);
                    if(pin!=null){detachSurface();pinDecor(pin);}
                    else{
                        restorePin();
                        if(findVisible(PROTECTED,false)!=null){detachSurface();}
                        else{
                            View slot=findVisible(CLOCK,true);
                            if(slot!=null){
                                if(now-lastMediaRequest>900)fetchMedia();
                                drawSurface(slot);
                            }else{
                                detachSurface();
                                if(!reported&&root.isShown()){
                                    reported=true;
                                    XposedBridge.log("FluidLock: "+Config.name(version)+"; tanınan görünür saat bulunamadı; stok korunuyor");
                                }
                            }
                        }
                    }
                }
            }catch(RuntimeException e){
                detachSurface();restorePin();
                if(!reported){reported=true;XposedBridge.log("FluidLock: stok görünüme dönüldü: "+e.getClass().getSimpleName());}
            }
            ui.postDelayed(this,locked?300:800);
        }
        boolean canShow(){return kg!=null&&power!=null&&power.isInteractive()&&kg.isKeyguardLocked()&&root.isShown();}
        @Override public boolean onPreDraw(){
            try {
                if(surface!=null && (!canShow()||findVisible(PROTECTED,false)!=null||
                        stockClock==null||!visible(stockClock,true)))detachSurface();
                if(!pinFx.isEmpty() && (!canShow()||findVisible(PIN,false)==null))restorePin();
            }catch(RuntimeException e){detachSurface();restorePin();}
            return true;
        }
        void drawSurface(View slot){
            if(surface==null||slot!=stockClock){
                detachSurface();
                if(slot==root||slot.getWidth()<=0||slot.getHeight()<=0)return;
                stockClock=slot;stockAlpha=slot.getAlpha();
                if(stockAlpha<=.01f){stockClock=null;return;}
                Surface fresh=new Surface(c,b,false,this::style);
                fresh.apply(b,glyphs,badge);
                fresh.stopwatchStart=stopwatchStart;fresh.stopwatchHeld=stopwatchHeld;fresh.timerEnd=timerEnd;
                surface=fresh;
                FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(1,1,Gravity.TOP|Gravity.CENTER_HORIZONTAL);
                root.addView(fresh,p);
            }
            root.getLocationInWindow(origin);slot.getLocationInWindow(loc);
            float d=c.getResources().getDisplayMetrics().density;
            int w=Math.max(1,Math.min(root.getWidth()-Math.round(28*d),Math.round(378*d)));
            int top=loc[1]-origin[1];
            ViewGroup.MarginLayoutParams p=(ViewGroup.MarginLayoutParams)surface.getLayoutParams();
            int y=Math.max(0,top);
            if(y>root.getHeight()*0.72f||w<Math.round(140*d)){detachSurface();return;}
            if(p.width!=w||p.height!=ViewGroup.LayoutParams.WRAP_CONTENT||p.topMargin!=y){
                p.width=w;p.height=ViewGroup.LayoutParams.WRAP_CONTENT;p.topMargin=y;surface.setLayoutParams(p);
            }
            root.bringChildToFront(surface);
            surface.tick(media,call);
            slot.setAlpha(0f);
            View bar=Config.on(b,"hideStockMedia") && media.exists() && "music".equals(surface.mode)
                ?findVisible(STOCK_MEDIA,true):null;
            if(bar!=stockBar){restoreBar();if(bar!=null&&bar.getAlpha()>.01f){stockBar=bar;barAlpha=bar.getAlpha();bar.setAlpha(0);}}
        }
        void style(int style){
            if(!live||b==null||!Config.on(b,"editor"))return;
            worker.execute(()->{
                Bundle request=new Bundle();request.putInt("style",style);
                try{c.getContentResolver().call(Config.URI,"clockStyle",null,request);}
                catch(RuntimeException ignored){}
                ui.post(this::readConfig);
            });
        }
        void restoreBar(){if(stockBar!=null&&stockBar.getAlpha()==0f)stockBar.setAlpha(barAlpha);stockBar=null;}
        void detachSurface(){
            restoreBar();
            if(stockClock!=null&&stockClock.getAlpha()==0f)stockClock.setAlpha(stockAlpha);
            stockClock=null;
            if(surface!=null){
                stopwatchStart=surface.stopwatchStart;stopwatchHeld=surface.stopwatchHeld;timerEnd=surface.timerEnd;
                root.removeView(surface);surface=null;
            }
        }
        int id(String name,String type){
            String key=type+":"+name;
            Integer prior=ids.get(key);
            if(prior!=null)return prior;
            int value=c.getResources().getIdentifier(name,type,Bridge.SYSTEM_UI);
            ids.put(key,value);return value;
        }
        View findVisible(String[] names,boolean allowHidden){
            for(String s:names){
                int i=id(s,"id");View v=i==0?null:root.findViewById(i);
                if(v!=null && visible(v,allowHidden&&(v==stockClock||v==stockBar)))return v;
            }return null;
        }
        boolean visible(View v,boolean allowZero){
            if(!v.isAttachedToWindow()||!v.isShown()||!v.getGlobalVisibleRect(rect)||(!allowZero&&v.getAlpha()<.02f))return false;
            for(var p=v.getParent();p instanceof View a;p=a.getParent())if(a.getAlpha()<.02f)return false;
            return true;
        }
        void pinDecor(View pin){
            if(ElasticKeyGlass.enabled(b)) for(int i=0;i<10;i++){
                int k=id("key"+i,"id");View key=k==0?null:pin.findViewById(k);
                if(key==null||pinFx.containsKey(key))continue;
                Drawable old=key.getForeground();
                ElasticKeyGlass glass=new ElasticKeyGlass(b);
                Drawable updated=old==null?glass:new LayerDrawable(new Drawable[]{old,glass});
                if(updated instanceof LayerDrawable layers)layers.setPaddingMode(LayerDrawable.PADDING_MODE_STACK);
                key.setForeground(updated);pinFx.put(key,new Drawable[]{old,updated,glass});
            }
            if(!Config.on(b,"pinFall"))return;
            View message=findVisible(ERR,false);boolean error=false;
            if(message instanceof TextView tv)for(String wrong:WRONG){
                int id=id(wrong,"string");if(id!=0&&android.text.TextUtils.equals(tv.getText(),c.getText(id))){error=true;break;}
            }
            if(error&&!hadError&&falling==null)startFall(message);
            hadError=error;
        }
        void startFall(View message){
            final float density=c.getResources().getDisplayMetrics().density;
            View v=new View(c){
                final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
                @Override protected void onDraw(Canvas canvas){
                    p.setColor(Color.WHITE);
                    for(int i=0;i<5;i++)canvas.drawCircle(getWidth()/2f+(i-2)*12*density,getHeight()/2f,2.5f*density,p);
                }
            };
            v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            message.getLocationInWindow(loc);root.getLocationInWindow(origin);
            FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(Math.round(88*density),Math.round(14*density),Gravity.TOP|Gravity.CENTER_HORIZONTAL);
            p.topMargin=Math.max(0,loc[1]-origin[1]+message.getHeight());
            root.addView(v,p);falling=v;
            v.animate().translationY(28*density).alpha(0).setInterpolator(new android.view.animation.AccelerateInterpolator())
                .setDuration(b.getInt("duration",340)).withEndAction(()->{root.removeView(v);if(falling==v)falling=null;}).start();
        }
        void restorePin(){
            for(var e:pinFx.entrySet()){
                e.getValue()[2].jumpToCurrentState();
                if(e.getKey().getForeground()==e.getValue()[1])e.getKey().setForeground(e.getValue()[0]);
            }
            pinFx.clear();hadError=false;
            if(falling!=null){View old=falling;falling=null;old.animate().cancel();root.removeView(old);}
        }
        @Override public void onViewAttachedToWindow(View v){}
        @Override public void onViewDetachedFromWindow(View v){
            live=false;ui.removeCallbacksAndMessages(null);
            root.removeOnAttachStateChangeListener(this);
            if(root.getViewTreeObserver().isAlive())root.getViewTreeObserver().removeOnPreDrawListener(this);
            try{c.getContentResolver().unregisterContentObserver(observer);}catch(RuntimeException ignored){}
            detachSurface();restorePin();worker.shutdownNow();dispose.run();
        }
    }
}
