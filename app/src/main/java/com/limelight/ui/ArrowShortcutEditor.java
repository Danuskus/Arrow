package com.limelight.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.text.InputFilter;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.limelight.R;
import java.util.Arrays;
import java.util.List;

/** Keyboard shortcuts can be used without pinning them. Saving never sends a command. */
public final class ArrowShortcutEditor {
    private final Context context;
    private final ArrowToolbarSettings settings;
    private final Runnable changed;
    public ArrowShortcutEditor(Context context,ArrowToolbarSettings settings,Runnable changed){
        this.context=context;this.settings=settings;this.changed=changed;
    }
    private LinearLayout column() {
        LinearLayout layout=new LinearLayout(context); layout.setOrientation(LinearLayout.VERTICAL);
        int pad=Math.round(20*context.getResources().getDisplayMetrics().density);
        layout.setPadding(pad,pad/2,pad,pad/2); return layout;
    }
    private ScrollView scrollEditor(LinearLayout body){
        ScrollView s=new ScrollView(context); s.addView(body); return s;
    }
    public AlertDialog edit(int index) {
        List<ArrowShortcut> items=settings.shortcuts();
        if(index<0 && items.size()>=ArrowToolbarSettings.MAX_SHORTCUTS) {
            return new AlertDialog.Builder(context).setMessage(R.string.ar_capacity)
                    .setPositiveButton(android.R.string.ok,null).show();
        }
        if(index>=items.size()) return null;
        LinearLayout content=column();
        EditText label=new EditText(context); label.setHint("Button label"); label.setSingleLine(true);
        label.setFilters(new InputFilter[]{new InputFilter.LengthFilter(16)});
        EditText chord=new EditText(context); chord.setHint("Shortcut, e.g. Ctrl+Shift+Esc"); chord.setSingleLine(true);
        chord.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        chord.setFilters(new InputFilter[]{new InputFilter.LengthFilter(80)});
        if(index>=0) {label.setText(items.get(index).label);chord.setText(items.get(index).chord);}
        content.addView(label);content.addView(chord);
        final int[] symbol={index<0?0:items.get(index).symbol};
        content.addView(new ArrowStyle(context).section(context.getString(R.string.ar_symbol)));
        android.widget.HorizontalScrollView symbols=new android.widget.HorizontalScrollView(context);
        LinearLayout row=new LinearLayout(context);symbols.addView(row);content.addView(symbols);
        ArrowStyle look=new ArrowStyle(context);
        ArrowToolbarOrder style=new ArrowToolbarOrder(context,settings,changed,null);
        for(int i=0;i<=ArrowActions.SYMBOLS.length;i++){
            final int n=i;
            android.widget.ImageButton b=style.icon(i==0?R.drawable.arrow_settings:ArrowActions.SYMBOLS[i-1],
                    i==0?context.getString(R.string.ar_auto):context.getString(R.string.ar_symbol)+" "+i);
            b.setBackground(look.target(symbol[0]==n?ArrowStyle.SELECTED:0,ArrowStyle.CONTROL));
            b.setSelected(symbol[0]==n);
            b.setOnClickListener(v->{
                row.getChildAt(symbol[0]).setBackground(look.target(0,ArrowStyle.CONTROL));row.getChildAt(symbol[0]).setSelected(false);
                symbol[0]=n;v.setSelected(true);v.setBackground(look.target(ArrowStyle.SELECTED,ArrowStyle.CONTROL));
            });
            row.addView(b);
        }
        androidx.appcompat.widget.SwitchCompat pin=new androidx.appcompat.widget.SwitchCompat(context);
        pin.setText(R.string.ar_pin_shortcut);
        pin.setChecked(index>=0 && settings.visible(ArrowToolbarSettings.slot(index)));
        content.addView(pin);
        TextView help=new TextView(context);help.setText(R.string.ar_chord_help);content.addView(help);
        Button presets=look.button(context.getString(R.string.ar_examples),()->{});look.add(content,presets);
        String[] examples={"Esc","Alt+Tab","Ctrl+C","Ctrl+V","Ctrl+Shift+Esc","Win+D","Shift+Tab","F11"};
        presets.setOnClickListener(v->new AlertDialog.Builder(context).setTitle("Shortcut examples")
            .setItems(examples,(d,which)->{chord.setText(examples[which]);if(label.getText().toString().trim().isEmpty()) label.setText(examples[which]);}).show());
        AlertDialog.Builder builder=new AlertDialog.Builder(context).setTitle(index<0?"Add shortcut":"Edit shortcut")
            .setView(scrollEditor(content)).setPositiveButton("Save",null).setNegativeButton("Cancel",null);
        if(index>=0) builder.setNeutralButton("Delete",(d,w)->{settings.delete(index);changed.run();});
        AlertDialog dialog=builder.create();dialog.setOnShowListener(v->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button->{
            try {
                ArrowShortcut shortcut=new ArrowShortcut(label.getText().toString(),chord.getText().toString(),symbol[0]);
                for(int i=0;i<items.size();i++){
                    if(i!=index && Arrays.equals(items.get(i).keys(),shortcut.keys())){
                        chord.setError(context.getString(R.string.ar_same));return;
                    }
                }
                if(index<0) items.add(shortcut); else items.set(index,shortcut);
                settings.save(items);
                settings.setVisible(ArrowToolbarSettings.slot(index<0?items.size()-1:index),pin.isChecked());
                changed.run();dialog.dismiss();
            } catch(IllegalArgumentException e) {chord.setError(e.getMessage());}
        }));dialog.show();
        if(index>=0)dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setTextColor(ArrowStyle.DANGER);
        return dialog;
    }
}
