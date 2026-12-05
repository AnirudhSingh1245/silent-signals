package com.silentsignals.model;

/** One recorded activity, prepared for display. */
public record ActivityRecord(long id, String type, long occurredAt, String subject) {

    /** A readable version of the stored type code. */
    public String typeLabel() {
        return switch (type) {
            case "APP_LAUNCH" -> "App launched";
            case "FILE_CREATED" -> "File created";
            case "FILE_MODIFIED" -> "File modified";
            case "FILE_DELETED" -> "File deleted";
            default -> type;
        };
    }
}
