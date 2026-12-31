package com.limelight.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.TextUtils;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import androidx.preference.ListPreference;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;

import androidx.activity.OnBackPressedCallback;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.limelight.R;
import com.limelight.profiles.ProfilesManager;

import java.util.*;

import static com.limelight.ui.ArrowStyle.*;

/** One set of native preference controls. Search and the category list change only visibility. */
// This runtime wrapper needs an attached preference fragment and its inflated RecyclerView.
@android.annotation.SuppressLint("ViewConstructor")
public final class ArrowSettingsView extends LinearLayout {
    public static final class Navigation extends ViewModel {
        String section;
        String query = "";
        // Where the open page and the list of groups are scrolled to. A fold can rebuild both.
        int row, offset, list;

        public void open(String key) { section = key; }
    }

    private final PreferenceFragmentCompat fragment;
    private final ArrowStyle style;
    private final Navigation nav;
    private final boolean draft;
    private final View preferences;
    private final ScrollView sidebar;
    private final LinearLayout sections;
    private final EditText search;
    private final ImageButton clear;
    private final TextView scope, empty;
    private final List<Group> groups = new ArrayList<>();
    private boolean wide;
    private final OnBackPressedCallback back = new OnBackPressedCallback(false) {
        @Override public void handleOnBackPressed() {
            if (!nav.query.isEmpty()) clearSearch();
            else {
                String left = nav.section;
                choose(null);
                focusGroup(left);
            }
        }
    };

    private static final class Group {
        final PreferenceCategory category;
        final List<Preference> rows = new ArrayList<>();
        final int icon;
        final String hint;
        LinearLayout button;

        Group(PreferenceCategory category, int icon, String hint) {
            this.category = category;
            this.icon = icon;
            this.hint = hint;
            // Capture draft and device restrictions once, before applying the first filter.
            for (int i = 0; i < category.getPreferenceCount(); i++) {
                Preference row = category.getPreference(i);
                if (row.isVisible()) {
                    rows.add(row);
                    if (row instanceof ListPreference && row.getSummaryProvider() == null) {
                        ListPreference list = (ListPreference) row;
                        CharSequence description = list.getSummary();
                        list.setSummaryProvider((Preference.SummaryProvider<ListPreference>) item -> {
                            CharSequence value = item.getEntry();
                            if (TextUtils.isEmpty(value)) return description;
                            SpannableStringBuilder summary = new SpannableStringBuilder(value);
                            summary.setSpan(new ForegroundColorSpan(ACCENT), 0, value.length(),
                                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                            if (!TextUtils.isEmpty(description) && !value.equals(description)) summary.append("\n").append(description);
                            return summary;
                        });
                    }
                }
            }
        }

        boolean caption(Preference p) { return p.getKey().startsWith("section_"); }

        boolean filter(boolean selected, String query) {
            Set<String> visible = new HashSet<>();
            String caption = "";
            for (Preference p : rows) {
                if (caption(p)) {
                    caption = p.getTitle().toString();
                } else if (query.isEmpty() ? selected : matches(p, caption, query)) {
                    visible.add(p.getKey());
                    // Disabled search results need their controlling switch in reach too.
                    String dependency = p.getDependency();
                    while (dependency != null && visible.add(dependency)) {
                        Preference parent = category.findPreference(dependency);
                        dependency = parent == null ? null : parent.getDependency();
                    }
                }
            }
            boolean hasRows = false;
            for (int i = rows.size() - 1; i >= 0; i--) {
                Preference p = rows.get(i);
                if (caption(p)) {
                    p.setVisible(query.isEmpty() && hasRows);
                    hasRows = false;
                } else {
                    p.setVisible(visible.contains(p.getKey()));
                    hasRows |= p.isVisible();
                }
            }
            category.setVisible(!visible.isEmpty());
            return category.isVisible();
        }

        private String previousGroup(Preference row, String caption) {
            Context c = row.getContext();
            switch (row.getKey()) {
                case "checkbox_unlock_fps": case "checkbox_reduce_refresh_rate":
                case "checkbox_full_range": case "video_format":
                    return c.getString(R.string.category_advanced_settings);
                case "checkbox_smart_clipboard_sync": case "checkbox_smart_clipboard_sync_toast":
                case "checkbox_hide_clipboard_content":
                    return c.getString(R.string.category_general_settings);
                case "checkbox_enable_sops": case "checkbox_host_audio":
                    return c.getString(R.string.category_host_settings);
                case "checkbox_enable_perf_logging": case "share_performance_logs":
                case "arrow_report_issue": case "pref_debug_info":
                case "list_languages": case "option_software_release":
                    return c.getString(R.string.title_settings_misc);
            }
            switch (category.getKey()) {
                case "category_video_settings": return c.getString(R.string.category_video_settings);
                case "category_audio_settings": return c.getString(R.string.category_audio_settings);
                case "category_interface_settings": return c.getString(R.string.category_ui_settings);
                case "category_keyboard_settings": return c.getString(R.string.title_special_key_layout);
                case "category_controls_settings":
                    if (caption.isEmpty()) return c.getString(R.string.category_on_screen_controls_settings);
                    if (caption.equals(c.getString(R.string.section_gamepad))) return c.getString(R.string.category_gamepad_settings);
                    if (caption.equals(c.getString(R.string.section_touch_sensitivity))) return c.getString(R.string.title_virtual_trackpad_settings);
                    return c.getString(R.string.category_input_settings);
                default: return "";
            }
        }

        private boolean matches(Preference row, String caption, String query) {
            String key = row.getKey();
            String alias = "";
            switch (key) {
                case "video_format": alias = "codec h264 h265 hevc av1"; break;
                case "list_fps": case "checkbox_unlock_fps": alias = "frame rate framerate fps"; break;
                case "checkbox_use_virtual_display": alias = "apollo monitor screen"; break;
                case "arrow_control_profiles": alias = "controller gamepad layout shortcuts import export"; break;
                case "arrow_tutorial": alias = "how to help walkthrough guide welcome tour getting started onboarding setup"; break;
                case "arrow_stream_profiles": alias = "quality resolution presets fps"; break;
                case "checkbox_controller_menu": alias = "controller gamepad start double press tap hold shortcut overlay"; break;
                case "checkbox_mouse_emulation": alias = "controller gamepad start hold mouse emulation shortcut"; break;
                case "checkbox_enable_floating_button": alias = "toolbar floating menu"; break;
                case "checkbox_show_onscreen_controls": alias = "controller gamepad virtual buttons"; break;
            }
            // People may search using the previous localized group names, including Advanced.
            String legacy = previousGroup(row, caption);
            String corpus = (category.getTitle()+" "+caption+" "+legacy+" "+row.getTitle()+" "+
                    (row.getSummary()==null ? "" : row.getSummary())+" "+key.replace('_',' ')+" "+alias)
                    .toLowerCase(Locale.ROOT);
            for (String word : query.split("\\s+")) if (!corpus.contains(word)) return false;
            return true;
        }
    }

