package com.limelight.ui;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import com.limelight.R;
import java.util.List;

/** A single focusable window. The video surface stays in its original hierarchy. */
public final class ArrowStreamMenu extends ArrowStyle {
    public interface Host {
        View lowerPanel();
        String profile();
        List<Row> rows(String page);
        void perform(String id);
        void dismissed();
    }
    public static final class Row {
        final String id,label;
        final int icon;
        final Runnable run;
        String hint="",blocked="";
        Boolean checked;
        boolean selected,child;
        Runnable pin,edit;
        public Row edit(Runnable open){edit=open;return this;}
        boolean pinned;
        public Row(String id,String label,int icon,Runnable action) {
            this.id=id; this.label=label; this.icon=icon; this.run=action;
        }
        public Row state(boolean value){checked=value;return this;}
        public Row pick(boolean value){selected=value;return this;}
        public Row child(){child=true;return this;}
        public Row detail(String text){hint=text;return this;}
        public Row disable(String text){blocked=text;return this;}
        public Row pin(boolean value,Runnable change){pinned=value;pin=change;return this;}
    }
    private static final String[] PAGES={"controls","typing","display","session"};
    private static final int[] TITLES={R.string.ar_controls,R.string.ar_typing,R.string.ar_display,R.string.ar_session};
    private static final int[] ICONS={R.drawable.ar_gamepad,R.drawable.ar_keyboard,R.drawable.ar_display,R.drawable.ar_session};
    private static final int FAINT=0xffc2a8bc;
    private final Host host;
    private final android.content.SharedPreferences prefs;
    private final FrameLayout root;
    private final LinearLayout panel,tabs,content,footer;
    private final ScrollView scroll;
    private final TextView profile;
    private final Dialog dialog;
    private final View.OnLayoutChangeListener layoutListener=(v,l,t,r,b,ol,ot,or,ob)->placePanel();
    private final Runnable refreshTask=()->{ if(showing())refresh(false); };
    private String page;
    private int tab;
    private boolean wide,small;
    private View watched;
    private boolean disposed;
    private final int[] windowOrigin=new int[2],panelOrigin=new int[2];

    public ArrowStreamMenu(Activity context,Host host) {
        super(context); this.host=host;
        prefs=a.getSharedPreferences("arrow_stream_menu",0);
        tab=Math.max(0,Math.min(3,prefs.getInt("tab",0)));
        page=PAGES[tab];
        dialog=new Dialog(a,R.style.ArrowOverlay);
        Window window=dialog.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setWindowAnimations(R.style.ArrowInstant);
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY |
                View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);
        root=new FrameLayout(a);
        root.setTag("menu.root");
        root.setOnClickListener(v->dismiss());
        panel=layout(true);panel.setClickable(true);panel.setTag("menu.panel");
        panel.setBackgroundColor(BG);
        panel.setPadding(dp(10),dp(4),dp(10),dp(4));
        root.addView(panel,new FrameLayout.LayoutParams(-1,-1));

        LinearLayout header=layout(false);
        header.setTag("profiles");
        header.addView(icon(new ArrowProfiles(a).activeIcon(),ACCENT,22));
        profile=label("",16,TEXT);
        header.addView(profile,flex());
        header.setContentDescription(a.getString(R.string.ar_switch_profile));
        if(context instanceof com.limelight.utils.ExternalDisplayControlActivity)
            header.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        else {
            clickable(header,Color.TRANSPARENT,()->host.perform("profiles"));
            androidx.appcompat.widget.TooltipCompat.setTooltipText(header,header.getContentDescription());
        }
        LinearLayout top=layout(false);
        top.addView(header,new LinearLayout.LayoutParams(0,-1,1));
        top.addView(iconButton(R.drawable.ar_close,R.string.ar_close,"close",this::dismiss));
        panel.addView(top,-1,dp(44));
        tabs=layout(false);
        panel.addView(tabs,-1,dp(52));

