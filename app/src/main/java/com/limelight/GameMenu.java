package com.limelight;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.Toast;
import com.limelight.binding.input.GameInputDevice;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.ui.*;
import com.limelight.ui.ArrowStreamMenu.Row;
import com.limelight.utils.KeyConfigHelper;
import com.limelight.utils.KeyMapper;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Same action routing for the stream window, controller button and floating strip. */
public final class GameMenu implements Game.GameMenuCallbacks, ArrowStreamMenu.Host {
    public static final String PREF_NAME="specialPrefs", KEY_NAME="special_key";
    private final Game game;
    private final Activity screen;
    private final ArrowToolbarSettings bar;
    private final ArrowProfiles profiles;
    private ArrowStreamMenu menu;
    private final ArrowMonitorCycle monitors;
    private android.app.AlertDialog child;
    int nextMonitor(){return monitors.next();}
    private GameInputDevice device;
    private final Handler main=new Handler(Looper.getMainLooper());
    private ViewTreeObserver focusObserver;
    private Runnable pending;
    private final ViewTreeObserver.OnWindowFocusChangeListener focus=ready->{if(ready)resumeAction();};

    public GameMenu(Game game){this(game,game);}
    public GameMenu(Game game,Activity screen){
        this.game=game; this.screen=screen;
        bar=new ArrowToolbarSettings(screen);
        profiles=new ArrowProfiles(screen);
        monitors=new ArrowMonitorCycle(screen,game.getIntent());
    }
    private boolean external(){return screen instanceof com.limelight.utils.ExternalDisplayControlActivity || game.isOnExternalDisplay();}
    private boolean alive(){return !game.isFinishing()&&!game.isDestroyed()&&!screen.isFinishing()&&!screen.isDestroyed();}
    private String text(int id){return screen.getString(id);}
    private void notice(int res){Toast.makeText(screen,res,Toast.LENGTH_SHORT).show();}

    @Override public View lowerPanel(){return external()?null:game.menuLowerPanel();}
    @Override public String profile(){return profiles.activeName();}
    @Override public void showMenu(GameInputDevice input){
        if(isMenuOpen()){hideMenu();return;}
        device=input;
        present(null);
    }
    private void present(String page){
        if(!alive())return;
        cancelPending();
        game.pauseArrowEditing(true);
        menu=new ArrowStreamMenu(screen,this);
        menu.show(page);
    }
    @Override public void dismissed(){
        if(child!=null){child.dismiss();child=null;}
        menu=null; device=null;
        game.pauseArrowEditing(false);
    }
    @Override public boolean isMenuOpen(){return menu!=null&&menu.showing();}
    @Override public void hideMenu(){
        cancelPending();
        if(menu!=null)menu.dismiss();
    }
    void refresh(){if(menu!=null)menu.update();}
    private void cancelPending(){
        pending=null;
        main.removeCallbacksAndMessages(null);
        if(focusObserver!=null&&focusObserver.isAlive())focusObserver.removeOnWindowFocusChangeListener(focus);
        focusObserver=null;
    }
    private void resumeAction(){
        Runnable run=pending;
        cancelPending();
        if(run!=null && alive() && game.streamReady())run.run();
    }
    /** Clipboard and IME require focus. Never retry a stale click after switching apps. */
    private void focused(Runnable run){
        hideMenu();
        if(!alive())return;
        pending=run;
        if(screen.hasWindowFocus()){resumeAction();return;}
        focusObserver=screen.getWindow().getDecorView().getViewTreeObserver();
        focusObserver.addOnWindowFocusChangeListener(focus);
        main.postDelayed(this::cancelPending,1200);
    }

