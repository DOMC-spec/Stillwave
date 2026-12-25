"""Non-raster Android stand-ins. Callback queue is the observable effect under test."""
import runpy,sys
from pathlib import Path
src=Path(sys.argv[1])
stub=runpy.run_path(str(src/'servicestubs.py'))['stub']
# Standalone View test: an immutable transport snapshot is the input, not a mock audio service.
stub('io.domc.stillwave.PlaybackService','public static class State{public String scene="sleep";public boolean playing=true,loading=false,waking=false;public float masterVolume=1;public float[] levels={0,0,0,0,0,0,.7f,0};}')
stub('android.animation.ValueAnimator','public static boolean enabled=true;public static boolean areAnimatorsEnabled(){return enabled;}')
stub('android.os.SystemClock','public static long time;public static long uptimeMillis(){return time;}')
stub('android.graphics.Canvas','public int save(){return 1;}public void scale(float x,float y){}public void restoreToCount(int n){}public void drawRect(float a,float b,float c,float d,Paint p){}public void drawPath(Path p,Paint b){}public void drawCircle(float a,float b,float c,Paint p){}')
stub('android.graphics.Shader','public enum TileMode{CLAMP}')
stub('android.graphics.LinearGradient extends Shader','public LinearGradient(float a,float b,float c,float d,int[] s,float[] f,TileMode t){}')
stub('android.graphics.Path','public void rewind(){}public void close(){}public void moveTo(float x,float y){}public void lineTo(float x,float y){}public void cubicTo(float a,float b,float c,float d,float e,float f){}')
stub('android.graphics.Paint','public static final int ANTI_ALIAS_FLAG=1,DITHER_FLAG=4;public Paint(int f){}public enum Style{STROKE,FILL}public enum Cap{ROUND}public enum Join{ROUND}public void setStyle(Style s){}public void setStrokeCap(Cap c){}public void setStrokeJoin(Join j){}public void setColor(int c){}public void setShader(Shader s){}public void setStrokeWidth(float f){}')
stub('android.view.View','''public static final int VISIBLE=0,GONE=8,IMPORTANT_FOR_ACCESSIBILITY_NO=2;public View(android.content.Context c){}public void setImportantForAccessibility(int i){}public void setClickable(boolean v){}public void setFocusable(boolean v){}public boolean shown=true;public int window=VISIBLE,w=200,h=400,invalidations;public int getWindowVisibility(){return window;}public boolean isShown(){return shown;}public int getWidth(){return w;}public int getHeight(){return h;}public void invalidate(){invalidations++;}public java.util.List<Runnable> posted=new java.util.ArrayList<>();public boolean postDelayed(Runnable r,long delay){if(delay<=0)throw new AssertionError("unbounded frame");return posted.add(r);}public boolean removeCallbacks(Runnable f){posted.removeIf(r->r==f);return true;}protected void onAttachedToWindow(){}protected void onDetachedFromWindow(){}public void onVisibilityAggregated(boolean b){}protected void onWindowVisibilityChanged(int i){}protected void onDraw(android.graphics.Canvas c){}''')