        scroll=new ScrollView(a);
        scroll.setVerticalFadingEdgeEnabled(false);
        scroll.setClipToPadding(false);
        scroll.setPadding(0,dp(5),0,dp(5));
        content=layout(true);
        scroll.addView(content);
        panel.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        footer=layout(false);
        footer.addView(action(R.drawable.ar_play,R.string.ar_resume,"resume",INK,this::dismiss),cell());
        footer.addView(action(R.drawable.ar_disconnect,R.string.ar_disconnect,"disconnect",TEXT,()->host.perform("disconnect")),cell());
        LinearLayout.LayoutParams last=cell();
        // A little apart, because only this one closes the app on the PC.
        last.setMarginStart(dp(8));
        footer.addView(action(R.drawable.ar_quit,R.string.ar_quit,"quit",DANGER,()->host.perform("quit")),last);
        panel.addView(footer,-1,dp(48));
        dialog.setContentView(root);
        dialog.setOnKeyListener((d,k,event)->key(k,event));
        dialog.setOnCancelListener(d->finish());
        dialog.setOnDismissListener(d->finish());
        root.addOnLayoutChangeListener(layoutListener);
    }

    private boolean key(int code,KeyEvent event){
        boolean down=event.getAction()==KeyEvent.ACTION_DOWN;
        if(code==KeyEvent.KEYCODE_BACK || code==KeyEvent.KEYCODE_BUTTON_B || code==KeyEvent.KEYCODE_ESCAPE){
            if(event.getAction()==KeyEvent.ACTION_UP&&!event.isCanceled())back();
            return true;
        }
        if(code==KeyEvent.KEYCODE_BUTTON_L1 || code==KeyEvent.KEYCODE_BUTTON_R1){
            if(down&&event.getRepeatCount()==0)choose((tab+(code==KeyEvent.KEYCODE_BUTTON_L1?3:1))%4);
            return true;
        }
        if(code==KeyEvent.KEYCODE_BUTTON_A || code==KeyEvent.KEYCODE_DPAD_CENTER || code==KeyEvent.KEYCODE_ENTER){
            View target=root.findFocus();
            if(target==null)tabs.getChildAt(0).requestFocus();
            else if(event.getAction()==KeyEvent.ACTION_UP&&!event.isCanceled())target.performClick();
            return true;
        }
        if(code==KeyEvent.KEYCODE_DPAD_LEFT||code==KeyEvent.KEYCODE_DPAD_RIGHT||
                code==KeyEvent.KEYCODE_DPAD_UP||code==KeyEvent.KEYCODE_DPAD_DOWN){
            if(down){
                int direction=code==KeyEvent.KEYCODE_DPAD_LEFT?View.FOCUS_LEFT:
                        code==KeyEvent.KEYCODE_DPAD_RIGHT?View.FOCUS_RIGHT:
                        code==KeyEvent.KEYCODE_DPAD_UP?View.FOCUS_UP:View.FOCUS_DOWN;
                View current=root.findFocus();
                View next=current==null?tabs.getChildAt(page.equals(PAGES[tab])?tab:0):current.focusSearch(direction);
                if(next!=null)next.requestFocusFromTouch();
            }
            return true;
        }
        return false;
    }
    private void finish(){
        if(disposed)return;
        disposed=true;
        root.removeCallbacks(refreshTask);
        root.removeOnLayoutChangeListener(layoutListener);
        if(watched!=null)watched.removeOnLayoutChangeListener(layoutListener);
        host.dismissed();
    }
    public void dismiss(){if(dialog.isShowing())dialog.dismiss();finish();}
    public boolean showing(){return !disposed && dialog.isShowing();}
    public void show(String start){
        if(start!=null){
            tab=start.equals("mouse")?0:start.equals("shortcuts")?1:start.equals("monitors")?2:3;
            page=start;
        }
        dialog.show();
        dialog.getWindow().setLayout(-1,-1);
        refresh(true);
    }
    public void update(){
        if(!showing())return;
        root.removeCallbacks(refreshTask);root.post(refreshTask);
    }
    public void back(){
        if(page.equals(PAGES[tab]))dismiss();
        else choose(tab);
    }
    private void choose(int next){
        tab=next; page=PAGES[next];prefs.edit().putInt("tab",tab).apply();
        refresh(true);
    }
    public void openPage(String id){page=id;refresh(true);}
    private void placePanel(){
        int w=root.getWidth(), h=root.getHeight();
        if(w<=0||h<=0||disposed)return;
        View lower=host.lowerPanel();
        if(lower!=watched){
            if(watched!=null)watched.removeOnLayoutChangeListener(layoutListener);
            watched=lower;
            if(watched!=null)watched.addOnLayoutChangeListener(layoutListener);
        }
        boolean split=lower!=null && lower.getHeight()>0;
        int top=0, height=h, width=Math.min(w,dp(392)),left=w-width;
        if(split){
            lower.getLocationOnScreen(panelOrigin);root.getLocationOnScreen(windowOrigin);
            top=Math.max(0,Math.min(h-1,panelOrigin[1]-windowOrigin[1]));
            height=Math.min(h-top,lower.getHeight());
            left=Math.max(0,panelOrigin[0]-windowOrigin[0]);
            width=Math.min(w-left,lower.getWidth());
            // Narrow split-screen and accessibility windows still need a scrollable row.
            if(height<dp(188)){top=Math.max(0,h-dp(205));height=h-top;}
        }
        FrameLayout.LayoutParams p=(FrameLayout.LayoutParams)panel.getLayoutParams();
        if(p.width!=width||p.height!=height||p.topMargin!=top||p.getMarginStart()!=(root.getLayoutDirection()==View.LAYOUT_DIRECTION_RTL ? Math.max(0,w-left-width) : left)){
            p.width=width;p.height=height;p.leftMargin=left;p.topMargin=top;
            p.gravity=Gravity.TOP|Gravity.START;
            p.setMarginStart(root.getLayoutDirection()==View.LAYOUT_DIRECTION_RTL ? Math.max(0,w-left-width) : left);
            panel.setLayoutParams(p);
        }
        int surrounding=split?0:0x59000000;
        if(!(root.getBackground() instanceof ColorDrawable) || ((ColorDrawable)root.getBackground()).getColor()!=surrounding)
            root.setBackgroundColor(surrounding);
        boolean nextWide=width>=dp(610);
        boolean nextSmall=!nextWide && !tabNamesFit(width);
        // Session actions have different consequences. Keep the words visible even
        // when the icon and label no longer fit side by side.
        int available=Math.max(1,(width-dp(20))/3-dp(7));
        float textPx=android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP,
                12,a.getResources().getDisplayMetrics());
        float longest=1;
        android.text.TextPaint measure=new android.text.TextPaint();
        for(int i=0;i<footer.getChildCount();i++){
            TextView title=(TextView)((LinearLayout)footer.getChildAt(i)).getChildAt(1);
            measure.set(title.getPaint());
            measure.setTextSize(textPx);
            longest=Math.max(longest,measure.measureText(title.getText().toString()));
        }
        boolean icons=longest+dp(21)<=available;
        float labelPx=Math.min(textPx,textPx*available/longest);
        for(int i=0;i<footer.getChildCount();i++){
            LinearLayout item=(LinearLayout)footer.getChildAt(i);
            item.getChildAt(0).setVisibility(icons ? View.VISIBLE : View.GONE);
            TextView title=(TextView)item.getChildAt(1);
            title.setPadding(icons?dp(4):0,0,0,0);
            title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,labelPx);
        }
        if(nextWide!=wide||nextSmall!=small){
            wide=nextWide;small=nextSmall;update();
        }
    }
    private boolean tabNamesFit(int width){
        TextView name=label("",11,TEXT);
        float room=(width-dp(20))/4f-dp(6);
        for(int title:TITLES)if(name.getPaint().measureText(a.getString(title))+dp(10)>room)return false;
        return true;
    }
    private TextView label(String value,int size,int color){
        TextView t=text(value,size,color);t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    private void clickable(View v,int background,Runnable run){
        v.setBackground(target(background,CONTROL));
        v.setFocusable(true);
        v.setOnClickListener(x->run.run());
    }
    private View iconButton(int icon,int title,String id,Runnable action){
        ImageView v=icon(icon,TEXT,44);
        v.setTag(id);v.setPadding(dp(11),dp(11),dp(11),dp(11));
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        v.setContentDescription(a.getString(title));
        if (title != R.string.ar_pin && title != R.string.ar_edit_shortcut)
            androidx.appcompat.widget.TooltipCompat.setTooltipText(v,v.getContentDescription());
        clickable(v,Color.TRANSPARENT,action);
        return v;
    }
    private LinearLayout action(int icon,int name,String id,int color,Runnable action){
        LinearLayout b=layout(false);b.setTag(id);b.setGravity(Gravity.CENTER);
        b.addView(icon(icon,color,17));
        TextView title=label(a.getString(name),12,color);
        title.setPadding(dp(4),0,0,0);
        b.addView(title);
        // The two ways out sound alike. Say what happens to the PC.
        int effect=id.equals("disconnect")?R.string.ar_disconnect_effect:id.equals("quit")?R.string.ar_quit_effect:0;
        b.setContentDescription(a.getString(name)+(effect==0?"":". "+a.getString(effect)));
        if(android.os.Build.VERSION.SDK_INT>=26)b.setTooltipText(b.getContentDescription());
        clickable(b,id.equals("resume")?ACCENT:TILE,action);
        if(id.equals("quit"))b.setBackground(danger(CONTROL));
        return b;
    }
    private void navigation(){
        tabs.removeAllViews();
        if(!page.equals(PAGES[tab])){
            tabs.addView(iconButton(R.drawable.ar_back,R.string.ar_back,"back",this::back));
            int title=page.equals("commands")?R.string.ar_commands:ArrowActions.title(page);
            tabs.addView(label(a.getString(title),16,ACCENT),flex());
        }else for(int i=0;i<4;i++){
            final int n=i;
            boolean active=tab==i;
            int tint=active?ACCENT:MUTED;
            LinearLayout b=layout(!wide);b.setGravity(Gravity.CENTER);
            b.setContentDescription(a.getString(TITLES[i]));
            b.setTag("tab."+PAGES[i]);b.setSelected(active);
            b.addView(icon(ICONS[i],tint,wide||small?20:17));
            if(!small){
                TextView title=label(a.getString(TITLES[i]),wide?14:11,tint);
                if(!wide){
                    title.setPadding(0,dp(1),0,0);
                    title.setGravity(Gravity.CENTER);
                }
                b.addView(title);
            }
            if(android.os.Build.VERSION.SDK_INT>=26)b.setTooltipText(a.getString(TITLES[i]));
            clickable(b,SURFACE,()->choose(n));
            if(active)b.setBackground(current(true,CONTROL));
            LinearLayout.LayoutParams place=cell();place.height=dp(50);
            // The bar of the open tab has the space below the name.
            b.setPadding(0,0,0,dp(5));
            tabs.addView(b,place);
        }
    }
    private void refresh(boolean resetScroll){
        if(!showing())return;
        View focused=root.findFocus();
        Object tag=focused==null?null:focused.getTag();
        placePanel();
        profile.setText(host.profile());
        headerDescription();
        navigation();
        int y=resetScroll?0:scroll.getScrollY();
        content.removeAllViews();
        LinearLayout line=null;
        int column=0;
        for(Row item:host.rows(page)){
            if(item.icon==0){
                line=null;column=0;
                TextView heading=text(item.label,12,MUTED);
                androidx.core.view.ViewCompat.setAccessibilityHeading(heading,true);
                content.addView(heading);
                continue;
            }
            if(column==0){
                line=layout(false);content.addView(line);
            }
            LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,-2,1);
            params.setMargins(dp(2),dp(3),dp(2),dp(3));
            line.addView(row(item),params);
            column=wide?1-column:0;
        }
        scroll.scrollTo(0,y);
        if(!root.isInTouchMode()){
            View target=tag==null?null:root.findViewWithTag(tag);
            if(target==null || !target.isEnabled()){
                target=content.focusSearch(View.FOCUS_DOWN);
                if(target==null || !isInside(target,content))target=tabs.getChildAt(page.equals(PAGES[tab])?tab:0);
            }
            target.requestFocus();
        }
    }
    private static boolean isInside(View v,ViewGroup parent) {
        for(ViewParent p=v.getParent();p!=null;p=p.getParent())if(p==parent)return true;
        return false;
    }
    private void headerDescription(){
        ((View)profile.getParent()).setContentDescription(a.getString(R.string.ar_switch_profile)+", "+profile.getText());
    }
    private View row(Row item){
        boolean enabled=item.blocked.isEmpty();
        LinearLayout container=layout(false);
        container.setBackground(shape(SURFACE,CONTROL));
        LinearLayout main=layout(false);
        main.setTag("row."+item.id);main.setPadding(dp(11),dp(4),dp(2),dp(4));
        main.setMinimumHeight(dp(52));
        main.addView(icon(item.icon,item.selected||Boolean.TRUE.equals(item.checked)?ACCENT:FAINT,20));
        LinearLayout texts=layout(true);texts.setPadding(dp(4),0,0,0);
        TextView title=text(item.label,14,TEXT);title.setPadding(dp(5),dp(2),0,dp(2));
        title.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        texts.addView(title);
        String help=enabled?item.hint:item.blocked;
        if(!help.isEmpty()){
            TextView detail=text(help,12,MUTED);detail.setPadding(dp(5),0,0,dp(2));
            texts.addView(detail);
        }
        main.addView(texts,flex());
        Runnable use=()->{
            if(!enabled||!showing())return;
            item.run.run(); update();
        };
        if(item.checked!=null){
            Switch toggle=new Switch(a);
            toggle.setTag("switch."+item.id);
            toggle.setChecked(item.checked);
            tint(toggle,item.checked);
            if(!enabled)toggle.setAlpha(FADED);
            toggle.setEnabled(enabled);toggle.setFocusable(false);
            toggle.setContentDescription(item.label);
            toggle.setOnCheckedChangeListener((v,on)->{if(on!=item.checked)use.run();});
            main.addView(toggle);
        }else if(item.selected||item.child)main.addView(icon(item.selected?R.drawable.ar_check:R.drawable.ar_next,item.selected?ACCENT:MUTED,20));
        clickable(main,Color.TRANSPARENT,use);
        main.setContentDescription(item.label+(help.isEmpty()?"":", "+help)+(item.checked==null?"":", "+a.getString(item.checked?R.string.ar_on:R.string.ar_off)));
        main.setEnabled(enabled);
        // The reason stays readable. Only what can't be used fades.
        if(!enabled){main.getChildAt(0).setAlpha(FADED);title.setAlpha(.7f);}
        container.addView(main,flex());
        if(item.edit!=null){
            View pencil=iconButton(R.drawable.ar_edit,R.string.ar_edit_shortcut,"edit."+item.id,item.edit);
            pencil.setContentDescription(a.getString(R.string.ar_edit_label,item.label));
            androidx.appcompat.widget.TooltipCompat.setTooltipText(pencil,pencil.getContentDescription());
            container.addView(pencil);
        }
        if(item.pin!=null){
            View p=iconButton(R.drawable.ar_pin,R.string.ar_pin,"pin."+item.id,()->{item.pin.run();update();});
            p.setSelected(item.pinned);
            p.setContentDescription(a.getString(item.pinned?R.string.ar_unpin:R.string.ar_pin,item.label));
            androidx.appcompat.widget.TooltipCompat.setTooltipText(p,p.getContentDescription());
            ((ImageView)p).setColorFilter(item.pinned?ACCENT:0xffa2889c);
            p.setPadding(dp(13),dp(13),dp(13),dp(13));
            container.addView(p);
        }
        return container;
    }
}
