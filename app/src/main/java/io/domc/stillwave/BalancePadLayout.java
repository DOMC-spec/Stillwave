package io.domc.stillwave;

import android.content.Context;
import android.content.res.Configuration;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;

/** Centers the square and reserves real wrapping label rows on narrow or large-font screens. */
final class BalancePadLayout extends LinearLayout {
    BalancePadLayout(Context context,View left,View pad,View right){
        super(context);
        Configuration config=getResources().getConfiguration();
        boolean stack=BalancePresentation.stack(config.screenWidthDp,config.fontScale);
        setOrientation(stack?VERTICAL:HORIZONTAL);
        setGravity(Gravity.CENTER);setLayoutDirection(LAYOUT_DIRECTION_LTR);
        if(stack){
            addView(pad,new LayoutParams(LayoutParams.WRAP_CONTENT,LayoutParams.WRAP_CONTENT));
            LinearLayout labels=new LinearLayout(context);
            labels.setOrientation(HORIZONTAL);labels.setGravity(Gravity.CENTER_VERTICAL);
            labels.addView(left,new LayoutParams(0,LayoutParams.WRAP_CONTENT,1));
            labels.addView(right,new LayoutParams(0,LayoutParams.WRAP_CONTENT,1));
            addView(labels,new LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT));
        }else{
            addView(left,new LayoutParams(0,LayoutParams.WRAP_CONTENT,22));
            addView(pad,new LayoutParams(0,LayoutParams.WRAP_CONTENT,56));
            addView(right,new LayoutParams(0,LayoutParams.WRAP_CONTENT,22));
        }
    }
}
