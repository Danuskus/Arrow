/**
 * Created by Karim Mreisi.
 */

package com.limelight.binding.input.virtual_controller;

import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.DisplayMetrics;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;

import com.limelight.ui.ArrowFrontButtons;
import com.limelight.ui.ArrowKeySender;
import com.limelight.binding.input.ArrowControllerOverlay;
import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.binding.input.ControllerHandler;
import com.limelight.preferences.PreferenceConfiguration;

import java.util.ArrayList;
import java.util.List;

public class VirtualController {
    public static class ControllerInputContext {
        // The stick gesture and the dedicated L3/R3 buttons can be held independently.
        int stickClicks;
        public int inputMap = 0;
        public byte leftTrigger = 0x00;
        public byte rightTrigger = 0x00;
        public short rightStickX = 0x0000;
        public short rightStickY = 0x0000;
        public short leftStickX = 0x0000;
        public short leftStickY = 0x0000;
    }

    private static final boolean _PRINT_DEBUG_INFORMATION = false;

    private final ControllerHandler controllerHandler;
    private final Context context;
    private final Handler handler;

    private final Runnable delayedRetransmitRunnable = new Runnable() {
        @Override
        public void run() {
            sendControllerInputContextInternal();
        }
    };

    private FrameLayout frame_layout = null;

    private PreferenceConfiguration appearance;
    ControllerInputContext inputContext = new ControllerInputContext();

    private Runnable openEditor = () -> {};
    private boolean vibrate;
    private ArrowKeySender keys;
    private final ArrowFrontButtons custom;
    public void setKeySender(ArrowKeySender sender){keys=sender;}
    private Button buttonConfigure = null;

    private List<VirtualControllerElement> elements = new ArrayList<>();

    private Vibrator vibrator;

    private final VibrationEffect defaultVibrationEffect;

    public VirtualController(final ControllerHandler controllerHandler, FrameLayout layout, final Context context) {
        this.controllerHandler = controllerHandler;
        this.frame_layout = layout;
        this.custom = new ArrowFrontButtons(layout,this::sendControllerInputContextInternal);
        this.context = context;
        this.handler = new Handler(Looper.getMainLooper());

        this.vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            defaultVibrationEffect = VibrationEffect.createOneShot(10, VibrationEffect.DEFAULT_AMPLITUDE);
        } else {
            defaultVibrationEffect = null;
        }

