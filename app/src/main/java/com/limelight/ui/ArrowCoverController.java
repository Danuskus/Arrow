package com.limelight.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.RequiresApi;
import androidx.core.util.Consumer;
import androidx.window.area.WindowAreaCapability;
import androidx.window.area.WindowAreaController;
import androidx.window.area.WindowAreaInfo;
import androidx.window.area.WindowAreaPresentationSessionCallback;
import androidx.window.area.WindowAreaSessionPresenter;
import androidx.window.java.area.WindowAreaControllerCallbackAdapter;
import java.util.List;

/** Only requests a public rear-facing presentation; never guesses an external display ID. */
@RequiresApi(29)
@androidx.annotation.OptIn(markerClass=androidx.window.core.ExperimentalWindowApi.class)
public final class ArrowCoverController {
    public interface Sink {
        void onInput(boolean enabled,int heldMask);
        void onStatusChanged();
        void onShortcut(ArrowShortcut shortcut);
        default ArrowKeySender keys(){return null;}
        /** A saved cover edit also changed how the front layouts look. */
        default void onRestyled(){}
    }
    private static final WindowAreaCapability.Operation PRESENT=WindowAreaCapability.Operation.OPERATION_PRESENT_ON_AREA;
    private final Activity activity;
    private final Sink sink;
    private WindowAreaControllerCallbackAdapter controller;
    private WindowAreaInfo rear;
    private WindowAreaSessionPresenter session;
    private ArrowCoverPad pad;
    private ArrowLayoutEditor editor;
    private boolean paused;
    private boolean pending, closed, visible=true;
    private int epoch, eventCount, maxContacts, held, mainDisplay=-1, coverDisplay=-1;
    private String capability="Checking support", status="Off", lastError="None";
    private final Consumer<List<WindowAreaInfo>> areaListener=this::receiveAreas;
    public ArrowCoverController(Activity activity,Sink sink) {
        this(activity,sink,null);
    }
    ArrowCoverController(Activity activity,Sink sink,WindowAreaControllerCallbackAdapter adapter) {
        this.activity=activity;this.sink=sink;
        try {
            controller=adapter!=null?adapter:new WindowAreaControllerCallbackAdapter(WindowAreaController.getOrCreate());
            controller.addWindowAreaInfoListListener(activity.getMainExecutor(),areaListener);
        } catch(RuntimeException|LinkageError e) {capability="Unavailable on this device";lastError=e.toString();}
    }
    private void receiveAreas(List<WindowAreaInfo> areas) {
        if(closed) return;
        rear=null;
        for(WindowAreaInfo info:areas) if(WindowAreaInfo.Type.TYPE_REAR_FACING.equals(info.getType())) {rear=info;break;}
        if(rear==null) capability="No cover-screen support reported";
        else {
            WindowAreaCapability.Status s=rear.getCapability(PRESENT).getStatus();
            capability=s.equals(WindowAreaCapability.Status.WINDOW_AREA_STATUS_AVAILABLE)?"Available":
                s.equals(WindowAreaCapability.Status.WINDOW_AREA_STATUS_ACTIVE)?"Active":
                s.equals(WindowAreaCapability.Status.WINDOW_AREA_STATUS_UNAVAILABLE)?"Unfold the phone to make cover controls available":"Not supported";
        }
        sink.onStatusChanged();
    }
    // An unavailable area can temporarily be folded. Unsupported areas and
    // unrelated external displays must never advertise the cover tutorial.
    static boolean supportsPresentation(List<WindowAreaInfo> areas) {
        for (WindowAreaInfo area : areas) {
            if (!WindowAreaInfo.Type.TYPE_REAR_FACING.equals(area.getType())) continue;
            WindowAreaCapability.Status state = area.getCapability(PRESENT).getStatus();
            if (WindowAreaCapability.Status.WINDOW_AREA_STATUS_AVAILABLE.equals(state) ||
                    WindowAreaCapability.Status.WINDOW_AREA_STATUS_ACTIVE.equals(state) ||
                    WindowAreaCapability.Status.WINDOW_AREA_STATUS_UNAVAILABLE.equals(state)) return true;
        }
        return false;
    }

