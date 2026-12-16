package com.limelight.ui;

import org.junit.Test;
import static org.junit.Assert.*;

public class ArrowShortcutTest {
    @Test public void parsesCaseInsensitiveModifiersAndNamedKeys() {
        assertArrayEquals(new short[]{162,160,27},ArrowShortcut.parse("ctrl + SHIFT + esc"));
        assertArrayEquals(new short[]{164,9},ArrowShortcut.parse("Alt+Tab"));
        assertArrayEquals(new short[]{91,68},ArrowShortcut.parse("Win+D"));
        assertArrayEquals(new short[]{135},ArrowShortcut.parse("F24"));
    }
    @Test public void duplicateModifiersOnlyPressOnce() {assertArrayEquals(new short[]{162,67},ArrowShortcut.parse("Ctrl+Control+C"));}
    @Test public void rejectsMalformedAndMultipleMainKeys() {
        for(String input:new String[]{"","Ctrl+","Ctrl++C","Ctrl+Q+W","F25","DeleteEverything"}) {
            try {ArrowShortcut.parse(input);fail(input);} catch(IllegalArgumentException expected) {}
        }
    }
    @Test public void keysCannotBeMutatedByCaller() {
        ArrowShortcut key=new ArrowShortcut("Copy","Ctrl+C");short[] codes=key.keys();codes[0]=0;
        assertEquals(162,key.keys()[0]);
    }
}
