package dev.saffet.fluidlock;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.os.Process;
import java.io.File;
import java.io.FileNotFoundException;
import java.util.Arrays;

public final class Bridge extends ContentProvider {
    static final String SYSTEM_UI="com.android.systemui";
    static final String GLYPHS="glyphs.png", BADGE="badge.png";
    @Override public boolean onCreate(){return true;}
    private void requireTrusted() {
        int uid=Binder.getCallingUid();
        if(uid==Process.myUid())return;
        PackageManager pm=getContext().getPackageManager();
        String[] pkgs=pm.getPackagesForUid(uid);
        if(pkgs==null || !Arrays.asList(pkgs).contains(SYSTEM_UI)
           || pm.checkSignatures("android",SYSTEM_UI)!=PackageManager.SIGNATURE_MATCH)
            throw new SecurityException("FluidLock only exposes settings to platform SystemUI");
    }
    @Override public Bundle call(String method,String arg,Bundle extras) {
        requireTrusted();
        Context c=getContext();
        SharedPreferences p=Config.prefs(c);
        if("settings".equals(method))return Config.bundle(p);
        if("clockStyle".equals(method) && p.getBoolean("editor",true) && p.getBoolean("enabled",false)
              && extras!=null) {
            int style=extras.getInt("style",-1);
            if(style>=0 && style<Config.STYLES.length){
                p.edit().putInt("style",style).apply(); Config.changed(c);
                return Config.bundle(p);
            }
        }
        throw new UnsupportedOperationException(method);
    }
    @Override public ParcelFileDescriptor openFile(Uri uri,String mode) throws FileNotFoundException{
        requireTrusted();
        String name=uri.getLastPathSegment();
        if(!"r".equals(mode) || !(GLYPHS.equals(name)||BADGE.equals(name))) throw new FileNotFoundException();
        return ParcelFileDescriptor.open(new File(getContext().getFilesDir(),name),ParcelFileDescriptor.MODE_READ_ONLY);
    }
    @Override public String getType(Uri uri){ return "image/png"; }
    @Override public Cursor query(Uri u,String[] p,String s,String[] a,String o){throw new UnsupportedOperationException();}
    @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    @Override public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
    @Override public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
}
