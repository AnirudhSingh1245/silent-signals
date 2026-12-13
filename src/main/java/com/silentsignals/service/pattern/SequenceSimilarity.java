package com.silentsignals.service.pattern;

import java.util.List;

/** Computes Longest Common Subsequence (LCS) similarity between two token sequences. */
public final class SequenceSimilarity {

    public static final double DEFAULT_THRESHOLD = 0.80;

    private SequenceSimilarity() {
    }

    public static int lcsLength(List<String> a, List<String> b) {
        if (a == null || b == null || a.isEmpty() || b.isEmpty()) {
            return 0;
        }
        int m = a.size();
        int n = b.size();
        int[][] dp = new int[m + 1][n + 1];
        for (int i = 1; i <= m; i++) {
            for (int j = 1; j <= n; j++) {
                if (a.get(i - 1).equals(b.get(j - 1))) {
                    dp[i][j] = dp[i - 1][j - 1] + 1;
                } else {
                    dp[i][j] = Math.max(dp[i - 1][j], dp[i][j - 1]);
                }
            }
        }
        return dp[m][n];
    }

    public static double similarity(List<String> a, List<String> b) {
        if (a == null || b == null || a.isEmpty() || b.isEmpty()) {
            return 0.0;
        }
        int maxLen = Math.max(a.size(), b.size());
        return (double) lcsLength(a, b) / maxLen;
    }

    public static boolean areSimilar(List<String> a, List<String> b) {
        return similarity(a, b) >= DEFAULT_THRESHOLD;
    }
}
