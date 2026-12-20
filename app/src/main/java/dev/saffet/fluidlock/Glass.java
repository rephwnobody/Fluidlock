package dev.saffet.fluidlock;

import android.graphics.*;
import android.graphics.drawable.Drawable;

final class Glass extends Drawable {
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF rect=new RectF();
    final int tint,edge,strength;
    final float radius;
    final boolean glow,refraction;
    Glass(int tint,int edge,float radius,int strength,boolean glow,boolean refraction){
        this.tint=tint;this.edge=edge;this.radius=radius;this.strength=strength;this.glow=glow;this.refraction=refraction;
    }
    static int opacity(int color,int a){return (color&0xffffff)|(Math.max(0,Math.min(a,255))<<24);}
    @Override public void draw(Canvas c){
        rect.set(getBounds()); rect.inset(1,1); if(rect.isEmpty())return;
        if(glow){
            p.setStyle(Paint.Style.STROKE);
            for(int i=3;i>0;i--){p.setStrokeWidth(i*2.2f);p.setColor(opacity(edge,strength/(i+2)));c.drawRoundRect(rect,radius,radius,p);}
        }
        p.setStyle(Paint.Style.FILL);p.setColor(Color.WHITE);
        p.setShader(new LinearGradient(rect.left,rect.top,rect.right,rect.bottom,
            new int[]{opacity(tint,225),opacity(tint,178),opacity(edge,83)},null,Shader.TileMode.CLAMP));
        c.drawRoundRect(rect,radius,radius,p); p.setShader(null);
        if(refraction){
            int save=c.save(); Path clip=new Path();clip.addRoundRect(rect,radius,radius,Path.Direction.CW);c.clipPath(clip);
            p.setShader(new RadialGradient(rect.left+rect.width()*.18f,rect.top,Math.max(1,rect.width()*.68f),
                       new int[]{opacity(Color.WHITE,80+strength/3),opacity(edge,28),Color.TRANSPARENT},
                       new float[]{0,.50f,1},Shader.TileMode.CLAMP));
            c.drawRect(rect,p);p.setShader(null);c.restoreToCount(save);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.5f);p.setColor(opacity(edge,145));
            c.drawRoundRect(rect,radius,radius,p);p.setStyle(Paint.Style.FILL);
        }
    }
    @Override public void setAlpha(int a){}
    @Override public void setColorFilter(ColorFilter f){}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
