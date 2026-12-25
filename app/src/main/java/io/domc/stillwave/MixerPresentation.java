package io.domc.stillwave;

import android.content.SharedPreferences;

/** A display preference only; switching it never selects a preset or edits gain. */
final class MixerPresentation {
    private static final String KEY="mixer_layout_v2";
    private MixerPresentation(){}
    static boolean isPad(SharedPreferences prefs){try{return prefs.getBoolean(KEY,false);}catch(ClassCastException invalid){return false;}}
    static void setPad(SharedPreferences prefs,boolean enabled){prefs.edit().putBoolean(KEY,enabled).apply();}
}