    public ArrowSettingsView(PreferenceFragmentCompat fragment, View preferences, boolean draft) {
        super(fragment.requireContext());
        this.fragment = fragment;
        this.preferences = preferences;
        this.draft = draft;
        style = new ArrowStyle(fragment.requireActivity());
        nav = new ViewModelProvider(fragment.requireActivity()).get(Navigation.class);
        setOrientation(VERTICAL);
        setBackgroundColor(BG);
        setFocusableInTouchMode(true);
        requestFocus();
        register("video", R.drawable.ar_display, "Resolution, frame rate, codec");
        register("audio", R.drawable.ar_sound, "Channels, effects, host speakers");
        register("controls", R.drawable.ar_gamepad, "Gamepad, touch and mouse");
        register("profiles", R.drawable.ar_profiles, "Layouts and stream presets");
        register("keyboard", R.drawable.ar_keyboard, "Keys, clipboard and layout files");
        register("interface", R.drawable.ar_interface, "Toolbar, zoom, language");
        register("connection", R.drawable.ar_connect, "Local network, display and resume");
        register("diagnostics", R.drawable.ar_performance, draft ? "Performance overlay" : getContext().getString(R.string.ar_diagnostics_hint));
        register("about", R.drawable.ar_info, "Tutorial, version and releases");

        LinearLayout header = style.layout(false);
        header.setPadding(dp(6), dp(5), dp(12), dp(5));
        if (!draft) header.addView(iconButton(R.drawable.ar_back,"Back", () -> fragment.requireActivity().onBackPressed()));
        TextView heading = style.text(draft ? "Draft" : "Settings", 19, TEXT);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        heading.setPadding(dp(6),0,dp(14),0);
        header.addView(heading);
        LinearLayout searchBox = style.layout(false);
        searchBox.setBackground(style.shape(SURFACE,CONTROL));
        searchBox.setPadding(dp(12),0,0,0);
        searchBox.addView(style.icon(R.drawable.ar_search, MUTED, 20));
        search = new EditText(getContext());
        search.setTag("settings-search");
        search.setHint("Search");
        search.setContentDescription("Search all settings");
        search.setBackground(null);
        search.setPadding(dp(8),dp(8),0,dp(8));
        search.setTextColor(TEXT);
        search.setHintTextColor(MUTED);
        search.setSingleLine(true);
        search.setTextSize(15);
        search.setMinHeight(dp(48));
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        search.setText(nav.query);
        search.setSelection(search.length());
        searchBox.addView(search, style.flex());
        clear = iconButton(R.drawable.ar_close, "Clear search", this::clearSearch);
        searchBox.addView(clear);
        header.addView(searchBox, style.flex());
        addView(header);
        scope = style.text("", 13, MUTED);
        scope.setPadding(dp(18),0,dp(16),dp(10));
        scope.setMaxLines(2);
        scope.setEllipsize(TextUtils.TruncateAt.END);
        addView(scope);
        LinearLayout body = style.layout(false);
        body.setGravity(Gravity.TOP);
        sections = style.layout(true);
        sidebar = new ScrollView(getContext());
        sidebar.addView(sections);
        sidebar.setPadding(dp(10),0,dp(10),dp(10));
        sidebar.setClipToPadding(false);
        sidebar.setScrollBarStyle(SCROLLBARS_OUTSIDE_OVERLAY);
        body.addView(sidebar, new LayoutParams(-1,-1));
        body.addView(preferences, new LayoutParams(0,-1,1));
        empty = style.text(getContext().getString(R.string.ar_search_empty),16,MUTED);
        empty.setTag("settings-empty");
        empty.setGravity(Gravity.CENTER);
        body.addView(empty,new LayoutParams(0,-1,1));
        addView(body,new LayoutParams(-1,0,1));
        wide = getResources().getConfiguration().screenWidthDp >= 660;
        buildSidebar();
        refreshScope();
        filter(false);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            @Override public void onTextChanged(CharSequence s,int start,int before,int count) {}
            @Override public void afterTextChanged(Editable text) {
                nav.query = text.toString();
                filter(true);
            }
        });
        search.setOnEditorActionListener((v,action,e) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH) return false;
            hideKeyboard();
            return true;
        });
    }

    private int dp(int n) { return style.dp(n); }

    private void register(String key, int icon, String hint) {
        PreferenceCategory category = fragment.findPreference("category_"+key+"_settings");
        if (category != null) groups.add(new Group(category, icon, hint));
    }

    private ImageButton iconButton(int resource, String name, Runnable action) {
        ImageButton button = new ImageButton(getContext());
        button.setMinimumHeight(dp(48));
        button.setMinimumWidth(dp(48));
        button.setBackground(style.target(0,CONTROL));
        button.setContentDescription(name);
        ArrowButtonHint.bind(fragment.requireActivity(), button);
        button.setImageResource(resource);
        button.setColorFilter(TEXT);
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private void buildSidebar() {
        sections.removeAllViews();
        sidebar.getLayoutParams().width = wide ? dp(214) : LayoutParams.MATCH_PARENT;
        for (Group group : groups) {
            LinearLayout row = style.layout(false);
            group.button = row;
            row.setTag(group.category.getKey());
            row.setFocusable(true);
            row.setMinimumHeight(dp(wide ? 48 : 64));
            row.setPaddingRelative(dp(16),dp(wide ? 5 : 9),dp(12),dp(wide ? 5 : 9));
            row.addView(style.icon(group.icon,ACCENT,22));
            LinearLayout words = style.layout(true);
            words.setPadding(dp(9),0,dp(5),0);
            TextView label = style.text(group.category.getTitle().toString(),16,TEXT);
            label.setTypeface(Typeface.DEFAULT_BOLD);
            label.setPadding(dp(4),0,0,0);
            words.addView(label);
            if (!wide) {
                TextView hint = style.text(group.hint,13,MUTED);
                hint.setPadding(dp(4),dp(2),0,0);
                words.addView(hint);
                row.addView(words,style.flex());
                row.addView(style.icon(R.drawable.ar_next,MUTED,18));
            } else row.addView(words,style.flex());
            row.setOnClickListener(v -> {
                choose(group.category.getKey());
                // A keyboard or gamepad continues in the page it just opened.
                if (!wide && !isInTouchMode()) preferences.post(() -> fragment.getListView().requestFocus());
            });
            style.add(sections,row);
        }
    }

    @Override protected void onMeasure(int width, int height) {
        boolean split = MeasureSpec.getSize(width) >= dp(660);
        if (wide != split) {
            wide = split;
            buildSidebar();
            filter(false);
        }
        scope.setVisibility(MeasureSpec.getSize(height) < dp(290) ? GONE : VISIBLE);
        super.onMeasure(width, height);
    }

    public void refreshScope() {
        if (draft) {
            scope.setText(R.string.ar_scope_draft);
            return;
        }
        String controls = new ArrowProfiles(getContext()).activeName();
        String active = ProfilesManager.getInstance().getActiveName();
        scope.setText(TextUtils.isEmpty(active) ? getContext().getString(R.string.ar_scope_defaults,controls) :
                getContext().getString(R.string.ar_scope_override,active));
        fragment.findPreference("arrow_control_profiles").setSummary(
                "Using "+controls+" · Button layouts, shortcuts and toolbar");
        fragment.findPreference("arrow_stream_profiles").setSummary(
                (TextUtils.isEmpty(active) ? "Using defaults" : "Using "+active)+" · Saved settings such as resolution and frame rate");
        Preference reset = fragment.findPreference("option_reset_osc_preference");
        if (reset != null) reset.setSummary("Restore button sizes and positions in "+controls+" for the current layout.");
        Preference display = fragment.findPreference("checkbox_use_virtual_display");
        if (display != null) display.setSummary("Request a virtual screen from Apollo. Use the in-stream monitor picker to select displays for each PC.");
    }

    public void bindBack(LifecycleOwner owner) {
        fragment.requireActivity().getOnBackPressedDispatcher().addCallback(owner,back);
    }

    private void choose(String key) {
        nav.section = key;
        if (!nav.query.isEmpty()) clearSearch();
        else { hideKeyboard(); filter(true); }
    }

    private void hideKeyboard() {
        search.clearFocus();
        InputMethodManager keyboard = (InputMethodManager)getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (keyboard != null) keyboard.hideSoftInputFromWindow(search.getWindowToken(),0);
    }

    private void clearSearch() {
        search.setText("");
        hideKeyboard();
    }

    private void focusGroup(String key) {
        if (key == null || isInTouchMode()) return;
        View row = sections.findViewWithTag(key);
        if (row != null) row.requestFocus();
    }

    /** Call when the list exists. It keeps the page where it was while the window changes shape. */
    public void keepPlace() {
        RecyclerView list = fragment.getListView();
        list.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(RecyclerView view, int dx, int dy) {
                if (dy == 0) return;
                LinearLayoutManager layout = (LinearLayoutManager) view.getLayoutManager();
                nav.row = layout.findFirstVisibleItemPosition();
                View first = layout.findViewByPosition(nav.row);
                nav.offset = first == null ? 0 : first.getTop() - view.getPaddingTop();
                // Reading the first page on a wide screen is a choice too. Folding stays on it.
                if (wide && nav.section == null) nav.section = groups.get(0).category.getKey();
            }
        });
        sidebar.getViewTreeObserver().addOnScrollChangedListener(() -> {
            if (sidebar.getVisibility() == VISIBLE && sidebar.isLaidOut()) nav.list = sidebar.getScrollY();
        });
        int list0 = nav.list;
        sidebar.post(() -> sidebar.scrollTo(0, list0));
        restorePlace();
    }

    private void restorePlace() {
        RecyclerView list = fragment.getListView();
        if (list == null) return;
        int row = nav.row, offset = nav.offset;
        // The rows of a new page arrive after this pass.
        list.post(() -> {
            if (row == nav.row) ((LinearLayoutManager) list.getLayoutManager()).scrollToPositionWithOffset(row, offset);
        });
    }

    /** @param fresh another page or search, which starts at its top */
    private void filter(boolean fresh) {
        String query = nav.query.trim().toLowerCase(Locale.ROOT);
        String selected = nav.section == null && wide ? groups.get(0).category.getKey() : nav.section;
        boolean showList = wide || (selected == null && query.isEmpty());
        sidebar.setVisibility(showList ? VISIBLE : GONE);
        clear.setVisibility(nav.query.isEmpty() ? GONE : VISIBLE);
        back.setEnabled(!nav.query.isEmpty() || (!wide && nav.section != null));
        boolean any = false;
        for (Group group : groups) {
            boolean current = group.category.getKey().equals(selected);
            any |= group.filter(current,query);
            group.button.setSelected(current && query.isEmpty());
            group.button.setBackground(group.button.isSelected() ? style.current(false,CONTROL) : style.target(SURFACE,CONTROL));
        }
        preferences.setVisibility(any ? VISIBLE : GONE);
        empty.setVisibility(!any && !query.isEmpty() ? VISIBLE : GONE);
        if (fresh) {
            nav.row = nav.offset = 0;
            if (fragment.getListView() != null) fragment.getListView().scrollToPosition(0);
        }
        restorePlace();
    }
}
