package com.bmobile.safealert.kidsafety;

/** One guide step. title/body must be displayed verbatim. */
public final class KidsafetyStep {
    public final String id;
    public final String title;
    public final String body;
    public final int timerSec;

    public KidsafetyStep(String id, String title, String body, int timerSec) {
        this.id = id != null ? id : "";
        this.title = title != null ? title : "";
        this.body = body != null ? body : "";
        this.timerSec = timerSec;
    }
}
