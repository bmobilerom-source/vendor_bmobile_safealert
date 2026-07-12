package com.bmobile.safealert.kidsafety;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Help Kit CC0 onepager PDFs bundled under {@code assets/helpkit/}.
 * Titles/summaries are catalog labels only — PDF body is never rewritten.
 *
 * Upstream: https://github.com/ai-village-agents/help-kit (CC0 1.0)
 * Pinned commit: {@link KidsafetyConstants#HELPKIT_COMMIT_SHA}
 */
public final class KidsafetyHelpKitCatalog {
    private KidsafetyHelpKitCatalog() {}

    public static List<KidsafetyPack> all() {
        List<KidsafetyPack> out = new ArrayList<>();
        // Titles/oneLiners taken from Help Kit page names — content is the PDF itself.
        out.add(pdf("helpkit_bleeding", "HEALTH", "Severe Bleeding",
                "Stop the bleed — press, pack, tourniquet basics.", "EMERGENCY", "bleeding.pdf"));
        out.add(pdf("helpkit_choking", "HEALTH", "Choking",
                "Help someone who is choking — adult and child cues.", "EMERGENCY", "choking.pdf"));
        out.add(pdf("helpkit_cpr", "HEALTH", "CPR",
                "Hands-only and rescue-breath basics while help is coming.", "EMERGENCY", "cpr.pdf"));
        out.add(pdf("helpkit_burns", "HEALTH", "Burns",
                "Cool the burn and know when to get emergency help.", "WARNING", "burns.pdf"));
        out.add(pdf("helpkit_seizure", "HEALTH", "Seizure",
                "Keep the person safe and time the seizure.", "EMERGENCY", "seizure.pdf"));
        out.add(pdf("helpkit_allergy", "HEALTH", "Severe Allergy",
                "Anaphylaxis signs and emergency response.", "EMERGENCY", "allergy.pdf"));
        out.add(pdf("helpkit_stroke", "HEALTH", "Stroke",
                "FAST signs — face, arms, speech, time.", "EMERGENCY", "stroke.pdf"));
        out.add(pdf("helpkit_heart", "HEALTH", "Heart Attack",
                "Warning signs and what to do while waiting for help.", "EMERGENCY", "heart.pdf"));
        out.add(pdf("helpkit_ors", "HEALTH", "Dehydration & ORS",
                "Oral rehydration when someone is dehydrated.", "WARNING", "ors.pdf"));
        out.add(pdf("helpkit_naloxone", "HEALTH", "Opioid Overdose",
                "Recognize overdose and naloxone response basics.", "EMERGENCY", "naloxone.pdf"));
        out.add(pdf("helpkit_heat", "SURVIVE", "Extreme Heat",
                "Heat illness recognition and cooling steps.", "WARNING", "heat.pdf"));
        out.add(pdf("helpkit_cold", "SURVIVE", "Cold Safety",
                "Hypothermia and frostbite response basics.", "WARNING", "cold.pdf"));
        out.add(pdf("helpkit_smoke", "SURVIVE", "Wildfire Smoke",
                "Protect lungs and know when to seek help.", "WARNING", "smoke.pdf"));
        out.add(pdf("helpkit_triage", "SURVIVE", "Triage",
                "When many people are hurt — simple priority check.", "INFO", "triage.pdf"));
        return Collections.unmodifiableList(out);
    }

    private static KidsafetyPack pdf(
            String id,
            String umbrella,
            String title,
            String oneLiner,
            String urgency,
            String fileName) {
        return new KidsafetyPack(
                id,
                umbrella,
                title,
                oneLiner,
                "Open guide",
                urgency,
                5,
                Collections.emptyList(),
                "helpkit/" + fileName);
    }
}
