package com.sonara.models;

/** Original bundled artwork; clients select a preset rather than uploading a file. */
public enum CoverPreset {
    WARM_WAVES("warm-waves"),
    LAVENDER_DUSK("lavender-dusk"),
    SAGE_LINES("sage-lines");

    private final String fileName;

    CoverPreset(String fileName) {
        this.fileName = fileName;
    }

    public String getCoverUrl() {
        return "/covers/" + fileName + ".svg";
    }
}
