package com.silentsignals.util;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;

/** Helper methods for normalizing file paths, executable names and extensions. */
public final class PathUtil {

    private PathUtil() {
    }

    /** Normalizes a path string for consistent storage and comparison. */
    public static String normalizePath(String rawPath) {
        if (rawPath == null || rawPath.isBlank()) {
            return "";
        }
        try {
            return Paths.get(rawPath.trim()).toAbsolutePath().normalize().toString();
        } catch (InvalidPathException e) {
            return rawPath.trim();
        }
    }

    /** Extracts a lowercased file name (for example "idea64.exe") from a path. */
    public static String extractExecutableName(String executablePath) {
        String fileName = extractFileName(executablePath);
        return fileName.toLowerCase(Locale.ROOT);
    }

    /** Extracts the last segment of a path. */
    public static String extractFileName(String pathString) {
        if (pathString == null || pathString.isBlank()) {
            return "";
        }
        try {
            Path fileName = Paths.get(pathString.trim()).getFileName();
            return fileName != null ? fileName.toString() : pathString.trim();
        } catch (InvalidPathException e) {
            int slash = Math.max(pathString.lastIndexOf('/'), pathString.lastIndexOf('\\'));
            return slash >= 0 ? pathString.substring(slash + 1) : pathString.trim();
        }
    }

    /** Derives a human-readable display name from an executable name (e.g. "idea64.exe" -> "idea64"). */
    public static String friendlyAppName(String executablePath) {
        String fileName = extractFileName(executablePath);
        int dot = fileName.lastIndexOf('.');
        String base = dot > 0 ? fileName.substring(0, dot) : fileName;
        if (base.isEmpty()) {
            return fileName;
        }
        return Character.toUpperCase(base.charAt(0)) + base.substring(1);
    }

    /** Extracts a lowercased file extension including the dot (e.g. ".java"), or "(no ext)" if none. */
    public static String extractExtension(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return "(no ext)";
        }
        String name = extractFileName(fileName);
        int dot = name.lastIndexOf('.');
        if (dot <= 0 || dot == name.length() - 1) {
            return "(no ext)";
        }
        return name.substring(dot).toLowerCase(Locale.ROOT);
    }
}
