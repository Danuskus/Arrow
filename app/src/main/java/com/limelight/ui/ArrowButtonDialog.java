package com.limelight.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Typeface;
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.widget.*;
import com.limelight.R;
import com.limelight.binding.input.ArrowControllerOverlay.Key;
import com.limelight.ui.ArrowCoverLayout.Mode;
import java.util.List;

/** Edits a private copy. Only Apply changes the layout draft. Never sends input. */
final class ArrowButtonDialog extends ArrowStyle {
    private final ArrowBoard board;
    private final ArrowBoard.Item draft;
    private final int index;
    private final boolean adding;
    private final Runnable changed;
    private final LinearLayout body;
    private final EditText caption,chord;
    private final List<ArrowShortcut> saved;
    private final TextView explanation;
    private final LinearLayout keys,typing,icons;
    private final Button[] source,mode;
    private final Button[] choices=new Button[Key.OFF.ordinal()];
    private Key controller;
    private int shape;
    private boolean keyboard;

    ArrowButtonDialog(Activity a,ArrowBoard board,int index,boolean adding,Runnable changed){
        super(a);
        this.board=board;this.index=index;this.adding=adding;this.changed=changed;
        draft=adding?board.newButton():board.item(index).copy();
        controller=draft.key==null || draft.key==Key.OFF?Key.A:draft.key;
        keyboard=draft.shortcut!=null;
        saved=new ArrowToolbarSettings(a).shortcuts();
        body=layout(true);
        section(R.string.ar_input);
        source=segments(R.array.ar_sources,keyboard?1:0,this::source);
        keys=layout(true);body.addView(keys);
        LinearLayout line=null;
        for(int i=0;i<choices.length;i++){
            if(i%6==0){line=layout(false);keys.addView(line);}
            Key key=Key.values()[i];
            Button option=button(key.label,()->{controller=key;updateKeys();});
            compact(option);
            option.setTag("key."+key.name());
            choices[i]=option;line.addView(option,cell());
        }
        typing=layout(true);body.addView(typing);
        chord=field(R.string.ar_key_example,80);
        typing.addView(chord);
        if(keyboard)chord.setText(draft.shortcut.chord);
        if(!saved.isEmpty()){
            typing.addView(text(a.getString(R.string.ar_use_saved),13,MUTED));
            LinearLayout shortcuts=layout(false);typing.addView(strip(shortcuts));
            for(ArrowShortcut shortcut:saved)add(shortcuts,button(shortcut.label,()->use(shortcut)));
        }
        section(R.string.ar_behavior);
        mode=segments(R.array.ar_modes,draft.behavior.ordinal(),this::behavior);
        explanation=text("",13,MUTED);body.addView(explanation);
        section(R.string.ar_face);
        caption=field(R.string.ar_caption,16);
        if(!draft.caption.isEmpty())caption.setText(draft.caption);
        else if(keyboard)caption.setText(draft.shortcut.label);
        body.addView(caption);
        icons=layout(false);body.addView(strip(icons));
        add(icons,button(a.getString(R.string.ar_text),()->symbol(0)));
        ArrowToolbarOrder style=new ArrowToolbarOrder(a,new ArrowToolbarSettings(a),changed,null);
        String[] labels=a.getResources().getStringArray(R.array.ar_symbols);
        for(int i=0;i<ArrowActions.SYMBOLS.length;i++){
            int value=i+1;
            ImageButton v=style.icon(ArrowActions.SYMBOLS[i],labels[i]);
            v.setOnClickListener(b->symbol(value));icons.addView(v);
        }
        section(R.string.ar_shape);
        shape=draft.round?0:draft.square?2:1;
        segments(R.array.ar_shapes,shape,i->shape=i);
        source(keyboard?1:0);
        behavior(draft.behavior.ordinal());
        symbol(draft.symbol);
    }
    private void compact(Button b){
        b.setPadding(dp(1),0,dp(1),0);b.setTextSize(12);
        b.setMinimumWidth(0);b.setMinWidth(0);
        b.setMaxLines(2);
    }
    private void section(int id){
        TextView title=text(a.getString(id),14,TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(dp(3),dp(12),0,dp(6));
        body.addView(title);
    }
    private EditText field(int id,int limit){
        EditText field=new EditText(a);
        field.setSingleLine(true);field.setHint(id);field.setContentDescription(a.getString(id));
        field.setTextColor(TEXT);field.setHintTextColor(MUTED);field.setTextSize(15);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(limit)});
        field.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        return field;
    }
    private Button[] segments(int labels,int selected,androidx.core.util.Consumer<Integer> select){
        String[] names=a.getResources().getStringArray(labels);
        LinearLayout row=layout(false);body.addView(row);
        Button[] buttons=new Button[names.length];
        for(int i=0;i<names.length;i++){
            int value=i;
            Button b=button(names[i],()->{
                for(int n=0;n<buttons.length;n++)style(buttons[n],n==value);
                select.accept(value);
            });
            compact(b);style(b,i==selected);row.addView(b,cell());buttons[i]=b;
        }
        return buttons;
    }
    private void source(int n){
        boolean different=keyboard!=(n==1);
        keyboard=n==1;
        typing.setVisibility(keyboard?View.VISIBLE:View.GONE);
        keys.setVisibility(keyboard?View.GONE:View.VISIBLE);
        if(different){
            behavior(keyboard?0:1);
            if(!keyboard && draft.shortcut!=null && caption.getText().toString().equals(draft.shortcut.label))
                caption.setText("");
        }
        for(int i=0;i<source.length;i++)style(source[i],i==n);
        updateKeys();
    }
    private void updateKeys(){
        for(int i=0;i<choices.length;i++)style(choices[i],i==controller.ordinal());
    }
    private void use(ArrowShortcut key){
        chord.setText(key.chord);caption.setText(key.label);symbol(key.symbol);
    }
    private void behavior(int i){
        draft.behavior=Mode.values()[i];
        for(int n=0;n<mode.length;n++)style(mode[n],i==n);
        explanation.setText(a.getResources().getStringArray(R.array.ar_mode_help)[i]);
    }
    private void symbol(int index){
        draft.symbol=index;
        style((Button)icons.getChildAt(0),index==0);
        for(int n=1;n<icons.getChildCount();n++){
            View v=icons.getChildAt(n);
            v.setBackground(target(n==index?SELECTED:0,CONTROL));v.setSelected(n==index);
        }
    }
    private boolean apply(){
        draft.caption=caption.getText().toString().trim();
        if(keyboard){
            String key=chord.getText().toString().trim();
            try{
                String label=draft.caption.isEmpty()?key.substring(0,Math.min(16,key.length())):draft.caption;
                draft.shortcut=new ArrowShortcut(label,key);
            } catch(IllegalArgumentException invalid){
                chord.requestFocus();chord.setError(invalid.getMessage());return false;
            }
            draft.key=Key.OFF;
        }else{
            draft.key=controller;draft.shortcut=null;
        }
        boolean wasFixed=draft.fixed();
        draft.round=shape==0;draft.square=shape==2;
        if(draft.fixed()){
            float side=Math.min(draft.box.width(),draft.box.height());
            draft.box=ArrowSnap.fit(draft.box.centerX(),draft.box.centerY(),side,side,board.w,board.h);
            draft.lock=true;
        }else if(wasFixed)draft.lock=false;
        draft.visible=true;
        board.applyButton(index,draft);
        changed.run();return true;
    }
    AlertDialog show(){
        AlertDialog.Builder builder=new AlertDialog.Builder(a)
            .setTitle(adding?R.string.ar_new_button:R.string.ar_edit_button)
            .setView(scroll(body)).setPositiveButton(R.string.ar_apply,null)
            .setNegativeButton(android.R.string.cancel,null);
        if(!adding)builder.setNeutralButton(board.rear?R.string.ar_hide_button:R.string.ar_remove_button,
                (d,i)->{board.removeButton(index);changed.run();});
        AlertDialog dialog=builder.show();
        dialog.getButton(-1).setOnClickListener(v->{if(apply())dialog.dismiss();});
        return dialog;
    }
}