    public boolean canToggle() {
        return active() || (!closed && controller!=null && rear!=null &&
                rear.getCapability(PRESENT).getStatus().equals(WindowAreaCapability.Status.WINDOW_AREA_STATUS_AVAILABLE));
    }
    public boolean active() {return pending||session!=null;}
    public void toggle() {if(active()) stop("Off");else start();}
    private void start() {
        if(closed) return;
        if(controller==null||rear==null||!rear.getCapability(PRESENT).getStatus().equals(WindowAreaCapability.Status.WINDOW_AREA_STATUS_AVAILABLE)) {showStatus();return;}
        pending=true;visible=true;status="Waiting for Android";lastError="None";eventCount=0;maxContacts=0;held=0;coverDisplay=-1;
        mainDisplay=activity.getWindow().getDecorView().getDisplay()==null?-1:activity.getWindow().getDecorView().getDisplay().getDisplayId();
        final int request=++epoch;sink.onStatusChanged();
        try {
            controller.presentContentOnWindowArea(rear.getToken(),activity,activity.getMainExecutor(),new WindowAreaPresentationSessionCallback() {
                @Override public void onSessionStarted(WindowAreaSessionPresenter presenter) {
                    if(closed||request!=epoch||activity.isFinishing()) {presenter.close();return;}
                    session=presenter;pending=false;status="Cover controls active";
                    try {
                        View content=createPanel(presenter.getContext());
                        presenter.setContentView(content);
                        brighten(presenter.getWindow());
                        sink.onInput(true,0);pad.setEnabled(visible && editor == null && !paused);
                        content.post(()->{
                            if(request!=epoch||session!=presenter) return;
                            coverDisplay=content.getDisplay()==null?-1:content.getDisplay().getDisplayId();
                            if(coverDisplay==mainDisplay&&coverDisplay>=0) {stop("Cover controls could not open on a separate display");return;}
                            content.requestLayout();content.invalidate();brighten(presenter.getWindow());sink.onStatusChanged();
                        });
                        sink.onStatusChanged();
                    } catch(RuntimeException|LinkageError e) {lastError=e.toString();stop("Unable to show cover panel");showStatus();}
                }
                @Override public void onSessionEnded(Throwable error) {
                    if(request!=epoch) return;
                    if(error!=null) lastError=error.toString();
                    session=null;pending=false;++epoch;releaseContacts();if(pad!=null)pad.setEnabled(false);pad=null;sink.onInput(false,0);
                    status="Android closed the cover panel";sink.onStatusChanged();
                }
                @Override public void onContainerVisibilityChanged(boolean isVisible) {
                    if(request!=epoch) return;
                    visible=isVisible;if(pad!=null) pad.setEnabled(isVisible && editor == null && !paused);
                    if(!isVisible) releaseContacts();
                    if(session!=null&&isVisible) brighten(session.getWindow());
                    sink.onStatusChanged();
                }
            });
        } catch(RuntimeException|LinkageError e) {lastError=e.toString();stop("Cover request failed");showStatus();}
    }
    private void brighten(Window window) {
        if(window==null) return;
        window.setBackgroundDrawable(new ColorDrawable(0xFF000000));
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        WindowManager.LayoutParams attributes=window.getAttributes();attributes.screenBrightness=WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;attributes.alpha=1f;attributes.dimAmount=0f;
        window.setAttributes(attributes);
    }
    private View createPanel(Context context) {
        LinearLayout root=new LinearLayout(context);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(0xFF000000);
        root.setPadding(12,12,12,12);
        TextView title=new TextView(context);title.setText("ARROW  /  COVER CONTROLS");title.setTextColor(0xFFDDDDDD);title.setTextSize(22);title.setPadding(16,16,16,8);root.addView(title);
        TextView detail=new TextView(context);detail.setText("Player 1 · Hold multiple pads together\nHold Cover on the inner screen to edit");detail.setTextSize(15);detail.setTextColor(0xFFAAAAAA);detail.setPadding(16,0,16,8);root.addView(detail);
        int generation = epoch;
        pad=new ArrowCoverPad(context,(mask,events,maximum)->{
            if (generation != epoch || editor != null || paused) return;
            eventCount=events;maxContacts=maximum;
            if(mask!=held) {held=mask;sink.onInput(session!=null,visible?mask:0);}
        },shortcut -> {
            if (generation == epoch && session != null && editor == null && visible && !paused) sink.onShortcut(shortcut);
        }, ArrowCoverLayout.load(activity),sink.keys());
        pad.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> {
            if (r>l && b>t && generation == epoch) {
                new ArrowToolbarSettings(activity).prefs.edit().putFloat("cover_aspect",(r-l)/(float)(b-t))
                        .putInt("cover_w",r-l).putInt("cover_h",b-t)
                        .putFloat("cover_density",v.getResources().getDisplayMetrics().density).apply();
            }
        });
        root.addView(pad,new LinearLayout.LayoutParams(-1,0,1));
        Button stop=new Button(context);stop.setText("Stop cover controls");stop.setTextColor(0xFFDDDDDD);
        stop.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0x44333333));
        stop.setOnClickListener(v->stop("Stopped from cover screen"));root.addView(stop,new LinearLayout.LayoutParams(-1,-2));
        root.setOnApplyWindowInsetsListener((v,insets)->{root.setPadding(insets.getSystemWindowInsetLeft()+12,insets.getSystemWindowInsetTop()+12,insets.getSystemWindowInsetRight()+12,insets.getSystemWindowInsetBottom()+12);return insets;});
        return root;
    }
    public void releaseContacts() {held=0;if(pad!=null) pad.release();sink.onInput(session!=null,0);}
    public void stop(String reason) {
        ++epoch;pending=false;WindowAreaSessionPresenter previous=session;session=null;
        releaseContacts();if(pad!=null)pad.setEnabled(false);pad=null;sink.onInput(false,0);status=reason;
        if(previous!=null) try {previous.close();} catch(RuntimeException e) {lastError=e.toString();}
        sink.onStatusChanged();
    }
    public void close() {
        if(closed) return;closed=true;stop("Stream ended");
        if (editor != null) editor.dismiss();
        if(controller!=null) try {controller.removeWindowAreaInfoListListener(areaListener);} catch(RuntimeException ignored) {}
    }
    public void pauseForEdit(boolean pause) {
        paused=pause;
        if(pause)releaseContacts();
        if(pad!=null)pad.setEnabled(visible && editor==null && !paused);
    }
    public void reload() {
        if(closed)return;
        releaseContacts();
        if(pad!=null){
            pad.apply(ArrowCoverLayout.load(activity));
            pad.setEnabled(visible && editor==null && !paused);
        }
    }
    public void showEditor() {showEditor(()->{});}
    public void showEditor(Runnable profiles) {
        if (closed || paused || editor != null || activity.isFinishing()) return;
        android.content.SharedPreferences prefs=new ArrowToolbarSettings(activity).prefs;
        float density=prefs.getFloat("cover_density",activity.getResources().getDisplayMetrics().density);
        int width=prefs.getInt("cover_w",Math.round(360*density));
        int height=prefs.getInt("cover_h",Math.round(width/Math.max(.1f,prefs.getFloat("cover_aspect",.55f))));
        if(pad!=null && pad.getWidth()>0 && pad.getHeight()>0){
            width=pad.getWidth();height=pad.getHeight();density=pad.getResources().getDisplayMetrics().density;
        }
        releaseContacts();
        if (pad != null) pad.setEnabled(false);
        editor = new ArrowLayoutEditor(activity,true,width,height,density,profiles);
        editor.show(() -> {
            boolean restyled=editor!=null && editor.restyled();
            editor=null;reload();
            if(restyled)sink.onRestyled();
        });
    }
    public String report() {
        return "Arrow cover controls\n"+Build.MANUFACTURER+" "+Build.MODEL+", Android "+Build.VERSION.RELEASE+
            "\nSupport: "+capability+"\nSession: "+status+"\nContainer visible: "+visible+
            "\nInner display: "+mainDisplay+"\nCover display: "+coverDisplay+"\nTouch events: "+eventCount+
            "\nMaximum contacts: "+maxContacts+"\nHeld mask: "+held+"\nLast error: "+lastError;
    }
    public void showStatus() {
        new AlertDialog.Builder(activity).setTitle("Cover-screen controls")
            .setMessage(report()+"\n\nKeep the phone unfolded. The cover shows your enabled pads. Input is released when the panel closes or becomes hidden.")
            .setPositiveButton("OK",null).setNeutralButton("Copy status",(d,w)->{
                ClipboardManager clipboard=(ClipboardManager)activity.getSystemService(Context.CLIPBOARD_SERVICE);
                if(clipboard!=null) clipboard.setPrimaryClip(ClipData.newPlainText("Arrow cover status",report()));
            }).show();
    }
}
