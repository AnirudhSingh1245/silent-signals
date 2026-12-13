package com.silentsignals.service.pattern;

import com.silentsignals.util.HashUtil;

import java.util.List;

/** Computes deterministic SHA-256 fingerprints for ordered event-key sequences. */
public final class Fingerprinter {

    private Fingerprinter() {
    }

    public static String fingerprint(List<String> eventKeys) {
        String canonical = String.join(" -> ", eventKeys);
        return HashUtil.sha256(canonical);
    }
}
