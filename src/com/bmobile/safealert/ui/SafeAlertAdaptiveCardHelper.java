package com.bmobile.safealert.ui;

import android.content.res.Resources;
import android.text.TextUtils;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceScreen;
import androidx.preference.SwitchPreferenceCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bmobile.safealert.R;
import com.android.settingslib.widget.IllustrationPreference;

import java.util.ArrayList;
import java.util.List;

/**
 * Applies grouped adaptive card layouts to SafeAlert preference screens (appsec-style).
 */
public final class SafeAlertAdaptiveCardHelper {

    private static final int DEFAULT_LAYOUT = androidx.preference.R.layout.preference;

    private SafeAlertAdaptiveCardHelper() {}

    public static void apply(@Nullable PreferenceScreen screen) {
        if (screen == null) {
            return;
        }

        clearAdaptiveCardLayouts(screen);

        final List<Preference> rootCards = new ArrayList<>();
        for (int i = 0; i < screen.getPreferenceCount(); i++) {
            final Preference child = screen.getPreference(i);
            if (child instanceof PreferenceCategory) {
                applyToCategory((PreferenceCategory) child);
            } else if (isCardCandidate(child)) {
                rootCards.add(child);
            }
        }
        applyLayoutGroup(rootCards);
        styleCategories(screen);
        styleFooter(screen);
    }

    private static void styleFooter(@Nullable PreferenceScreen screen) {
        if (screen == null) {
            return;
        }
        final Preference footer = screen.findPreference("safealert_footer");
        if (footer != null) {
            footer.setLayoutResource(R.layout.safealert_preference_footer);
        }
    }

    private static void styleCategories(@Nullable PreferenceGroup group) {
        if (group == null) {
            return;
        }
        for (int i = 0; i < group.getPreferenceCount(); i++) {
            final Preference child = group.getPreference(i);
            if (child instanceof PreferenceCategory) {
                final PreferenceCategory category = (PreferenceCategory) child;
                if (category.isVisible() && !TextUtils.isEmpty(category.getTitle())) {
                    category.setLayoutResource(R.layout.safealert_preference_category);
                }
                styleCategories(category);
            }
        }
    }

    private static void applyToCategory(@NonNull PreferenceCategory category) {
        final List<Preference> cards = new ArrayList<>();
        for (int i = 0; i < category.getPreferenceCount(); i++) {
            final Preference child = category.getPreference(i);
            if (child instanceof PreferenceCategory) {
                applyToCategory((PreferenceCategory) child);
                continue;
            }
            if (isCardCandidate(child)) {
                cards.add(child);
            }
        }
        applyLayoutGroup(cards);
    }

    private static void applyLayoutGroup(@NonNull List<Preference> cards) {
        cards.removeIf(pref -> !pref.isVisible());
        final int size = cards.size();
        if (size == 0) {
            return;
        }

        for (int i = 0; i < size; i++) {
            final Preference pref = cards.get(i);
            final boolean isSwitch = pref instanceof SwitchPreferenceCompat;
            final int layout;
            if (size == 1) {
                layout = isSwitch
                        ? R.layout.safealert_adaptive_preference_card_top_switch
                        : R.layout.safealert_adaptive_preference_card;
            } else if (i == 0) {
                layout = isSwitch
                        ? R.layout.safealert_adaptive_preference_card_top_switch
                        : R.layout.safealert_adaptive_preference_card_top;
            } else if (i == size - 1) {
                layout = isSwitch
                        ? R.layout.safealert_adaptive_preference_card_bottom_switch
                        : R.layout.safealert_adaptive_preference_card_bottom;
            } else {
                layout = isSwitch
                        ? R.layout.safealert_adaptive_preference_card_middle_switch
                        : R.layout.safealert_adaptive_preference_card_middle;
            }
            pref.setLayoutResource(layout);
            if (isSwitch) {
                pref.setWidgetLayoutResource(R.layout.safealert_preference_widget_switch);
            }
        }
    }

