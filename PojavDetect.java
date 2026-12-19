package dev.nexus.util;

public final class PojavDetect {
    private static Boolean cached;

    private PojavDetect() {
    }

    public static boolean isPojav() {
        if (cached != null) return cached;
        boolean found = false;
        for (String k : System.getenv().keySet()) {
            if (k.toUpperCase().startsWith("POJAV")) {
                found = true;
                break;
            }
        }
        if (!found) {
            for (String k : System.getProperties().stringPropertyNames()) {
                if (k.toLowerCase().contains("pojav")) {
                    found = true;
                    break;
                }
            }
        }
        cached = found;
        return found;
    }
}
