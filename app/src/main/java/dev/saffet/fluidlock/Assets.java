package dev.saffet.fluidlock;
import android.content.Context;
import android.graphics.*;
import android.net.Uri;
import android.util.AtomicFile;
import java.io.*;

final class Assets {
    static final int CELL=128, HEIGHT=160;
    static final String CHARS="0123456789:";
    static void importFont(Context c,Uri uri)throws IOException {
        File tmp=File.createTempFile("font-",".sfnt",c.getCacheDir());
        try {
            try(InputStream in=c.getContentResolver().openInputStream(uri);
                OutputStream out=new FileOutputStream(tmp)){
                if(in==null)throw new IOException("Dosya açılamadı");
                byte[] chunk=new byte[16384]; int n; long len=0;
                while((n=in.read(chunk))!=-1){
                    len+=n;
                    if(len>12_000_000)throw new IOException("Font en fazla 12 MB olabilir");
                    out.write(chunk,0,n);
                }
            }
            try(DataInputStream in=new DataInputStream(new FileInputStream(tmp))){
                int sig=in.readInt();
                if(sig!=0x00010000 && sig!=0x4f54544f && sig!=0x74727565)
                    throw new IOException("Yalnızca tek yüzlü TTF veya OTF");
            }
            Typeface face=Typeface.createFromFile(tmp);
            Bitmap b=Bitmap.createBitmap(CELL*CHARS.length(),HEIGHT,Bitmap.Config.ARGB_8888);
            Canvas canvas=new Canvas(b); Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setTypeface(face); p.setColor(Color.WHITE); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(120);
            float baseline=120;
            for(int i=0;i<CHARS.length();i++){
                canvas.save();canvas.clipRect(i*CELL,0,(i+1)*CELL,HEIGHT);
                canvas.drawText(CHARS.substring(i,i+1),(i+0.5f)*CELL,baseline,p);canvas.restore();
            }
            save(c,Bridge.GLYPHS,b); b.recycle();
        } finally {tmp.delete();}
    }
    static void importBadge(Context c,Uri uri)throws IOException {
        ImageDecoder.Source source=ImageDecoder.createSource(c.getContentResolver(),uri);
        Bitmap decoded=ImageDecoder.decodeBitmap(source,(decoder,info,s)->{
            int w=info.getSize().getWidth(),h=info.getSize().getHeight();
            float f=Math.min(1f,256f/Math.max(w,h));
            decoder.setTargetSize(Math.max(1,(int)(w*f)),Math.max(1,(int)(h*f)));
            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
        });
        try {save(c,Bridge.BADGE,decoded);} finally {decoded.recycle();}
    }
    static void save(Context c,String name,Bitmap bitmap)throws IOException {
        AtomicFile file=new AtomicFile(new File(c.getFilesDir(),name));
        FileOutputStream out=file.startWrite();
        try {
            if(!bitmap.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("PNG oluşturulamadı");
            file.finishWrite(out);
        } catch(IOException|RuntimeException e){file.failWrite(out);throw e;}
    }
    static Bitmap load(Context c,String name){
        try(InputStream in=c.getContentResolver().openInputStream(Config.URI.buildUpon().appendPath(name).build())){
            return in==null?null:BitmapFactory.decodeStream(in);
        }catch(Exception e){return null;}
    }
}