        buttonConfigure = new Button(context);
        buttonConfigure.setAlpha(0.25f);
        buttonConfigure.setFocusable(false);
        buttonConfigure.setBackgroundResource(R.drawable.ic_settings);
        buttonConfigure.setContentDescription("Edit gamepad");
        buttonConfigure.setOnClickListener(v -> beginEditing());
    }

    private com.limelight.ui.ArrowTryLayout draft;
    private Runnable watcher;
    boolean isLive() { return controllerHandler != null; }

    /** Shows an unsaved layout for Try mode. Only a controller without a stream can do this. */
    public void preview(com.limelight.ui.ArrowTryLayout draft, Runnable watcher) {
        if (isLive()) throw new IllegalStateException("Try mode never uses a stream");
        this.draft = draft;
        this.watcher = watcher;
        refreshLayout();
        buttonConfigure.setVisibility(View.GONE);
    }

    /** Names of the controls held right now. */
    public List<String> held() {
        List<String> names = new ArrayList<>();
        ControllerInputContext now = inputContext;
        if ((now.leftStickX | now.leftStickY) != 0) names.add("Left stick");
        if ((now.rightStickX | now.rightStickY) != 0) names.add("Right stick");
        if (now.leftTrigger != 0) names.add("LT");
        if (now.rightTrigger != 0) names.add("RT");
        names.addAll(ArrowControllerOverlay.labels(now.inputMap | now.stickClicks));
        names.addAll(custom.held());
        return names;
    }

    public void setEditor(Runnable openEditor) { this.openEditor = openEditor; }

    Handler getHandler() {
        return handler;
    }

    public void releaseInput() {
        custom.release();
        android.view.MotionEvent cancel=android.view.MotionEvent.obtain(0,0,android.view.MotionEvent.ACTION_CANCEL,0,0,0);
        if(elements.isEmpty()){cancel.recycle();return;}
        frame_layout.dispatchTouchEvent(cancel);
        cancel.recycle();handler.removeCallbacks(delayedRetransmitRunnable);
        ControllerInputContext old=inputContext;
        inputContext=new ControllerInputContext();
        if((old.inputMap|old.stickClicks|old.leftStickX|old.leftStickY|old.rightStickX|old.rightStickY|old.leftTrigger|old.rightTrigger)!=0)sendControllerInputContextInternal();
    }
    public void beginEditing() {
        releaseInput();
        openEditor.run();
    }

    public void hide() {
        releaseInput();
        for (VirtualControllerElement element : elements) {
            element.setVisibility(View.GONE);
        }

        custom.visible(false);
        buttonConfigure.setVisibility(View.GONE);
    }

    public void show() {
        showEnabledElements();

        custom.visible(true);
        buttonConfigure.setVisibility(View.VISIBLE);
    }

    public int switchShowHide() {
        if (buttonConfigure.getVisibility() == View.VISIBLE) {
            hide();
            return 0;
        } else {
            show();
            return 1;
        }
    }

    public void showEnabledElements(){
        for(VirtualControllerElement element: elements){
            element.setVisibility( element.enabled ? View.VISIBLE : View.GONE );
        }
    }

    public void removeElements() {
        custom.detach();
        for (VirtualControllerElement element : elements) {
            frame_layout.removeView(element);
        }
        elements.clear();

        frame_layout.removeView(buttonConfigure);
    }

    public void setOpacity(int opacity) {
        for (VirtualControllerElement element : elements) {
            element.setOpacity(opacity);
        }
    }


    public void addElement(VirtualControllerElement element, int x, int y, int width, int height) {
        elements.add(element);
        FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(width, height);
        layoutParams.setMargins(x, y, 0, 0);

        frame_layout.addView(element, layoutParams);
    }

    public List<VirtualControllerElement> getElements() {
        return elements;
    }

    private static final void _DBG(String text) {
        if (_PRINT_DEBUG_INFORMATION) {
            LimeLog.info("VirtualController: " + text);
        }
    }

    private boolean xbox;
    public boolean isArrowPreset() {return xbox;}
    public int panelWidth() {return Math.max(1,frame_layout.getWidth());}
    public int panelHeight() {return Math.max(1,frame_layout.getHeight());}
    public void refreshLayout() { refreshLayout(true); }
    public void refreshLayout(boolean loadSaved) {
        releaseInput();
        com.limelight.ui.ArrowToolbarSettings settings = new com.limelight.ui.ArrowToolbarSettings(context);
        xbox = draft != null ? draft.xbox : settings.xboxPreset();
        appearance = PreferenceConfiguration.readPreferences(context);
        vibrate = draft != null ? draft.haptics : settings.vibrate(appearance.enableKeyboardVibrate);
        removeElements();

        DisplayMetrics screen = context.getResources().getDisplayMetrics();

        // The first activation can precede the panel's initial layout.
        if (frame_layout.getWidth()<2 || frame_layout.getHeight()<2) return;
        int buttonSize = (int)(screen.heightPixels*0.06f);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(buttonSize, buttonSize);
        params.leftMargin = 15;
        params.topMargin = 15;
        if(isArrowPreset()) {
            params.gravity=android.view.Gravity.TOP|android.view.Gravity.CENTER_HORIZONTAL;
            params.leftMargin=0;
            params.width=params.height=Math.min(buttonSize,Math.max(1,panelHeight()/5));
            buttonConfigure.setAlpha(.65f);
        } else buttonConfigure.setAlpha(.25f);
        frame_layout.addView(buttonConfigure, params);

        // Start with the default layout
        VirtualControllerConfigurationLoader.createDefaultLayout(this, context);

        // Apply user preferences onto the default layout
        if (draft != null) {
            VirtualControllerConfigurationLoader.loadDraft(this, draft.elements);
            custom.preview(draft, watcher);
            return;
        }
        if (loadSaved) VirtualControllerConfigurationLoader.loadFromPreferences(this, context);
        if(loadSaved && keys!=null)custom.attach(xbox,keys,vibrate);
        buttonConfigure.bringToFront();
    }

    // Read once while rebuilding the controls, never from draw callbacks.
    PreferenceConfiguration appearance() {
        if (appearance == null) appearance = PreferenceConfiguration.readPreferences(context);
        return appearance;
    }

    public ControllerInputContext getControllerInputContext() {
        return inputContext;
    }

    private void sendControllerInputContextInternal() {
        _DBG("INPUT_MAP + " + inputContext.inputMap);
        _DBG("LEFT_TRIGGER " + inputContext.leftTrigger);
        _DBG("RIGHT_TRIGGER " + inputContext.rightTrigger);
        _DBG("LEFT STICK X: " + inputContext.leftStickX + " Y: " + inputContext.leftStickY);
        _DBG("RIGHT STICK X: " + inputContext.rightStickX + " Y: " + inputContext.rightStickY);

        if (controllerHandler != null) {
            ArrowControllerOverlay.State added=custom.output();
            controllerHandler.reportOscState(
                    added.buttons(inputContext.inputMap | inputContext.stickClicks),
                    inputContext.leftStickX,
                    inputContext.leftStickY,
                    inputContext.rightStickX,
                    inputContext.rightStickY,
                    added.left(inputContext.leftTrigger),
                    added.right(inputContext.rightTrigger)
            );
        } else if (watcher != null) watcher.run();
    }

    public void sendControllerInputContext(long vibrationDuration, int vibrationAmplitude) {
        // Cancel retransmissions of prior gamepad inputs
        handler.removeCallbacks(delayedRetransmitRunnable);

        sendControllerInputContextInternal();
        if (vibrate && vibrator != null && vibrator.hasVibrator()) {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                VibrationEffect effect;
                if (vibrationDuration == 0) {
                    effect = defaultVibrationEffect;
                } else {
                    effect = VibrationEffect.createOneShot(vibrationDuration, vibrationAmplitude);
                }
                vibrator.vibrate(effect);
            } else {
                if (vibrationDuration == 0) {
                    vibrationDuration = 10;
                }
                vibrator.vibrate(vibrationDuration);
            }
        }
        // HACK: GFE sometimes discards gamepad packets when they are received
        // very shortly after another. This can be critical if an axis zeroing packet
        // is lost and causes an analog stick to get stuck. To avoid this, we retransmit
        // the gamepad state a few times unless another input event happens before then.
        handler.postDelayed(delayedRetransmitRunnable, 25);
        handler.postDelayed(delayedRetransmitRunnable, 50);
        handler.postDelayed(delayedRetransmitRunnable, 75);
    }

    public void sendControllerInputContext() {
        sendControllerInputContext(0, 0);
    }
}
