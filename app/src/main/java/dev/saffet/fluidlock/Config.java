package dev.saffet.fluidlock;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.Locale;

final class Config {
    static final Uri URI = Uri.parse("content://dev.saffet.fluidlock.config");
    static final String[] FACES = {"Varsayılan","İnce","Hafif","Orta","Yoğun","Dar","Yuvarlak","Serif","Daktilo","El yazısı","Yerel font"};
    static final String[] FAMILIES = {"sans-serif","sans-serif-thin","sans-serif-light","sans-serif-medium","sans-serif-black","sans-serif-condensed","sans-serif-rounded","serif","monospace","cursive"};
    static final String[] STYLES = {"Tek satır","İki satır","İnce serif","Dijital"};
    static final String[] MODES = {"Otomatik","Müzik","Arama","Kronometre","Zamanlayıcı","Kapalı"};
    static final String[] MOTIONS = {"Akışkan","Yay","Sade","Kapalı"};
    static final String[] BADGES = {"Kapalı","Halka","Parmak izi rozeti","Yerel PNG/JPG"};
    static final String[] BOOLEANS = {"enabled","editor","glow","glass","art","pinGlow","pinGlass","pinStretch","pinFall","mediaNames","hideStockMedia"};
    static final boolean[] DEFAULTS = {false,true,true,true,true,true,true,true,true,false,true};

    static SharedPreferences prefs(Context c) {return c.getSharedPreferences("fluid", Context.MODE_PRIVATE);}
    static Bundle bundle(SharedPreferences p) {
        Bundle b = new Bundle();
        for(int i=0;i<BOOLEANS.length;i++) b.putBoolean(BOOLEANS[i],p.getBoolean(BOOLEANS[i],DEFAULTS[i]));
        b.putInt("style",clip(p.getInt("style",0),0,STYLES.length-1));
        b.putInt("font",clip(p.getInt("font",0),0,FACES.length-1));
        b.putInt("mode",clip(p.getInt("mode",0),0,MODES.length-1));
        b.putInt("motion",clip(p.getInt("motion",0),0,MOTIONS.length-1));
        b.putInt("badge",clip(p.getInt("badge",0),0,BADGES.length-1));
        b.putInt("strength",clip(p.getInt("strength",55),0,100));
        b.putInt("pinBrightness",clip(p.getInt("pinBrightness",72),0,100));
        b.putInt("pinStretchAmount",clip(p.getInt("pinStretchAmount",68),0,100));
        b.putInt("pinSpring",clip(p.getInt("pinSpring",320),160,650));
        b.putInt("size",clip(p.getInt("size",64),36,96));
        b.putInt("duration",clip(p.getInt("duration",340),120,700));
        b.putInt("timer",clip(p.getInt("timer",300),15,3600));
        b.putInt("accent",p.getInt("accent",Color.rgb(115,203,255))|0xff000000);
        b.putInt("background",p.getInt("background",Color.rgb(16,67,109))|0xff000000);
        b.putLong("rev",p.getLong("rev",0L));
        return b;
    }
    static int clip(int i,int min,int max) {return Math.min(max,Math.max(min,i));}
    static boolean on(Bundle b,String k) {return b.getBoolean(k);}
    static void changed(Context c){c.getContentResolver().notifyChange(URI,null);}
    static int oneUi(Context context) {
        if (!"samsung".equalsIgnoreCase(Build.MANUFACTURER)) return 0;
        String raw="";
        try {
            Class<?> p=Class.forName("android.os.SystemProperties");
            raw=(String)p.getMethod("get",String.class).invoke(null,"ro.build.version.oneui");
        } catch(Exception ignored) {}
        if(raw==null || raw.isBlank()) {
            try {
                Process p=new ProcessBuilder("/system/bin/getprop","ro.build.version.oneui").redirectErrorStream(true).start();
                try (BufferedReader r=new BufferedReader(new InputStreamReader(p.getInputStream()))) {raw=r.readLine();}
                p.destroy();
            } catch(Exception ignored) {}
        }
        try {return Integer.parseInt(raw == null ? "" : raw.trim());} catch(Exception ignored){return 0;}
    }
    static boolean supported(int version){return version>=80500 && version<100000;}
    static String name(int v) {
        if(v<=0)return "One UI sürümü algılanamadı";
        return String.format(Locale.ROOT,"One UI %d.%d · %d",v/10000,(v/100)%100,v);
    }
}
