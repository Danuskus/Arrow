package com.limelight.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;
import com.limelight.R;
import java.util.Locale;

/** One modal editor for both screens, with a separate draft per invocation. */
public final class ArrowLayoutEditor extends ArrowStyle {
    final ArrowBoard board;
    final Dialog dialog;
    final ArrowEditorCanvas canvas;
    private final Runnable switchProfiles;
    private final TextView hint;
    private final Button undo,redo,properties,arrange,assign;
    private final Button[] modes=new Button[5];
    private final LinearLayout controls,header;
    private final TextView title;
    private final HorizontalScrollView labels,actionStrip;
    private final Button cancel,save,tryButton;
    private final FrameLayout stage;
    private final View tools;
    private final TextView held;
    ArrowTryPanel trying;
    private float[] waiting;
    private ArrowPlayLayout.Screen waitingScreen;
    private final TextView scope;
    private final LinearLayout actions;
    private final Button automatic,shape,styleButton,duplicate;
    private final ArrowStylePanel stylePanel;
    private boolean styling,compactNow;
    private AlertDialog pop;
    private boolean jump,committed;
    public boolean committed(){return committed;}
    boolean restyled(){return committed && board.restyled;}

    /** The gamepad and the video on one screen, as play divides it. */
    public ArrowLayoutEditor(Activity activity,ArrowPlayLayout.Screen screen,float density,Runnable profiles){
        this(activity,new ArrowBoard(activity,screen,density),profiles);
    }
    public ArrowLayoutEditor(Activity activity,boolean rear,int width,int height,float density,Runnable profiles){
        this(activity,new ArrowBoard(activity,rear,width,height,density),profiles);
    }
    private ArrowLayoutEditor(Activity activity,ArrowBoard draft,Runnable profiles){
        super(activity);
        board=draft;
        final boolean rear=board.rear;
        switchProfiles=profiles;
        dialog=new Dialog(a,R.style.ArrowEditorTheme){
            @Override public void onBackPressed(){ requestExit(); }
        };
        dialog.setCanceledOnTouchOutside(false);
        LinearLayout.LayoutParams pickerRow=new LinearLayout.LayoutParams(-1,-2);
        LinearLayout.LayoutParams pickerCompact=flex();
        LinearLayout root=new LinearLayout(a){
            @Override protected void onMeasure(int widthSpec,int heightSpec){
                // On landscape phones reuse the title row for the scrollable control picker.
                boolean compact=MeasureSpec.getSize(heightSpec)<dp(440);
                if(compact && labels.getParent()==this){
                    removeView(labels);
                    header.addView(labels,0,pickerCompact);
                }else if(!compact && labels.getParent()==header){
                    header.removeView(labels);
                    addView(labels,getChildCount()-1,pickerRow);
                }
                stylePanel.compact(compact);
                title.setVisibility(compact?GONE:VISIBLE);
                if(compact!=compactNow){
                    // Without the title, the first label says what is being edited.
                    compactNow=compact;
                    if(controls.getChildCount()>0 && controls.getChildAt(0)==scope && board.mode!=ArrowBoard.Mode.PICTURE)
                        scope.setVisibility(compact?VISIBLE:GONE);
                }
                hint.setVisibility(compact?GONE:trying!=null?INVISIBLE:VISIBLE);
                super.onMeasure(widthSpec,heightSpec);
            }
            @Override public void onWindowFocusChanged(boolean focused){
                super.onWindowFocusChanged(focused);
                // A screen change waits while a dialog is open, because its numbers belong to the old panel.
                if(focused)post(ArrowLayoutEditor.this::moveIfWaiting);
            }
        };
        root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(BG);
        root.setPadding(dp(8),dp(5),dp(8),dp(6));
        header=layout(false);root.addView(header);
        title=text("",16,TEXT);title.setTag("title");title.setMaxLines(2);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setTypeface(Typeface.DEFAULT_BOLD);header.addView(title,flex());
        tryButton=button(a.getString(R.string.ar_try),this::toggleTry);tryButton.setTag("try");add(header,tryButton);
        cancel=button("Cancel",this::requestExit);add(header,cancel);
        save=button("Save",this::save);style(save,true);add(header,save);
        hint=text("",13,MUTED);hint.setMinLines(1);hint.setMaxLines(2);
        hint.setEllipsize(android.text.TextUtils.TruncateAt.END);root.addView(hint);

        stage=new FrameLayout(a);
        root.addView(stage,new LinearLayout.LayoutParams(-1,0,1));
        canvas=new ArrowEditorCanvas(a,board,this::refresh);
        FrameLayout.LayoutParams panel=new FrameLayout.LayoutParams(-1,-1);panel.topMargin=dp(58);
        stage.addView(canvas,panel);
        LinearLayout bar=layout(false);bar.setBackground(shape(0xf9251421,15));bar.setPadding(dp(3),dp(2),dp(4),dp(2));
        Button grip=button("⠿",()->bar.setY(0));grip.setTextSize(20);grip.setContentDescription("Drag editor tools. Tap to return to the top.");
        movable(grip,bar,stage);
        bar.addView(grip);
        ImageButton plus=new ArrowToolbarOrder(a,new ArrowToolbarSettings(a),this::refresh,null)
                .icon(R.drawable.ar_plus,a.getString(R.string.ar_new_button));
        plus.setOnClickListener(v->editButton(true));
        plus.setTag("add.button");
        androidx.appcompat.widget.TooltipCompat.setTooltipText(plus,plus.getContentDescription());
        bar.addView(plus);
        LinearLayout commands=layout(false);
        String[] names={"Select","Move","Resize","Visibility",a.getString(R.string.ar_picture)};
        for(int i=0;i<names.length;i++){
            final ArrowBoard.Mode mode=ArrowBoard.Mode.values()[i];
            modes[i]=button(names[i],()->{
                boolean window=board.mode==ArrowBoard.Mode.PICTURE || mode==ArrowBoard.Mode.PICTURE;
                board.setMode(mode);
                if(mode==ArrowBoard.Mode.PICTURE)styling(false);
                // The preview shows the whole window only while the picture moves.
                if(window)canvas.refit();
                refresh();
            });
            add(commands,modes[i]);
        }
        add(commands,button("Grid",this::grid));
        undo=button("Undo",()->{board.undo();refresh();});add(commands,undo);
        redo=button("Redo",()->{board.redo();refresh();});add(commands,redo);
        bar.addView(faded(strip(commands)),new LinearLayout.LayoutParams(-2,-2));
        tools=bar;
        stage.addView(bar,new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL));
        held=text("",14,TEXT);
        held.setTag("held");
        held.setBackground(shape(SURFACE,15));held.setGravity(Gravity.CENTER);
        held.setPadding(dp(14),dp(8),dp(14),dp(8));
        held.setVisibility(View.GONE);
        held.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        FrameLayout.LayoutParams status=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        status.setMargins(dp(4),dp(6),dp(4),0);
        stage.addView(held,status);
        stage.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if(r-l!=or-ol||b-t!=ob-ot) {bar.setTranslationX(0);bar.setTranslationY(0);}
        });

        modes[ArrowBoard.Mode.PICTURE.ordinal()].setVisibility(board.screen==null?View.GONE:View.VISIBLE);
        scope=text("",13,TEXT);scope.setPadding(dp(8),dp(10),dp(8),dp(10));scope.setTag("scope");
        controls=layout(false);labels=faded(strip(controls));root.addView(labels);
        actions=layout(false);
        assign=button("Assign",()->editButton(false));add(actions,assign);
        styleButton=button(a.getString(R.string.ar_style),()->{styling(true);refresh();});
        styleButton.setTag("style");add(actions,styleButton);
        duplicate=button(a.getString(R.string.ar_duplicate),this::duplicate);
        duplicate.setTag("duplicate");add(actions,duplicate);
        properties=button("Properties",this::properties);add(actions,properties);
        arrange=button("Arrange",this::arrange);add(actions,arrange);
        if(rear){
            add(actions,button("Fit pads",this::fitPads));
        }
        automatic=button(a.getString(R.string.ar_picture_auto),()->{board.automaticPicture();refresh();});
        automatic.setTag("picture.auto");add(actions,automatic);
        shape=button(a.getString(R.string.ar_picture_shape),()->{board.setFreeShape(!board.freeShape);refresh();});
        shape.setTag("picture.shape");add(actions,shape);
        add(actions,button("Haptics",this::haptics));
        add(actions,button("Profiles",this::profiles));
        add(actions,button("Reset",this::reset));
        actionStrip=faded(strip(actions));root.addView(actionStrip);
        stylePanel=new ArrowStylePanel(a,board,canvas::cancelGesture,canvas::invalidate,this::refresh,this::everywhere,()->{styling(false);refresh();});
        stylePanel.view.setVisibility(View.GONE);
        root.addView(stylePanel.view);
        dialog.setContentView(root);
        refresh();
    }

    public void show(Runnable dismissed){
        dialog.setOnDismissListener(d->{
            if(pop!=null)pop.dismiss();
            stopTry();
            dismissed.run();
            if(jump&&!a.isFinishing())switchProfiles.run();
        });
        dialog.show();
    }
    public void dismiss(){dialog.dismiss();}
    /** Lets go of everything held in Try mode. The draft stays open. */
    public void pause(){if(trying!=null)trying.release();canvas.cancelGesture();}

    /** Moves the draft to the panel play now has. Unsaved edits, undo and redo come along. */
    public void retarget(int width,int height,float density){
        if(board.rear||width<2||height<2)return;
        waiting=new float[]{width,height,density};
        waitingScreen=null;
        moveIfWaiting();
    }
    public void retarget(ArrowPlayLayout.Screen screen,float density){
        if(board.rear||!screen.usable())return;
        waiting=new float[]{screen.panel.width(),screen.panel.height(),density};
        waitingScreen=screen;
        moveIfWaiting();
    }
    private void moveIfWaiting(){
        if(waiting==null || (pop!=null&&pop.isShowing()))return;
        float[] to=waiting;waiting=null;
        ArrowPlayLayout.Screen screen=waitingScreen;waitingScreen=null;
        if(board.state.on(to[0]/to[2],to[1]/to[2],to[2]) && (screen==null || screen.same(board.screen)))return;
        boolean resume=trying!=null;
        stopTry();
        canvas.cancelGesture();
        if(screen!=null)board.retarget(screen,to[2]);
        else board.retarget((int)to[0],(int)to[1],to[2]);
        canvas.refit();
        refresh();
        if(resume)toggleTry();
    }

    /** The real controls from this draft. They answer on screen only. */
    private void toggleTry(){
        if(trying!=null){stopTry();refresh();return;}
        canvas.cancelGesture();
        String[] last={""};
        trying=new ArrowTryPanel(a,board,names->{
            if(!names.isEmpty())last[0]=android.text.TextUtils.join(" + ",names);
            held.setText(!names.isEmpty()?a.getString(R.string.ar_try_held,last[0]):
                    last[0].isEmpty()?a.getString(R.string.ar_try_ready):a.getString(R.string.ar_try_last,last[0]));
        });
        FrameLayout.LayoutParams panel=new FrameLayout.LayoutParams((FrameLayout.LayoutParams)canvas.getLayoutParams());
        stage.addView(trying,stage.indexOfChild(canvas)+1,panel);
        held.setText(R.string.ar_try_ready);
        showTools(false);
    }
    private void stopTry(){
        if(trying==null)return;
        ArrowTryPanel old=trying;
        trying=null;
        old.release();
        stage.removeView(old);
        showTools(true);
    }
    private void showTools(boolean show){
        // Keep their space so the controls don't move between editing and trying.
        int hidden=show?View.VISIBLE:View.INVISIBLE;
        for(View v:new View[]{canvas,tools,labels,styling?stylePanel.view:actionStrip})v.setVisibility(hidden);
        // The header keeps its height through the Try button.
        cancel.setVisibility(show?View.VISIBLE:View.GONE);save.setVisibility(show?View.VISIBLE:View.GONE);
        hint.requestLayout();
        held.setVisibility(show?View.GONE:View.VISIBLE);
        tryButton.setText(show?R.string.ar_try:R.string.ar_try_done);
        style(tryButton,!show);
    }
    private void requestExit(){
        if(trying!=null){toggleTry();return;}
        if(!board.dirty()){dialog.cancel();return;}
        if(pop!=null && pop.isShowing())return;
        pop=new AlertDialog.Builder(a).setMessage(R.string.ar_discard_layout)
                .setNegativeButton(R.string.ar_keep_editing,null)
                .setPositiveButton(R.string.ar_discard,(d,i)->dialog.cancel()).show();
    }
    private void save(){
        // Nothing changed, so there is nothing to write.
        if(!board.dirty()){dialog.dismiss();return;}
        String problem=board.save();
        if(problem!=null){Toast.makeText(a,problem,Toast.LENGTH_LONG).show();return;}
        committed=true;dialog.dismiss();
    }
    private void movable(View grip,View bar,FrameLayout stage){
        grip.setOnTouchListener(new View.OnTouchListener(){
            float x,y,ox,oy;boolean moved;
            public boolean onTouch(View v,MotionEvent e){
                switch(e.getActionMasked()){
                    case MotionEvent.ACTION_DOWN:x=e.getRawX();y=e.getRawY();ox=bar.getX();oy=bar.getY();moved=false;break;
                    case MotionEvent.ACTION_MOVE:
                        float dx=e.getRawX()-x,dy=e.getRawY()-y;
                        if(Math.hypot(dx,dy)>dp(4))moved=true;
                        if(moved){
                            bar.setX(Math.max(0,Math.min(stage.getWidth()-bar.getWidth(),ox+dx)));
                            bar.setY(Math.max(0,Math.min(stage.getHeight()-bar.getHeight(),oy+dy)));
                        }break;
                    case MotionEvent.ACTION_UP: if(!moved){bar.setTranslationX(0);grip.performClick();}break;
                    case MotionEvent.ACTION_CANCEL:bar.setX(ox);bar.setY(oy);break;
                }
                return true;
            }
        });
    }
    /** Shows that there is more to swipe to. */
    private HorizontalScrollView faded(HorizontalScrollView s){
        s.setHorizontalFadingEdgeEnabled(true);s.setFadingEdgeLength(dp(20));
        return s;
    }
    private void styling(boolean on){
        board.end(true);
        styling=on;
        stylePanel.view.setVisibility(on?View.VISIBLE:View.GONE);
        actionStrip.setVisibility(on?View.GONE:View.VISIBLE);
    }
    private String layoutName(boolean rear,boolean xbox){
        return a.getString(rear?R.string.ar_layout_cover:xbox?R.string.ar_handheld:R.string.ar_classic);
    }
    private void duplicate(){
        canvas.cancelGesture();
        if(!board.canDuplicate())return;
        String name=board.item(board.first()).label();
        if(board.duplicate()){
            refresh();
            hint.setText(a.getString(R.string.ar_duplicated,name));
            canvas.announceForAccessibility(hint.getText());
            return;
        }
        pop=new AlertDialog.Builder(a).setTitle(R.string.ar_duplicate_full)
                .setMessage(a.getString(R.string.ar_duplicate_full_help,layoutName(false,board.xbox),ArrowCoverLayout.MAX_FRONT))
                .setPositiveButton(android.R.string.ok,null).show();
    }
    /** Says exactly what a whole-profile look touches before anything changes. */
    private void everywhere(){
        if(board.selection.isEmpty())return;
        ArrowRestyle look=board.everywhere();
        if(look.empty()){
            pop=new AlertDialog.Builder(a).setTitle(R.string.ar_style_all).setMessage(R.string.ar_style_all_mixed)
                    .setPositiveButton(android.R.string.ok,null).show();
            return;
        }
        String keep=a.getString(R.string.ar_style_unchanged);
        StringBuilder layouts=new StringBuilder();
        for(int n=0;n<3;n++){
            boolean cover=n==2,split=n==1,open=cover?board.rear:!board.rear && board.xbox==split;
            int extras=0;
            if(!cover){
                if(open){for(ArrowBoard.Item i:board.state.items)if(i.custom)extras++;}
                else extras=ArrowCoverLayout.loadExtras(a,split).length;
            }
            layouts.append("\n•  ").append(layoutName(cover,split));
            if(extras>0)layouts.append(a.getResources().getQuantityString(R.plurals.ar_style_with_custom,extras,extras));
            if(open)layouts.append("  ·  ").append(a.getString(R.string.ar_style_open));
        }
        pop=new AlertDialog.Builder(a).setTitle(a.getString(R.string.ar_style_all_title,board.profiles.activeName()))
                .setMessage(a.getString(R.string.ar_style_all_help,look.color==null?keep:a.getString(look.color.label),
                        look.opacity<0?keep:look.opacity+"%",layouts))
                .setPositiveButton(R.string.ar_style_all_yes,(d,i)->{board.restyle(look);refresh();})
                .setNegativeButton(android.R.string.cancel,null).show();
    }
    private void enabled(Button b,boolean value){b.setEnabled(value);b.setAlpha(value?1f:.45f);}
    private void refresh(){
        moveIfWaiting();
        for(int i=0;i<modes.length;i++)style(modes[i],board.mode.ordinal()==i);
        enabled(save,board.dirty());
        enabled(undo,!board.undo.isEmpty());enabled(redo,!board.redo.isEmpty());
        int n=board.selection.size();
        enabled(styleButton,n>0);
        duplicate.setVisibility(board.canDuplicate()?View.VISIBLE:View.GONE);
        enabled(properties,n==1);enabled(arrange,n>1);enabled(assign,n==1);
        assign.setVisibility(board.rear || (n==1 && board.item(board.first()).custom)?View.VISIBLE:View.GONE);
        if(n==1)assign.setText("Assign  ·  "+board.item(board.first()).label());
        else assign.setText("Assign");
        String tip;
        switch(board.mode){
            case SELECT:
                tip=n>1?n+" selected  ·  Size reference is "+board.item(board.first()).label()+"  ·  Move, Resize or Arrange":
                        "Tap controls to select them, then choose Move, Resize or Arrange";
                break;
            case RESIZE:tip=board.match<0?"Drag to scale, or tap the control to resize then a reference":"Tap the control whose size you want to copy";break;
            case PICTURE:tip=a.getString(board.freeShape?R.string.ar_picture_tip_free:R.string.ar_picture_tip);break;
            case VISIBILITY:tip="Tap to show or hide. Hidden controls have an ×.";break;
            default:tip=(board.rear?"Grip view  ·  ":"")+"Drag to move  ·  Tap Select to edit a group";break;
        }
        if(styling)tip=a.getString(R.string.ar_style_tip);
        String profile=board.profiles.activeName(),startup=board.profiles.startup();
        boolean starts=startup.equals(board.profile);
        String target=profile+"  ·  "+layoutName(board.rear,board.xbox);
        title.setText(target);
        star(title,starts);
        // The profile being edited isn't always the one a stream opens with.
        hint.setText(starts?tip:a.getString(R.string.ar_starts_with,board.profiles.name(startup))+"   /   "+tip);
        controls.removeAllViews();
        boolean picture=board.mode==ArrowBoard.Mode.PICTURE;
        // The picture has its own actions. The others work on a selected control.
        for(int i=0;i<actions.getChildCount();i++){
            View v=actions.getChildAt(i);
            if(v==assign||v==duplicate)continue;
            v.setVisibility((v==automatic||v==shape)==picture?View.VISIBLE:View.GONE);
        }
        if(picture){
            assign.setVisibility(View.GONE);duplicate.setVisibility(View.GONE);
            enabled(automatic,board.picture()!=null);
            style(shape,!board.freeShape);
            scope.setText(scope());scope.setVisibility(View.VISIBLE);star(scope,false);
            controls.addView(scope);
            canvas.invalidate();
            return;
        }
        scope.setText(target);scope.setVisibility(compactNow?View.VISIBLE:View.GONE);star(scope,starts);
        controls.addView(scope);
        java.util.Map<String,Integer> seen=new java.util.HashMap<>();
        for(int i=0;i<board.count();i++){
            final int which=i;
            ArrowBoard.Item item=board.item(i);
            String label=(board.rear?"0"+(i+1)+"  ":"")+(item.visible?"":"× ")+item.label();
            // Copies share a name, so the list numbers them.
            if(item.custom && !board.rear){
                Integer before=seen.get(item.label());
                int copy=before==null?1:before+1;
                seen.put(item.label(),copy);
                if(copy>1)label+="  "+copy;
            }
            Button b=button(label,()->{
                if(board.mode==ArrowBoard.Mode.MOVE)board.select(which);else board.tap(which);
                refresh();
            });
            style(b,board.selection.contains(i));add(controls,b);
        }
        if(styling)stylePanel.refresh();
        canvas.invalidate();
    }
    private void star(TextView v,boolean on){
        android.graphics.drawable.Drawable d=on?androidx.appcompat.content.res.AppCompatResources.getDrawable(a,R.drawable.ar_star):null;
        if(d!=null){d=d.mutate();d.setTint(ACCENT);d.setBounds(0,0,dp(16),dp(16));}
        v.setCompoundDrawablePadding(dp(6));
        v.setCompoundDrawablesRelative(d,null,null,null);
        v.setContentDescription(on?a.getString(R.string.ar_startup_name,v.getText()):null);
    }
    /** Which layout and screen a picture is saved for, in plain words. */
    private String scope(){
        boolean open=board.screen.key.startsWith("open_"),land=board.screen.key.endsWith("land");
        boolean folds=android.os.Build.VERSION.SDK_INT>=android.os.Build.VERSION_CODES.R &&
                a.getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_SENSOR_HINGE_ANGLE);
        String place=a.getString(land?R.string.ar_landscape:R.string.ar_portrait);
        if(folds)place=a.getString(open?R.string.ar_unfolded:R.string.ar_folded)+" · "+place;
        return a.getString(R.string.ar_picture_scope,board.profiles.activeName(),
                a.getString(board.xbox?R.string.ar_handheld:R.string.ar_classic),place);
    }
    private void confirm(String question,String yes,Runnable done){
        pop=new AlertDialog.Builder(a).setMessage(question).setPositiveButton(yes,(d,i)->done.run()).setNegativeButton("Cancel",null).show();
    }
    private void reset(){
        confirm(board.rear?"Restore the default layout on this screen only? You can undo this before saving.":
                "Restore the default controls and the automatic picture on this screen only? You can undo this before saving.","Reset",()->{board.reset();refresh();});
    }
    private void profiles(){
        Runnable go=()->{jump=true;dialog.dismiss();};
        if(board.dirty())confirm("Discard unsaved layout changes and switch profiles?","Discard",go);else go.run();
    }
    private void fitPads(){
        int count=0;
        for(ArrowBoard.Item it:board.state.items)if(it.visible)count++;
        if(count==0)return;
        int rows=(count+1)/2;
        board.edit(()->{
            int k=0;
            for(ArrowBoard.Item it:board.state.items)if(it.visible){
                float dx=board.w/2,dy=board.h/rows;
                float w=dx*.92f,h=dy*.92f;
                if(it.round)w=h=Math.min(w,h);
                it.box=ArrowSnap.fit((k%2+.5f)*dx,(k/2+.5f)*dy,w,h,board.w,board.h);
                k++;
            }
        });
        refresh();
    }
    private void arrange(){
        String[] names={"Match size to "+board.item(board.first()).label()+" (first selection)","Align in a row","Align in a column","Equal horizontal gaps",
                        "Equal vertical gaps","Mirror left / right","Mirror top / bottom"};
        pop=new AlertDialog.Builder(a).setTitle("Arrange "+board.selection.size()+" controls")
                .setItems(names,(d,i)->{board.arrange(ArrowBoard.Tool.values()[i]);refresh();}).setNegativeButton("Cancel",null).show();
    }
    private void editButton(boolean adding){
        int index=adding?board.freeSlot():board.first();
        if(index<0){
            Toast.makeText(a,board.rear?R.string.ar_no_pads:R.string.ar_no_buttons,Toast.LENGTH_LONG).show();
            return;
        }
        pop=new ArrowButtonDialog(a,board,index,adding,()->{
            refresh();
            if(board.rear && adding){
                hint.setText(R.string.ar_fit_tip);
                if(hint.getVisibility()!=View.VISIBLE)Toast.makeText(a,R.string.ar_fit_tip,Toast.LENGTH_SHORT).show();
            }
        }).show();
    }
    private void haptics(){
        String title=board.rear?"Cover vibrations":"Gamepad vibrations";
        pop=new AlertDialog.Builder(a).setTitle(title).setSingleChoiceItems(new String[]{"Off","On"},board.state.haptics?1:0,(d,n)->{
            board.edit(()->board.state.haptics=n==1);d.dismiss();refresh();
            if(n==1)canvas.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
        }).setNegativeButton("Cancel",null).show();
    }
    private void grid(){
        ArrowGrid g=board.state.grid.copy();
        LinearLayout body=layout(true);
        RadioGroup steps=new RadioGroup(a);steps.setOrientation(RadioGroup.HORIZONTAL);
        body.addView(text("Spacing in dp",14,MUTED));
        HorizontalScrollView gridSteps=new HorizontalScrollView(a);gridSteps.addView(steps);body.addView(gridSteps);
        for(int size:ArrowGrid.SPACING){
            RadioButton b=new RadioButton(a);b.setId(View.generateViewId());b.setText(""+size);b.setTextColor(TEXT);
            b.setButtonTintList(ColorStateList.valueOf(ACCENT));steps.addView(b);
            b.setChecked(size==g.spacing);
            b.setOnClickListener(v->g.spacing=size);
        }
        CheckBox dots=check("Show grid",g.visible),grid=check("Snap to grid",g.grid),centers=check("Snap to centers",g.centers),
                edges=check("Snap to edges",g.edges),sizes=check("Snap to sizes",g.sizes);
        for(CheckBox b:new CheckBox[]{dots,grid,centers,edges,sizes})body.addView(b);
        pop=new AlertDialog.Builder(a).setTitle("Grid & snapping").setView(scroll(body)).setPositiveButton("Apply",(d,i)->{
            g.visible=dots.isChecked();g.grid=grid.isChecked();g.centers=centers.isChecked();g.edges=edges.isChecked();g.sizes=sizes.isChecked();
            board.edit(()->board.state.grid=g);refresh();
        }).setNegativeButton("Cancel",null).show();
    }
    private static float number(EditText e){
        try {
            float value=Float.parseFloat(e.getText().toString().replace(',','.'));
            return Float.isNaN(value)||Float.isInfinite(value)?-1:value;
        } catch (NumberFormatException bad){return -1;}
    }
    private String format(float value){return String.format(Locale.US,"%.2f",value).replaceAll("\\.00$","");}
    private void properties(){
        if(board.first()<0)return;
        ArrowBoard.Item it=board.item(board.first());RectF b=it.box;
        LinearLayout body=layout(true);
        String[] labels={"Width","Height","X","Y","Opacity %"};
        float[] start={b.width(),b.height(),b.left,b.top,it.opacity};
        EditText[] fields=new EditText[5];
        body.addView(text("Position from top left in dp  ·  "+Math.round(board.w)+" × "+Math.round(board.h),13,MUTED));
        for(int i=0;i<5;i++){
            LinearLayout row=layout(false);
            row.addView(text(labels[i],14,TEXT),flex());
            EditText f=new EditText(a);fields[i]=f;
            f.setContentDescription(labels[i]);f.setTextColor(TEXT);f.setTextSize(15);
            f.setSingleLine(true);f.setGravity(Gravity.CENTER);
            f.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
            f.setText(format(start[i]));f.setSelectAllOnFocus(true);
            add(row,button("−",()->f.setText(format(Math.max(0,number(f)-1)))));
            row.addView(f,new LinearLayout.LayoutParams(dp(80),-2));
            add(row,button("+",()->f.setText(format(number(f)+1))));
            body.addView(row);
        }
        CheckBox lock=check("Lock aspect ratio",it.lock);body.addView(lock);
        CheckBox round=check("Round button",it.round);
        if(board.rear && !it.square)body.addView(round);
        CheckBox visible=check("Visible",it.visible);body.addView(visible);
        boolean[] busy={false};
        float[] ratio={it.round&&it.lock?1:b.width()/b.height()};
        Runnable update=()->{
            if(round.isChecked()&&board.rear){lock.setChecked(true);lock.setEnabled(false);}
            else lock.setEnabled(true);
            ratio[0]=round.isChecked()?1:b.width()/b.height();
            if(lock.isChecked())fields[1].setText(format(number(fields[0])/ratio[0]));
        };
        lock.setOnClickListener(v->update.run());
        round.setOnClickListener(v->{
            if(round.isChecked())fields[0].setText(format(Math.min(number(fields[0]),number(fields[1]))));
            update.run();
        });
        if(it.fixed())lock.setEnabled(false);
        for(int i=0;i<2;i++){
            final int ix=i;
            fields[i].addTextChangedListener(new android.text.TextWatcher(){
                public void beforeTextChanged(CharSequence s,int start,int count,int after){}
                public void onTextChanged(CharSequence s,int start,int before,int count){}
                public void afterTextChanged(android.text.Editable t){
                    if(busy[0]||!lock.isChecked()||number(fields[ix])<=0)return;
                    busy[0]=true;
                    fields[1-ix].setText(format(ix==0?number(fields[ix])/ratio[0]:number(fields[ix])*ratio[0]));
                    busy[0]=false;
                }
            });
        }
        TextView problem=text("",13,0xffff858f);body.addView(problem);
        AlertDialog d=new AlertDialog.Builder(a).setTitle(it.label()+"  ·  Properties").setView(scroll(body))
                .setPositiveButton("Apply",null).setNegativeButton("Cancel",null).create();
        pop=d;d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            float width=number(fields[0]),height=number(fields[1]),x=number(fields[2]),y=number(fields[3]),opacity=number(fields[4]);
            if(width<1||height<1||x<0||y<0||x+width>board.w+.02f||y+height>board.h+.02f||opacity<0||opacity>100){
                problem.setText("Keep the button on the panel and opacity between 0 and 100.");return;
            }
            if((round.isChecked()&&it.custom || it.square) && Math.abs(width-height)>.02f){
                problem.setText(R.string.ar_equal_size);return;
            }
            board.edit(()->{
                it.box=ArrowSnap.fit(x+width/2,y+height/2,width,height,board.w,board.h);
                it.visible=visible.isChecked();it.opacity=Math.round(opacity);
                it.round=round.isChecked();it.lock=it.fixed()||lock.isChecked();
            });d.dismiss();refresh();
        });
    }
}