    private static boolean isCardCandidate(@Nullable Preference preference) {
        if (preference == null || !preference.isVisible()) {
            return false;
        }
        if (isSeekBarPreference(preference) || hasNonAdaptiveCustomLayout(preference)) {
            return false;
        }
        if (preference instanceof IllustrationPreference) {
            return false;
        }
        final String key = preference.getKey();
        if ("safealert_footer".equals(key)
                || "safealert_tagline".equals(key)
                || "safealert_setup_banner".equals(key)
                || "safealert_kidsafety".equals(key)
                || "safealert_test".equals(key)
                || "safealert_more".equals(key)
                || "safealert_intro".equals(key)
                || "safealert_resources".equals(key)
                || "safealert_sos_mode_intro".equals(key)
                || "safealert_sos_illustration".equals(key)
                || "safealert_sos_mode_tip".equals(key)
                || "safealert_sos_mode_kids".equals(key)
                || "safealert_mode_off".equals(key)
                || "safealert_mode_sms".equals(key)
                || "safealert_mode_full".equals(key)) {
            return false;
        }
        return true;
    }

    private static boolean isSeekBarPreference(@NonNull Preference preference) {
        return preference instanceof androidx.preference.SeekBarPreference
                || preference.getClass().getSimpleName().contains("SeekBar");
    }

    private static boolean hasNonAdaptiveCustomLayout(@NonNull Preference preference) {
        final int layout = preference.getLayoutResource();
        if (layout == 0 || layout == DEFAULT_LAYOUT) {
            return false;
        }
        try {
            final Resources resources = preference.getContext().getResources();
            final String layoutName = resources.getResourceEntryName(layout);
            if (TextUtils.equals(layoutName, "switch_preference")
                    || TextUtils.equals(layoutName, "switch_preference_compat")
                    || TextUtils.equals(layoutName, "preference")) {
                return false;
            }
            if (layoutName.startsWith("safealert_adaptive_preference_card")) {
                return false;
            }
            return true;
        } catch (Resources.NotFoundException e) {
            return true;
        }
    }

    private static void clearAdaptiveCardLayouts(@NonNull PreferenceGroup group) {
        for (int i = 0; i < group.getPreferenceCount(); i++) {
            final Preference child = group.getPreference(i);
            if (child instanceof PreferenceCategory) {
                clearAdaptiveCardLayouts((PreferenceCategory) child);
                continue;
            }
            if (hasAdaptiveCardLayout(child)) {
                child.setLayoutResource(DEFAULT_LAYOUT);
            }
        }
    }

    private static boolean hasAdaptiveCardLayout(@NonNull Preference preference) {
        final int layout = preference.getLayoutResource();
        if (layout == 0 || layout == DEFAULT_LAYOUT) {
            return false;
        }
        try {
            final String layoutName = preference.getContext().getResources()
                    .getResourceEntryName(layout);
            return layoutName.startsWith("safealert_adaptive_preference_card");
        } catch (Resources.NotFoundException e) {
            return false;
        }
    }

    /** Extra list padding and no dividers so cards breathe under the toolbar. */
    public static void tunePreferenceList(@NonNull PreferenceFragmentCompat fragment) {
        fragment.setDivider(null);
        fragment.setDividerHeight(0);
        final RecyclerView list = fragment.getListView();
        if (list == null) {
            return;
        }
        list.setClipToPadding(false);
        list.setBackgroundColor(ContextCompat.getColor(fragment.requireContext(),
                R.color.safealert_window_background));
        final int top = fragment.getResources().getDimensionPixelSize(R.dimen.safealert_list_padding_top);
        final int bottom = fragment.getResources().getDimensionPixelSize(
                R.dimen.safealert_list_padding_bottom);
        list.setPadding(list.getPaddingLeft(), top, list.getPaddingRight(), bottom);
        list.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
    }
}
