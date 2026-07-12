package com.bmobile.safealert.kidsafety;

/**
 * KidSafety — native reverse-engineered Everaid-style emergency guides app.
 *
 * Offline-first: seed packs ship in the APK ({@code R.raw.kidsafety_seed_packs}).
 * Step title/body are shown verbatim — never rewritten.
 *
 * Upstream inspiration (Apache-2.0): https://github.com/ma1orek/Everaid
 * No cloud AI / Supabase — local packs only.
 */
public final class KidsafetyConstants {
    public static final String ACTION_OPEN = "com.bmobile.safealert.OPEN_KIDSAFETY";

    /** Attribution commit for seed packs adapted from Everaid. */
    public static final String PACKS_COMMIT_SHA = "770824b2e6493965353fb9a4f92a93cdd8868418";

    /** Optional remote update URL (settings only — not required for first use). */
    public static final String PACKS_RAW_URL =
            "https://raw.githubusercontent.com/ma1orek/Everaid/"
                    + PACKS_COMMIT_SHA
                    + "/assets/seed/packs.json";

    public static final String PACKS_MIRROR_URL = "";

    public static final String STORE_DIR = "kidsafety";
    public static final String PACKS_FILE = "packs.json";
    public static final String META_FILE = "packs_meta.json";

    public static final String ATTR_SOURCE =
            "Guide content adapted from Everaid seed packs (Apache-2.0) and Help Kit "
                    + "onepagers (CC0 1.0). https://github.com/ma1orek/Everaid · "
                    + "https://github.com/ai-village-agents/help-kit";

    /** Help Kit onepager PDFs in assets/helpkit/ (CC0). */
    public static final String HELPKIT_COMMIT_SHA = "5bbc4348a33ad3063b5b4e5f2663e583731b333c";
    public static final String HELPKIT_ASSET_DIR = "helpkit";

    private KidsafetyConstants() {}
}
