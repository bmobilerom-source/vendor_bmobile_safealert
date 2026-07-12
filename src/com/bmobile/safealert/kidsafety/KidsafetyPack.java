package com.bmobile.safealert.kidsafety;

import java.util.Collections;
import java.util.List;

/**
 * Guide entry for KidSafety grid.
 * Everaid packs use {@link #steps}; Help Kit guides use {@link #pdfAsset} (PDF shown verbatim).
 */
public final class KidsafetyPack {
    public final String id;
    public final String umbrella;
    public final String title;
    public final String oneLiner;
    public final String cta;
    public final String urgency;
    public final int etaMin;
    public final List<KidsafetyStep> steps;
    /** Asset path under assets/, e.g. {@code helpkit/bleeding.pdf}. Empty for step packs. */
    public final String pdfAsset;

    public KidsafetyPack(
            String id,
            String umbrella,
            String title,
            String oneLiner,
            String cta,
            String urgency,
            int etaMin,
            List<KidsafetyStep> steps) {
        this(id, umbrella, title, oneLiner, cta, urgency, etaMin, steps, "");
    }

    public KidsafetyPack(
            String id,
            String umbrella,
            String title,
            String oneLiner,
            String cta,
            String urgency,
            int etaMin,
            List<KidsafetyStep> steps,
            String pdfAsset) {
        this.id = id != null ? id : "";
        this.umbrella = umbrella != null ? umbrella : "";
        this.title = title != null ? title : "";
        this.oneLiner = oneLiner != null ? oneLiner : "";
        this.cta = cta != null ? cta : "";
        this.urgency = urgency != null ? urgency : "";
        this.etaMin = etaMin > 0 ? etaMin : 0;
        this.steps = steps != null
                ? Collections.unmodifiableList(steps)
                : Collections.emptyList();
        this.pdfAsset = pdfAsset != null ? pdfAsset : "";
    }

    public boolean isPdfGuide() {
        return !pdfAsset.isEmpty();
    }
}
