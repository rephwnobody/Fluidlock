package dev.saffet.fluidlock;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class SettingsActivity extends Activity {
    private static final int IMPORT_FONT=71,IMPORT_BADGE=72;
    final Handler main=new Handler(Looper.getMainLooper());
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    SharedPreferences pref;
    LinearLayout body, group;
    Surface preview;
    TextView status;
    boolean alive=true;
    final int white=0xfff2f7fd, muted=0xffa8bccd, base=0xff0a121d, panel=0xff132438;
    final Runnable previewTimer=new Runnable(){public void run(){
        if(alive&&preview!=null){preview.tick(MediaFeed.Snapshot.empty(),false);main.postDelayed(this,700);}
    }};
    @Override protected void onCreate(Bundle saved){
        super.onCreate(saved);
        pref=Config.prefs(this);
        getWindow().setStatusBarColor(base);getWindow().setNavigationBarColor(base);
        build();worker.execute(()->{
            int v=Config.oneUi(this);
            main.post(()->{if(alive)status.setText(Config.name(v)+(Config.supported(v)?" · Deneysel SystemUI profili":" · Önizleme kullanılabilir"));});
        });
        main.post(previewTimer);
    }
    int dp(float value){return Math.round(value*getResources().getDisplayMetrics().density);}
    void build(){
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(base);
        body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(20),dp(22),dp(20),dp(36));
        scroll.addView(body,new ScrollView.LayoutParams(-1,-2));setContentView(scroll);
        TextView hero=label("FluidLock",47,white);hero.setTypeface(Typeface.create("sans-serif-light",Typeface.NORMAL));
        hero.setGravity(Gravity.BOTTOM);body.addView(hero,new LinearLayout.LayoutParams(-1,dp(90)));
        status=label("One UI sürümü okunuyor…",14,muted);pad(status,0,7,0,22);body.addView(status);
        section("Kilit ekranı");
        toggle("Modülü etkinleştir","Kapatırsan stok görünüm geri gelir.","enabled",false);
        toggle("Basılı tutarak saat düzenle","Kilit ekranında saat alanına basılı tut.","editor",true);
        drop("Saat düzeni","style",Config.STYLES);
        slider("Saat boyutu","size",36,96,64," dp");
        drop("Yazı tipi","font",Config.FACES);
        action("Yerel TTF / OTF ekle","Dosya yalnızca saat rakamlarına uygulanır.",v->choose(IMPORT_FONT,"*/*"));
        drop("Rozet","badge",Config.BADGES);
        action("Yerel PNG / JPG ekle","Dekoratif rozet; stok sensör simgesine dokunulmaz.",v->choose(IMPORT_BADGE,"image/*"));
        section("Hareket ve cam");
        drop("Animasyon","motion",Config.MOTIONS);
        slider("Animasyon süresi","duration",120,700,340," ms");
        toggle("Sütlü parlama","Saat ve kart kenarlarındaki ışık.","glow",true);
        toggle("Kırılma görünümlü cam","Gradyan yansımaları; duvar kâğıdını örneklemez.","glass",true);
        slider("Parlama gücü","strength",0,100,55,"%");
        section("PIN · Akışkan cam");
        toggle("Cam tuş kenarı","Stok tuşların üzerinde saydam kenar ve ışık kırılması.","pinGlass",true);
        toggle("Dokununca parlasın","Stok rakamların görünürlüğü korunur.","pinGlow",true);
        toggle("Sürükleyince esnesin","Tuş alanı sabit kalır; sadece parlak cam katmanı esner.","pinStretch",true);
        slider("PIN parlaklığı","pinBrightness",0,100,72,"%");
        slider("Tuş esnemesi","pinStretchAmount",0,100,68,"%");
        slider("Yaylanma süresi","pinSpring",160,650,320," ms");
        toggle("Hatalı PIN düşme efekti","Tanınan stok hata mesajında dekoratif beş nokta.","pinFall",true);
        action("PIN efektlerini dene","Bir tuşa bas, basılıyken sürükle ve bırak. Gerçek PIN girilmez.",v->pinDemo());
        section("Now Bar");
        drop("Bar modu","mode",Config.MODES);
        toggle("Müzik bilgilerini göster","Kilitliyken parça adı ve kapak açığa çıkar. Varsayılan kapalı.","mediaNames",false);
        toggle("Kapak kartı","Genişleyen oynatıcı üzerinde.","art",true);
        toggle("Tanınırsa stok medya kartını gizle","Aramalar, alarmlar, durum simgeleri ve diğer kartlara dokunulmaz.","hideStockMedia",true);
        action("Bar ve glow rengi",null,v->color("accent",0xff73cbff));
        action("Bar arka plan rengi",null,v->color("background",0xff10436d));
        slider("Zamanlayıcı süresi","timer",15,3600,300," sn");
        section("Önizleme");
        preview=new Surface(this,Config.bundle(pref),true,i->putInt("style",i));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(dp(8),dp(12),dp(8),dp(13));
        group.addView(preview,p);
        action("Stok görünüme dön",null,v->{pref.edit().putBoolean("enabled",false).apply();Config.changed(this);recreate();});
        refresh();
    }
    TextView label(String value,int size,int color){TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);return t;}
    void pad(View v,int l,int t,int r,int b){v.setPadding(dp(l),dp(t),dp(r),dp(b));}
    void section(String name){
        TextView h=label(name,15,0xff92c6e7);pad(h,14,16,8,8);body.addView(h);
        group=new LinearLayout(this);group.setOrientation(LinearLayout.VERTICAL);
        group.setBackground(new Glass(panel,0xff547a99,dp(22),38,false,true));
        group.setPadding(dp(3),dp(6),dp(3),dp(6));body.addView(group,new LinearLayout.LayoutParams(-1,-2));
    }
    LinearLayout row(String title,String note){
        LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);pad(r,15,10,14,10);
        LinearLayout text=new LinearLayout(this);text.setOrientation(LinearLayout.VERTICAL);
        text.addView(label(title,17,white));
        if(note!=null){TextView n=label(note,12,muted);pad(n,0,3,8,0);text.addView(n);}
        r.addView(text,new LinearLayout.LayoutParams(0,-2,1));group.addView(r,new LinearLayout.LayoutParams(-1,-2));return r;
    }
    void toggle(String title,String note,String key,boolean fallback){
        LinearLayout r=row(title,note);Switch s=new Switch(this);s.setContentDescription(title);s.setChecked(pref.getBoolean(key,fallback));
        s.setOnCheckedChangeListener((v,on)->{pref.edit().putBoolean(key,on).apply();changed();});
        r.addView(s,new LinearLayout.LayoutParams(-2,-2));r.setOnClickListener(v->s.toggle());
    }
    void action(String title,String note,View.OnClickListener listener){
        LinearLayout r=row(title,note);r.addView(label("›",24,muted));r.setOnClickListener(listener);
    }
    void drop(String title,String key,String[] values){
        LinearLayout r=row(title,null);TextView value=label(values[Config.clip(pref.getInt(key,0),0,values.length-1)]+"  ›",14,muted);
        r.addView(value);r.setOnClickListener(v->new AlertDialog.Builder(this).setTitle(title)
            .setSingleChoiceItems(values,Config.clip(pref.getInt(key,0),0,values.length-1),(d,i)->{
                value.setText(values[i]+"  ›");putInt(key,i);d.dismiss();
            }).setNegativeButton("Vazgeç",null).show());
    }
    void slider(String title,String key,int low,int high,int start,String unit){
        LinearLayout r=row(title,null);TextView val=label("",14,muted);
        SeekBar bar=new SeekBar(this);bar.setContentDescription(title);bar.setMax(high-low);
        bar.setProgress(Config.clip(pref.getInt(key,start),low,high)-low);
        val.setText((low+bar.getProgress())+unit);r.addView(val);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(33));p.setMargins(dp(15),0,dp(15),dp(8));group.addView(bar,p);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){}
            public void onProgressChanged(SeekBar s,int n,boolean user){val.setText((n+low)+unit);}
            public void onStopTrackingTouch(SeekBar s){putInt(key,s.getProgress()+low);}
        });
    }
    void color(String key,int fallback){
        EditText field=new EditText(this);field.setSingleLine(true);
        field.setText(String.format(Locale.ROOT,"#%06X",pref.getInt(key,fallback)&0xffffff));field.setSelectAllOnFocus(true);
        AlertDialog d=new AlertDialog.Builder(this).setTitle("RGB renk kodu").setView(field)
            .setPositiveButton("Uygula",null).setNegativeButton("Vazgeç",null).create();
        d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{
            String s=field.getText().toString().trim();if(!s.matches("#[0-9A-Fa-f]{6}")){field.setError("#RRGGBB");return;}
            putInt(key,Color.parseColor(s));d.dismiss();
        }));d.show();
    }
    void choose(int request,String type){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType(type);i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,request);
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(result!=RESULT_OK||data==null||data.getData()==null||(request!=IMPORT_FONT&&request!=IMPORT_BADGE))return;
        worker.execute(()->{
            try{
                if(request==IMPORT_FONT)Assets.importFont(this,data.getData());else Assets.importBadge(this,data.getData());
                pref.edit().putInt(request==IMPORT_FONT?"font":"badge",request==IMPORT_FONT?10:3)
                    .putLong("rev",System.currentTimeMillis()).apply();
                Config.changed(this);main.post(()->{if(alive)recreate();});
            }catch(Exception e){main.post(()->{if(alive)Toast.makeText(this,"Dosya açılamadı: "+e.getMessage(),Toast.LENGTH_LONG).show();});}
        });
    }
    void pinDemo(){
        Bundle config=Config.bundle(pref);
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setGravity(Gravity.CENTER);pad(l,12,17,12,17);
        l.setBackground(new Glass(0xff122b39,config.getInt("accent"),dp(24),32,false,true));
        TextView help=label("Basılı tut, biraz yana çek ve bırak",14,muted);
        help.setGravity(Gravity.CENTER);l.addView(help);
        TextView dots=label("●  ●  ●  ●  ●",16,white);dots.setGravity(Gravity.CENTER);
        l.addView(dots,new LinearLayout.LayoutParams(-2,dp(44)));
        for(int r=0;r<4;r++){
            LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);l.addView(row);
            for(int col=0;col<3;col++){
                String n=r==3?(col==1?"0":""):""+(1+r*3+col);
                TextView key=label(n,24,white);key.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams k=new LinearLayout.LayoutParams(dp(57),dp(57));
                k.setMargins(dp(6),dp(4),dp(6),dp(4));row.addView(key,k);
                if(n.isEmpty()){key.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);continue;}
                // Preview uses the exact same drawable and stock View drawing callbacks.
                key.setClickable(true);key.setFocusable(true);key.setOnClickListener(v->{});
                key.setBackground(new Glass(0x22283f50,config.getInt("accent"),dp(28),12,false,false));
                if(ElasticKeyGlass.enabled(config))key.setForeground(new ElasticKeyGlass(config));
            }
        }
        TextView fail=label("Hatalı PIN animasyonunu göster",13,0xffafd9f5);
        fail.setGravity(Gravity.CENTER);l.addView(fail,new LinearLayout.LayoutParams(-1,dp(39)));
        fail.setOnClickListener(v->{
            if(!Config.on(config,"pinFall"))return;
            dots.animate().cancel();dots.setTranslationY(0);dots.setAlpha(1);
            dots.animate().translationY(dp(24)).alpha(0).setDuration(config.getInt("duration",340))
                .withEndAction(()->{dots.setTranslationY(0);dots.setAlpha(1);}).start();
        });
        new AlertDialog.Builder(this).setTitle("Akışkan PIN · Önizleme").setView(l).setPositiveButton("Kapat",null).show();
    }
    void putInt(String key,int n){pref.edit().putInt(key,n).apply();changed();}
    void changed(){Config.changed(this);refresh();}
    void refresh(){
        if(preview==null)return;
        Bundle b=Config.bundle(pref);
        preview.apply(b,b.getInt("font")==10?Assets.load(this,Bridge.GLYPHS):null,
            b.getInt("badge")==3?Assets.load(this,Bridge.BADGE):null);
        preview.tick(MediaFeed.Snapshot.empty(),false);
    }
    @Override protected void onDestroy(){alive=false;main.removeCallbacksAndMessages(null);worker.shutdownNow();super.onDestroy();}
}
