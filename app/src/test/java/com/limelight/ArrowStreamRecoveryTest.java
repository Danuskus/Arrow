package com.limelight;

import android.app.Application;
import android.content.res.Configuration;
import android.view.InputDevice;
import android.view.KeyEvent;

import com.limelight.binding.input.ControllerHandler;
import com.limelight.binding.input.KeyboardTranslator;
import com.limelight.nvstream.NvConnection;
import com.limelight.nvstream.input.KeyboardPacket;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.shadows.ShadowMoonBridge;
import com.limelight.ui.ArrowShortcut;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, application = Application.class, shadows = ShadowMoonBridge.class)
public class ArrowStreamRecoveryTest {
    @Test public void lateWindowAndKeyCallbacksAreSafeAfterLaunchFails() {
        Game game = Robolectric.buildActivity(Game.class).create().get();
        assertTrue(game.isFinishing());
        game.onMultiWindowModeChanged(true);
        game.onMultiWindowModeChanged(false);
        game.onWindowFocusChanged(false);
        game.onWindowFocusChanged(true);
        game.updatePipAutoEnter();
        game.onConfigurationChanged(new Configuration(game.getResources().getConfiguration()));
        assertFalse(game.handleKeyDown(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_PLUS)));
        assertFalse(game.handleKeyUp(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_PLUS)));
        assertFalse(game.handleKeyMultiple(new KeyEvent(1300, "a", -1, 0)));
        game.keyboardEvent(true, (short) KeyEvent.KEYCODE_PLUS);
        game.keyboardEvent(false, (short) KeyEvent.KEYCODE_PLUS);
        assertTrue(game.isFinishing());
    }

    private Game setupKeyboard(NvConnection connection) {
        Game game = Robolectric.buildActivity(Game.class).create().get();
        PreferenceConfiguration prefs = PreferenceConfiguration.readPreferences(game);
        prefs.ignoreSynthEvents = false;
        ReflectionHelpers.setField(game, "prefConfig", prefs);
        ReflectionHelpers.setField(game, "controllerHandler", mock(ControllerHandler.class));
        ReflectionHelpers.setField(game, "grabbedInput", true);
        ReflectionHelpers.setField(game, "keyboardTranslator", new KeyboardTranslator(prefs));
        ReflectionHelpers.setField(game, "conn", connection);
        return game;
    }

    private static void verifyPair(NvConnection connection, int vk, int mods) {
        verify(connection).sendKeyboardInput(eq((short) vk), eq(KeyboardPacket.KEY_DOWN), eq((byte) mods), anyByte());
        verify(connection).sendKeyboardInput(eq((short) vk), eq(KeyboardPacket.KEY_UP), eq((byte) mods), anyByte());
        clearInvocations(connection);
    }

    @Test public void androidPlusAddsShiftOnlyToThatKeyAndPreservesCtrl() {
        NvConnection connection = mock(NvConnection.class);
        Game game = setupKeyboard(connection);
        for (int key : new int[]{KeyEvent.KEYCODE_PLUS, KeyEvent.KEYCODE_EQUALS, KeyEvent.KEYCODE_NUMPAD_ADD}) {
            int meta = key == KeyEvent.KEYCODE_PLUS ? KeyEvent.META_CTRL_ON : 0;
            KeyEvent down = new KeyEvent(1600, 1600, KeyEvent.ACTION_DOWN, key, 0, meta, -1, 0,
                    0, InputDevice.SOURCE_KEYBOARD);
            assertTrue(game.handleKeyDown(down));
            assertTrue(game.handleKeyUp(KeyEvent.changeAction(down, KeyEvent.ACTION_UP)));
            verifyPair(connection, key == KeyEvent.KEYCODE_NUMPAD_ADD ? 0x806B : 0x80BB,
                    key == KeyEvent.KEYCODE_PLUS ? KeyboardPacket.MODIFIER_CTRL | KeyboardPacket.MODIFIER_SHIFT : 0);
        }
    }

    private static void keyPair(Game game, NvConnection host, int code, int scan, int meta, int vk, int mods) {
        KeyEvent down = new KeyEvent(1600, 1600, KeyEvent.ACTION_DOWN, code, 0, meta, -1, scan,
                0, InputDevice.SOURCE_KEYBOARD);
        assertTrue(game.handleKeyDown(down));
        assertTrue(game.handleKeyUp(KeyEvent.changeAction(down, KeyEvent.ACTION_UP)));
        verifyPair(host, 0x8000 | vk, mods);
    }

    @Test @Config(sdk = {33, 35})
    public void directAndScanCodeFunctionKeysMatchCustomButtonsWithModifiers() {
        NvConnection host = mock(NvConnection.class);
        Game game = setupKeyboard(host);
        for (int number = 1; number <= 24; number++) {
            int code = number <= 12 ? KeyEvent.KEYCODE_F1 + number - 1 : KeyEvent.KEYCODE_F13 + number - 13;
            int vk = 111 + number;
            assertEquals(vk, ArrowShortcut.parse("F" + number)[0]);
            keyPair(game, host, code, 0, KeyEvent.META_CTRL_ON | KeyEvent.META_SHIFT_ON, vk,
                    KeyboardPacket.MODIFIER_CTRL | KeyboardPacket.MODIFIER_SHIFT);
            if (number >= 13) {
                keyPair(game, host, KeyEvent.KEYCODE_UNKNOWN, 183 + number - 13, 0, vk, 0);
            }
        }
        keyPair(game, host, KeyEvent.KEYCODE_A, 0, 0, 65, 0);
    }

    @Test @Config(sdk = {33, 35})
    public void sysRqAndScreenshotUseSnapshotWhilePrintKeepsItsOwnKey() {
        NvConnection host = mock(NvConnection.class);
        Game game = setupKeyboard(host);
        keyPair(game, host, KeyEvent.KEYCODE_SYSRQ, 0, KeyEvent.META_ALT_ON, 0x2C, KeyboardPacket.MODIFIER_ALT);
        keyPair(game, host, KeyEvent.KEYCODE_SCREENSHOT, 0, 0, 0x2C, 0);
        keyPair(game, host, KeyEvent.KEYCODE_UNKNOWN, 99, 0, 0x2C, 0);
        keyPair(game, host, KeyEvent.KEYCODE_PRINT, 0, 0, 0x2A, 0);
        keyPair(game, host, KeyEvent.KEYCODE_UNKNOWN, 210, 0, 0x2A, 0);
    }

    @Test public void virtualKeyboardPlusDoesNotChangeEqualsOrNumpad() {
        NvConnection connection = mock(NvConnection.class);
        Game game = setupKeyboard(connection);
        for (int key : new int[]{KeyEvent.KEYCODE_PLUS, KeyEvent.KEYCODE_EQUALS, KeyEvent.KEYCODE_NUMPAD_ADD}) {
            game.keyboardEvent(true, (short) key);
            game.keyboardEvent(false, (short) key);
            verifyPair(connection, key == KeyEvent.KEYCODE_NUMPAD_ADD ? 0x806B : 0x80BB,
                    key == KeyEvent.KEYCODE_PLUS ? KeyboardPacket.MODIFIER_SHIFT : 0);
        }
    }
}