    @Override public void perform(String id){
        if(!alive())return;
        if(id.equals("disconnect")||id.equals("quit")){
            hideMenu();
            if ("disconnect".equals(id)) game.disconnect(); else game.quit();
            return;
        }
        int reason=game.menuBlockReason(id);
        if(reason!=0){
            if(id.equals("cover")&&game.streamReady())game.menuAction("cover_status");
            else notice(reason);
            return;
        }
        int number=ArrowActions.number(id);
        if(number!=0 || id.equals("cycle")){
            switchDisplay(number==0?monitors.next():number);
            return;
        }
        switch(id){
            case "mouse":case "monitors":case "shortcuts":case "commands":
                if(isMenuOpen())menu.openPage(id);else present(id);
                return;
            case "zoom":case "gamepad":case "full":case "keys":case "performance":
            case "sensitivity":case "cover":case "show_bar":case "cursor":
                game.menuAction(id);
                return;
            case "keyboard":case "upload":case "fetch":
                focused(()->game.menuAction(id));
                return;
            default:
                hideMenu();
                game.menuAction(id);
        }
    }
    private Row action(String id){
        Row row=new Row(id,text(ArrowActions.title(id)),ArrowActions.icon(id),()->perform(id));
        int reason=game.menuBlockReason(id);
        if(reason!=0)row.disable(text(reason));
        if(!external()){
            String target=id;
            if("task".equals(id)){
                List<ArrowShortcut> saved=bar.shortcuts();
                for(int n=0;n<saved.size();n++){
                    if(Arrays.equals(saved.get(n).keys(),new short[]{162,160,27})){target="slot"+n;break;}
                }
            }
            final String key=target;
            row.pin(bar.visible(key),()->{bar.setVisible(key,!bar.visible(key));game.updateToolbar();});
        }
        return row;
    }
    private Row toggle(String id){return action(id).state(game.menuState(id));}
    private Row heading(int label){return new Row("",text(label),0,null);}
    private Row local(String id,int title,int icon){
        Row r=new Row(id,text(title),icon,()->perform(id));
        int blocked=game.menuBlockReason(id);
        if(blocked!=0)r.disable(text(blocked));
        return r;
    }
    @Override public List<Row> rows(String page){
        List<Row> list=new ArrayList<>();
        switch(page){
            case "controls":
                if(!external()){
                    list.add(toggle("gamepad").detail(bar.xboxPreset()?screen.getString(R.string.ar_video,bar.videoPercent()):""));
                    list.add(toggle("cover"));
                    list.add(action("controller_options").child());
                    list.add(action("cover_editor").child());
                }
                String[] modes=screen.getResources().getStringArray(R.array.mouse_mode_names);
                int mode=game.mouseModeIndex();
                list.add(action("mouse").detail(mode>=0&&mode<modes.length?modes[mode]:"").child());
                list.add(toggle("sensitivity"));
                list.add(toggle("cursor"));
                if(!external())list.add(action("profiles").detail(profile()).child());
                if(device!=null){
                    GameInputDevice input=device;
                    list.add(new Row("controller_mouse",text(R.string.ar_device),R.drawable.ar_mouse,
                            input::toggleMouseEmulation).state(input.emulatesMouse()));
                }
                break;
            case "typing":
                list.add(action("keyboard"));
                list.add(toggle("full"));
                list.add(toggle("keys"));
                list.add(action("shortcuts").child());
                list.add(heading(R.string.ar_clipboard));
                list.add(action("upload"));
                list.add(action("fetch"));
                break;
            case "display":
                list.add(toggle("zoom"));
                if(!external())list.add(action("rotate"));
                list.add(toggle("performance"));
                game.addReadoutRows(list);
                list.add(action("monitors").detail(external()?"":screen.getString(R.string.ar_cycle_preview,monitors.next())).child());
                break;
            case "session":
                if(!external()){
                    list.add(local("show_bar",R.string.ar_show_bar,R.drawable.ar_menu).state(game.menuState("show_bar")));
                    list.add(local("toolbar",R.string.ar_toolbar,R.drawable.arrow_settings).child());
                }
                list.add(action("task").detail("Ctrl + Shift + Esc"));
                list.add(local("commands",R.string.ar_commands,R.drawable.ar_session).child());
                if(!external())list.add(action("cover_status").child());
                break;
            case "commands":
                List<String> cmds=game.getServerCmds();
                if(cmds!=null)for(int i=0;i<cmds.size();i++){
                    final int index=i;
                    String name=cmds.get(i);
                    if(name==null||name.trim().isEmpty())continue;
                    list.add(new Row("host"+i,name,R.drawable.ar_session,()->{
                        hideMenu();
                        if(game.streamReady() && game.getServerCmds()!=null && index<game.getServerCmds().size() &&
                                name.equals(game.getServerCmds().get(index)))game.sendExecServerCmd(index);
                    }));
                }
                if(list.isEmpty())list.add(heading(R.string.ar_nohost));
                break;
            case "mouse":
                String[] choices=screen.getResources().getStringArray(R.array.mouse_mode_names);
                for(int i=0;i<choices.length;i++){
                    if(!game.displayModeAllowed(i))continue;
                    final int index=i;
                    list.add(new Row("mode"+i,choices[i],R.drawable.ar_mouse,()->{
                        game.setMouseModeIndex(index);
                        if(menu!=null)menu.back();
                    }).pick(i==game.mouseModeIndex()));
                }
                break;
            case "monitors":
                list.add(heading(R.string.ar_monitor_hint));
                if(!external()){
                    list.add(new Row("cycle_options",text(R.string.ar_cycle_title),R.drawable.ar_swap,
                        ()->child=monitors.configure(screen,()->{game.refreshArrowControlStates();refresh();}))
                        .detail(screen.getString(R.string.ar_cycle_order,monitors.next(),monitors.order())).child()
                        .pin(bar.visible("monitors"),()->{bar.setVisible("monitors",!bar.visible("monitors"));game.updateToolbar();}));
                }
                for(int i=1;i<=12;i++){
                    int number=i;
                    String id="monitor"+number;
                    Row row=new Row(id,screen.getString(R.string.arrow_monitor_number,i),ArrowActions.displayIcon(i),
                            ()->switchDisplay(number));
                    if(!external())row.pin(bar.visible(id),()->{bar.setVisible(id,!bar.visible(id));game.updateToolbar();});
                    list.add(row);
                }
                break;
            case "shortcuts":
                shortcuts(list);
                break;
        }
        return list;
    }
    private void switchDisplay(int number){
        if(!game.streamReady())return;
        send(ArrowActions.monitor(number).keys());
        monitors.requested(number);
        game.refreshArrowControlStates();
    }
    private void editShortcut(int index){
        child=new ArrowShortcutEditor(screen,bar,()->{game.updateToolbar();refresh();}).edit(index);
    }
    private void send(short[] keys){
        hideMenu();
        if(game.streamReady())game.sendKeys(keys);
    }
    private Row chord(String id,String name,ArrowShortcut key,List<ArrowShortcut> keys){
        int slot=-1;
        for(int i=0;i<keys.size();i++)if(Arrays.equals(keys.get(i).keys(),key.keys())){slot=i;break;}
        final int index=slot;
        Row row=new Row(id,name,ArrowActions.symbol(key,Math.max(0,slot)),()->send(key.keys()));
        if(!name.equals(key.chord))row.detail(key.chord);
        if(!external())row.pin(index>=0&&bar.visible("slot"+index),()->{
            if(index<0){
                if(keys.size()>=ArrowToolbarSettings.MAX_SHORTCUTS){notice(R.string.ar_capacity);return;}
                keys.add(key);bar.save(keys);bar.setVisible("slot"+(keys.size()-1),true);
            }else bar.setVisible("slot"+index,!bar.visible("slot"+index));
            game.updateToolbar();
        });
        return row;
    }
    private void shortcuts(List<Row> rows){
        List<ArrowShortcut> keys=bar.shortcuts();
        if(!keys.isEmpty())rows.add(heading(R.string.ar_saved));
        for(int i=0;i<keys.size();i++){
            final int slot=i;
            ArrowShortcut key=keys.get(i);
            String id="slot"+i;
            Row row=new Row(id,key.label,ArrowActions.symbol(key,slot),()->send(key.keys())).detail(key.chord);
            if(!external())row.edit(()->editShortcut(slot))
                    .pin(bar.visible(id),()->{bar.setVisible(id,!bar.visible(id));game.updateToolbar();});
            rows.add(row);
        }
        if(!external()) rows.add(new Row("add",text(R.string.ar_add),R.drawable.ar_plus,()->editShortcut(-1)));
        if(!PreferenceConfiguration.readPreferences(screen).disableDefaultExtraKeys){
            rows.add(heading(R.string.ar_standard));
            String[] common={"Esc","F11","Alt+F4","Alt+Enter","Ctrl+V","Win+D","Win+G","Ctrl+Alt+Tab",
                    "Shift+Tab","Win+Shift+Left","Win+Alt+B"};
            for(String value:common){
                ArrowShortcut key=new ArrowShortcut(value,value);
                boolean duplicate=false;
                for(ArrowShortcut saved:keys)if(Arrays.equals(saved.keys(),key.keys())){duplicate=true;break;}
                String title="Shift+Tab".equals(value)?text(R.string.game_menu_send_keys_shift_tab)
                        :"Win+G".equals(value)?text(R.string.game_menu_send_keys_win_g):value;
                if(!duplicate)rows.add(chord("key."+value,title,key,keys));
            }
            rows.add(new Row("win",text(R.string.game_menu_send_keys_win),R.drawable.ar_keys,()->send(new short[]{91})));
        }
        String json=screen.getSharedPreferences(PREF_NAME,0).getString(KEY_NAME,"");
        if(json.isEmpty())return;
        boolean invalid=false;
        try{
            List<KeyConfigHelper.Shortcut> imported=KeyConfigHelper.parseShortcutFile(json).data;
            if(!imported.isEmpty())rows.add(heading(R.string.ar_imp));
            for(int i=0;i<imported.size();i++){
                try{
                    KeyConfigHelper.Shortcut item=imported.get(i);
                    if(item.name==null||item.keys==null||item.keys.isEmpty())throw new IllegalArgumentException();
                    short[] codes=new short[item.keys.size()];
                    for(int n=0;n<codes.length;n++){
                        String key=item.keys.get(n);
                        int vk;
                        if(key.startsWith("0x"))vk=Integer.parseInt(key.substring(2),16);
                        else if(key.startsWith("VK_"))vk=KeyMapper.class.getDeclaredField(key).getInt(null);
                        else throw new IllegalArgumentException();
                        if(vk<0||vk>65535)throw new IllegalArgumentException();
                        codes[n]=(short)vk;
                    }
                    rows.add(new Row("import."+i,item.name,R.drawable.ar_keys,()->send(codes)));
                }catch(ReflectiveOperationException|RuntimeException bad){invalid=true;}
            }
        }catch(RuntimeException bad){invalid=true;}
        if(invalid)rows.add(heading(R.string.ar_error));
    }
}
