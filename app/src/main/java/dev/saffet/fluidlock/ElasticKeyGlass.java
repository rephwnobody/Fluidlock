package dev.saffet.fluidlock;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.animation.LinearInterpolator;

/** A noninteractive foreground. Does not consume touch, enter a digit, or change key bounds. */
final class ElasticKeyGlass extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private final int tint, intensity, stretchPercent, springMs;
    private final boolean glass, glow, stretch;
    private boolean pressed, enabled=true;
    private float x, y, light;
    private int drawableAlpha=255;
    private ValueAnimator animator;

    ElasticKeyGlass(Bundle cfg) {
        tint = cfg.getInt("accent",0xff73cbff);
        intensity = cfg.getInt("pinBrightness",72);
        stretchPercent = cfg.getInt("pinStretchAmount",68);
        springMs = cfg.getInt("pinSpring",320);
        glass = Config.on(cfg,"pinGlass");
        glow = Config.on(cfg,"pinGlow");
        stretch = Config.on(cfg,"pinStretch") && stretchPercent>0;
    }

    static boolean enabled(Bundle b) {
        return Config.on(b,"pinGlass")||Config.on(b,"pinGlow")||Config.on(b,"pinStretch");
    }

    @Override public boolean isStateful() { return true; }

    @Override protected boolean onStateChange(int[] states) {
        boolean now=false, active=false;
        for(int state:states) {
            if(state==android.R.attr.state_pressed) now=true;
            if(state==android.R.attr.state_enabled) active=true;
        }
        boolean changed=enabled!=active;
        enabled=active;
        if(!enabled){
            pressed=false;jumpToCurrentState();return changed;
        }
        if(pressed==now) return changed;
        pressed=now;
        if(now) move(0,0,1,90,false);
        else move(0,0,0,springMs,stretch);
        return true;
    }

    // Called by the original View only for UI drawing. Never retained beyond this gesture.
    @Override public void setHotspot(float localX,float localY) {
        if(!pressed || !stretch || !Float.isFinite(localX) || !Float.isFinite(localY)) return;
        Rect bounds=getBounds();
        if(bounds.isEmpty())return;
        float dx=localX-bounds.exactCenterX(),dy=localY-bounds.exactCenterY();
        float distance=ElasticPhysics.length(dx,dy);
        float limit=Math.min(bounds.width(),bounds.height())*(.23f*stretchPercent/100f);
        float gain=distance<.01f?0:ElasticPhysics.pull(distance,limit)/distance;
        move(dx*gain,dy*gain,1,52,false);
    }

    private void move(float endX,float endY,float endLight,int ms,boolean spring) {
        cancelAnimation();
        if(!ValueAnimator.areAnimatorsEnabled()){
            x=endX;y=endY;light=endLight;invalidateSelf();return;
        }
        final float startX=x,startY=y,startLight=light;
        animator=ValueAnimator.ofFloat(0,1);
        animator.setDuration(ms);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(a->{
            float p=(float)a.getAnimatedValue();
            float keep=spring?ElasticPhysics.settle(p):(1-p)*(1-p)*(1-p);
            x=endX+(startX-endX)*keep;y=endY+(startY-endY)*keep;
            light=endLight+(startLight-endLight)*(1-p)*(1-p);
            invalidateSelf();
        });
        animator.start();
    }

    private void cancelAnimation(){
        if(animator!=null){animator.removeAllUpdateListeners();animator.cancel();animator=null;}
    }
    @Override public void jumpToCurrentState(){
        cancelAnimation();x=y=0;light=pressed?1:0;invalidateSelf();
    }
    @Override public boolean setVisible(boolean visible,boolean restart) {
        if(!visible)jumpToCurrentState();
        return super.setVisible(visible,restart);
    }

    private int opacity(int rgb,int alpha){return Glass.opacity(rgb,alpha*drawableAlpha/255);}
    @Override public void draw(Canvas canvas) {
        if(!enabled)return;
        Rect b=getBounds();
        float r=Math.min(b.width(),b.height())*.5f;
        if(r<3 || (!glass && light<.001f && Math.abs(x)+Math.abs(y)<.05f)) return;
        float d=ElasticPhysics.length(x,y);
        float cX=b.exactCenterX()+x*.30f,cY=b.exactCenterY()+y*.30f;
        float a=r*.77f + d*.68f;
        float minor=Math.max(2,r*.77f-d*.21f);
        float angle=d<.01f?0:(float)Math.toDegrees(Math.atan2(y,x));
        int save=canvas.save();
        canvas.clipRect(b);
        canvas.translate(cX,cY);canvas.rotate(angle);
        oval.set(-a,-minor,a,minor);
        paint.setStyle(Paint.Style.FILL);paint.setShader(null);
        // Keep the stock numeral readable. Only thin rims and translucent fills draw over it.
        if(glass||light>.001f){
            int alpha=(glass?21:0)+(int)(24*light);
            paint.setShader(new LinearGradient(-a,-minor,a,minor,
                new int[]{opacity(Color.WHITE,alpha+8),opacity(tint,alpha/2),
                          opacity(Color.WHITE,alpha)},new float[]{0,.58f,1},Shader.TileMode.CLAMP));
            canvas.drawOval(oval,paint);paint.setShader(null);
        }
        if(glow && light>.001f && intensity>0){
            paint.setStyle(Paint.Style.STROKE);
            for(int i=3;i>=1;i--){
                paint.setStrokeWidth(Math.max(1,r*.055f*i));
                paint.setColor(opacity(tint,(int)(light*intensity*.82f/(i*.62f))));
                canvas.drawOval(oval,paint);
            }
        }
        if(glass||light>.001f){
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(Math.max(1,r*.028f));
            int edge=(glass?59:0)+(int)(light*(glow?intensity*.62f:18));
            paint.setShader(new LinearGradient(-a,-minor,a,minor,
                new int[]{opacity(Color.WHITE,edge),opacity(tint,edge/2),opacity(Color.WHITE,edge/3)},
                null,Shader.TileMode.CLAMP));
            canvas.drawOval(oval,paint);
            paint.setShader(null);
        }
        paint.setStyle(Paint.Style.FILL);
        canvas.restoreToCount(save);
    }

    @Override public void setAlpha(int alpha){drawableAlpha=alpha;invalidateSelf();}
    @Override public void setColorFilter(ColorFilter f){paint.setColorFilter(f);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
