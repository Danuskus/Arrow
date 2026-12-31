package com.limelight;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.view.Display;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.preference.Preference;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceManager;

import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.preferences.StreamSettings;
import com.limelight.profiles.ProfilesManager;
import com.limelight.profiles.SettingsProfile;
import com.limelight.utils.UiHelper;

import org.jcodec.containers.mp4.boxes.Edit;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class EditProfileActivity extends AppCompatActivity {
    private String profileUuid;
    private SettingsProfile currentProfile;
    private InMemorySharedPreferences inMemoryPrefs;
    private ProfilePreferenceFragment prefsFragment;
    // Keep edits across rotation or folding without writing them into the live profile.
    public static class Draft extends androidx.lifecycle.ViewModel {
        private InMemorySharedPreferences preferences;
        private String pendingName;
        private Map<String, ?> initial;
        private String initialName;
    }

    private Draft draft() {
        return new androidx.lifecycle.ViewModelProvider(this).get(Draft.class);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_profile);

        UiHelper.setLocale(this);

        // Setup toolbar
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);

        profileUuid = getIntent().getStringExtra("profileUuid");
        currentProfile = findProfile();
        if (profileUuid != null && currentProfile == null) {
            Toast.makeText(this, R.string.profile_manager_profile_not_found, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        inMemoryPrefs = (InMemorySharedPreferences) getInMemoryPrefs();
        // Install on the activity-owned dispatcher now. Waiting until the activity starts
        // could place this above the fragment handling search and section navigation.
        getOnBackPressedDispatcher().addCallback(new androidx.activity.OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                requestExit();
            }
        });
        String pending = draft().pendingName;
        if (pending != null) {
            setTitle(getString(currentProfile != null ? R.string.profile_manager_edit_profile_with :
                    R.string.profile_manager_new_profile_with, pending));
        } else if (currentProfile != null) {
            setTitle(getString(R.string.profile_manager_edit_profile_with, currentProfile.getName()));
        } else {
            setTitle(getString(R.string.profile_manager_new_profile));
        }
        prefsFragment = (ProfilePreferenceFragment) getSupportFragmentManager()
                .findFragmentById(R.id.preferences_container);
        if (prefsFragment == null) reloadSettings();

        UiHelper.notifyNewRootView(this);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.edit_profile_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();

        if (id == android.R.id.home) {
            getOnBackPressedDispatcher().onBackPressed();
            return true;
        } else if (id == R.id.action_save) {
            saveProfile();
            return true;
        } else if (id == R.id.action_rename) {
            showRenameDialog();
            return true;
        }

        return super.onOptionsItemSelected(item);
    }

    void reloadSettings() {
        prefsFragment = new ProfilePreferenceFragment();
        getSupportFragmentManager().beginTransaction().replace(
                R.id.preferences_container, prefsFragment
        ).commitAllowingStateLoss();
    }

    private AlertDialog discardDialog;

    private void requestExit() {
        Draft d = draft();
        boolean renamed = d.pendingName != null && !d.pendingName.equals(d.initialName);
        if (!renamed && (d.initial == null || d.initial.equals(inMemoryPrefs.getAll()))) {
            finish();
            return;
        }
        if (discardDialog != null && discardDialog.isShowing()) return;
        discardDialog = new AlertDialog.Builder(this)
                .setMessage(R.string.ar_discard_draft)
                .setNegativeButton(R.string.ar_keep_editing, null)
                .setPositiveButton(R.string.ar_discard, (dialog, which) -> finish())
                .show();
        discardDialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(
                androidx.core.content.ContextCompat.getColor(this, R.color.ar_danger));
    }

    @Override protected void onDestroy() {
        if (discardDialog != null) discardDialog.dismiss();
        super.onDestroy();
    }

    private void saveProfile() {
        String name = draft().pendingName;
        if (name == null || name.trim().isEmpty()) {
            name = currentProfile == null ? getString(R.string.profile_manager_profile) +
                    (ProfilesManager.getInstance().getProfiles().size() + 1) : currentProfile.getName();
        }
        long now = System.currentTimeMillis();
        SettingsProfile edited = new SettingsProfile(
                currentProfile == null ? UUID.randomUUID() : currentProfile.getUuid(), name,
                currentProfile == null ? now : currentProfile.getCreatedUtc(), now,
                new HashMap<>(inMemoryPrefs.getAll()));
        if (!ProfilesManager.getInstance().saveDraft(this, edited)) {
            Toast.makeText(this, R.string.profile_manager_failed_to_save, Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, getString(R.string.profile_manager_profile_saved, name), Toast.LENGTH_SHORT).show();
        finish();
    }

    private void showRenameDialog() {
        final android.widget.EditText input = new android.widget.EditText(this);
        String initial = draft().pendingName;
        if (initial == null) initial = currentProfile == null ? "" : currentProfile.getName();
        input.setText(initial);
        input.setSelection(initial.length());

        new AlertDialog.Builder(this)
                .setTitle(R.string.profile_manager_edit_profile_name)
                .setView(input)
                .setPositiveButton("OK", (dialog, which) -> {
                    String newName = input.getText().toString().trim();
                    if (newName.isEmpty()) {
                        Toast.makeText(this, R.string.profile_manager_name_cannot_be_blank, Toast.LENGTH_SHORT).show();
                        return;
                    }

                    draft().pendingName = newName;
                    setTitle(getString(currentProfile != null ? R.string.profile_manager_edit_profile_with :
                            R.string.profile_manager_new_profile_with, newName));
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    private SettingsProfile findProfile() {
        String uuid = getIntent().getStringExtra("profileUuid");
        if (uuid != null) {
            for (SettingsProfile profile : ProfilesManager.getInstance().getProfiles()) {
                if (profile.getUuid().toString().equals(uuid)) return profile;
            }
        }
        return null;
    }

    public SharedPreferences getInMemoryPrefs() {
        // A restored fragment can request the data store during super.onCreate().
        Draft draft = draft();
        if (draft.preferences == null) {
            SettingsProfile profile = findProfile();
            draft.preferences = new InMemorySharedPreferences(profile == null ?
                    PreferenceManager.getDefaultSharedPreferences(this).getAll() : profile.getOptions());
        }
        return draft.preferences;
    }

    public static class ProfilePreferenceFragment extends StreamSettings.SettingsFragment {
        @Override public void onViewCreated(@NonNull View view, Bundle state) {
            super.onViewCreated(view, state);
            // Initial preference inflation can add defaults. Snapshot once after binding,
            // retaining the original values across resize, rotation and fragment reloads.
            EditProfileActivity activity = (EditProfileActivity) requireActivity();
            Draft d = activity.draft();
            if (d.initial == null) {
                d.initial = activity.getInMemoryPrefs().getAll();
                SettingsProfile profile = activity.findProfile();
                d.initialName = profile != null ? profile.getName() : "";
            }
        }

        private static class InMemoryPreferenceDataStore extends androidx.preference.PreferenceDataStore {
            private final SharedPreferences prefs;
            InMemoryPreferenceDataStore(SharedPreferences prefs) {
                this.prefs = prefs;
            }
            @Override public void putString(String key, String value) { prefs.edit().putString(key, value).apply(); }
            @Override public void putStringSet(String key, java.util.Set<String> values) { prefs.edit().putStringSet(key, values).apply(); }
            @Override public void putInt(String key, int value) { prefs.edit().putInt(key, value).apply(); }
            @Override public void putBoolean(String key, boolean value) { prefs.edit().putBoolean(key, value).apply(); }
            @Override public void putFloat(String key, float value) { prefs.edit().putFloat(key, value).apply(); }
            @Override public void putLong(String key, long value) { prefs.edit().putLong(key, value).apply(); }

            @Override public String getString(String key, String defValue) { return prefs.getString(key, defValue); }
            @Override public java.util.Set<String> getStringSet(String key, java.util.Set<String> defValues) { return prefs.getStringSet(key, defValues); }
            @Override public int getInt(String key, int defValue) {
                Object value = prefs.getAll().get(key);
                if (value instanceof Number) {
                    return ((Number) value).intValue();
                }
                return defValue;
            }
            @Override public boolean getBoolean(String key, boolean defValue) { return prefs.getBoolean(key, defValue); }
            @Override public float getFloat(String key, float defValue) { return prefs.getFloat(key, defValue); }
            @Override public long getLong(String key, long defValue) {
                Object value = prefs.getAll().get(key);
                if (value instanceof Number) {
                    return ((Number) value).longValue();
                }
                return defValue;
            }

            public SharedPreferences getPrefs() {
                return prefs;
            }
        }

        private static Map<String, Object> diff(Map<String, ?> target, Map<String, ?> newPrefs) {
            Map<String, Object> patch = new HashMap<>();
            for (Map.Entry<String, ?> entry : target.entrySet()) {
                String k = entry.getKey();
                Object v = entry.getValue();
                if (newPrefs.containsKey(k)) {
                    Object def = newPrefs.get(k);
                    if (v == null || !v.equals(def)) {
                        patch.put(k, v);
                    }
                } else {
                    // unknown key, include
                    patch.put(k, v);
                }
            }
            return patch;
        }

        @Override
        protected SharedPreferences getPrefs() {
            return ((InMemoryPreferenceDataStore)getPreferenceManager().getPreferenceDataStore()).getPrefs();
        }

        @NonNull
        @Override
        public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
            return super.onCreateView(inflater, container, savedInstanceState, true);
        }

        @Override
        public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
            EditProfileActivity act = (EditProfileActivity) requireActivity();
            SharedPreferences memPrefs = act.getInMemoryPrefs();
            // Route preference storage to in-memory prefs
            getPreferenceManager().setPreferenceDataStore(new InMemoryPreferenceDataStore(memPrefs));

            super.onCreatePreferences(savedInstanceState, rootKey);

            Preference prefScreen = getPreferenceScreen();

            // These actions edit device-wide layout files. Hide them in a stream draft.
            for (String key : new String[]{"option_reset_osc_preference", "option_reset_osc",
                    "import_keyboard_file", "export_keyboard_file", "import_special_button_file",
                    "option_help_custom_keys", "list_languages", "checkbox_enable_perf_logging",
                    "share_performance_logs", "pref_debug_info",
                    "checkbox_small_icon_mode"}) {
                Preference action = findPreference(key);
                if (action != null) action.setVisible(false);
            }

            // Highlight changed preferences
            java.util.Map<String, ?> patch = diff(
                    PreferenceManager.getDefaultSharedPreferences(act).getAll(),
                    memPrefs.getAll()
            );
            highlightPreferences(prefScreen, patch.keySet());
        }

        @Override
        protected void reloadSettings() {
            ((EditProfileActivity)requireActivity()).reloadSettings();
        }

        private void highlightPreferences(Preference pref, java.util.Set<String> changedKeys) {
            if (pref == null) return;

            if (pref instanceof PreferenceGroup) {
                androidx.preference.PreferenceGroup group = (androidx.preference.PreferenceGroup) pref;
                for (int i = 0; i < group.getPreferenceCount(); i++) {
                    highlightPreferences(group.getPreference(i), changedKeys);
                }
            } else {
                String key = pref.getKey();
                if (key != null && changedKeys.contains(key)) {
                    pref.setTitle("*" + pref.getTitle());
                }
            }
        }
    }

    /**
     * Simple in-memory SharedPreferences implementation for profile editing
     */
    private static class InMemorySharedPreferences implements SharedPreferences {
        private final Map<String, Object> values;

        public InMemorySharedPreferences(Map<String, ?> initialValues) {
            this.values = new HashMap<>(initialValues != null ? initialValues : new HashMap<>());
        }

        @Override
        public Map<String, ?> getAll() {
            return new HashMap<>(values);
        }

        @Override
        public String getString(String key, String defValue) {
            Object value = values.get(key);
            return value instanceof String ? (String) value : defValue;
        }

        @Override
        public int getInt(String key, int defValue) {
            Object value = values.get(key);
            if (value instanceof Number) {
                return ((Number) value).intValue();
            }
            return defValue;
        }

        @Override
        public long getLong(String key, long defValue) {
            Object value = values.get(key);
            if (value instanceof Number) {
                return ((Number) value).longValue();
            }
            return defValue;
        }

        @Override
        public float getFloat(String key, float defValue) {
            Object value = values.get(key);
            return value instanceof Number ? ((Number)value).floatValue() : defValue;
        }

        @Override
        public boolean getBoolean(String key, boolean defValue) {
            Object value = values.get(key);
            return value instanceof Boolean ? (Boolean) value : defValue;
        }

        @Override
        public java.util.Set<String> getStringSet(String key, java.util.Set<String> defValues) {
            Object value = values.get(key);
            if (!(value instanceof java.util.Collection<?>)) return defValues;
            java.util.Set<String> result = new java.util.LinkedHashSet<>();
            for (Object item : (java.util.Collection<?>)value) {
                if (!(item instanceof String)) return defValues;
                result.add((String)item);
            }
            return result;
        }

        @Override
        public boolean contains(String key) {
            return values.containsKey(key);
        }

        @Override
        public Editor edit() {
            return new InMemoryEditor();
        }

        @Override
        public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {
        }

        @Override
        public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {
        }

        private class InMemoryEditor implements Editor {
            private final Map<String, Object> changes = new HashMap<>();

            @Override
            public Editor putString(String key, String value) {
                changes.put(key, value);
                return this;
            }

            @Override
            public Editor putInt(String key, int value) {
                changes.put(key, value);
                return this;
            }

            @Override
            public Editor putLong(String key, long value) {
                changes.put(key, value);
                return this;
            }

            @Override
            public Editor putFloat(String key, float value) {
                changes.put(key, value);
                return this;
            }

            @Override
            public Editor putBoolean(String key, boolean value) {
                changes.put(key, value);
                return this;
            }

            @Override
            public Editor putStringSet(String key, java.util.Set<String> values) {
                changes.put(key, values);
                return this;
            }

            @Override
            public Editor remove(String key) {
                changes.put(key, null);
                return this;
            }

            @Override
            public Editor clear() {
                values.clear();
                return this;
            }

            @Override
            public boolean commit() {
                apply();
                return true;
            }

            @Override
            public void apply() {
                for (Map.Entry<String, Object> entry : changes.entrySet()) {
                    if (entry.getValue() == null) {
                        values.remove(entry.getKey());
                    } else {
                        values.put(entry.getKey(), entry.getValue());
                    }
                }
                changes.clear();
            }
        }
    }
}