package moe.derp.worldclock;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.regex.Pattern;

final class Zones {
    // Differences can span two calendar boundaries even with only 25 hours between zones.
    static String day(Instant now, ZoneId local, ZoneId target) {
        long days = now.atZone(target).toLocalDate().toEpochDay()
                - now.atZone(local).toLocalDate().toEpochDay();
        if (days == 0) return "Today";
        if (days == 1) return "Tomorrow";
        if (days == -1) return "Yesterday";
        return days < 0 ? -days + " days ago" : "In " + days + " days";
    }

    static Instant nextMinute(Instant now) {
        return now.truncatedTo(java.time.temporal.ChronoUnit.MINUTES).plusSeconds(60);
    }

    static String delta(Instant now, ZoneId local, ZoneId target) {
        int seconds = target.getRules().getOffset(now).getTotalSeconds()
                - local.getRules().getOffset(now).getTotalSeconds();
        int minutes = Math.abs(seconds) / 60;
        return String.format(java.util.Locale.ROOT, "%s%02d%02d",
                seconds < 0 ? "-" : "+", minutes / 60, minutes % 60);
    }

    private static final Pattern THREE = Pattern.compile("[A-Z]{3}");
    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("z", Locale.US);

    static String city(String id) {
        return id.substring(id.lastIndexOf('/') + 1).replace('_', ' ');
    }

    // Android's English CLDR often returns a numeric GMT offset even for JST or CET.
    static String code(Instant now, ZoneId zone) {
        String id = zone.getId();
        boolean dst = zone.getRules().isDaylightSavings(now);
        switch (id) {
            case "UTC": case "Etc/UTC": return "UTC";
            case "Europe/London": case "Europe/Belfast": return dst ? "BST" : "GMT";
            case "Europe/Dublin": return dst ? "IST" : "GMT";
            case "Asia/Tokyo": return "JST";
            case "Asia/Seoul": return "KST";
            case "Asia/Shanghai": case "Asia/Taipei": return "CST";
            case "Asia/Kolkata": case "Asia/Calcutta": return "IST";
            case "Asia/Kathmandu": case "Asia/Katmandu": return "NPT";
            case "Asia/Singapore": return "SGT";
            case "Asia/Hong_Kong": return "HKT";
            case "Asia/Dubai": return "GST";
            case "Asia/Bangkok": case "Asia/Ho_Chi_Minh": return "ICT";
            case "Asia/Karachi": return "PKT";
            case "Asia/Manila": return "PHT";
            case "Europe/Moscow": return "MSK";
            case "Europe/Istanbul": return "TRT";
            case "Pacific/Kiritimati": return "LIT";
            case "Pacific/Honolulu": return "HST";
            case "America/Sao_Paulo": return "BRT";
            case "Australia/Sydney": return "SYD";
            case "Australia/Melbourne": return "MEL";
            case "Pacific/Auckland": return "AKL";
        }
        String label = SHORT.format(now.atZone(zone));
        if (THREE.matcher(label).matches()) return label;
        if (id.startsWith("Europe/") && !dst) {
            int hours = zone.getRules().getOffset(now).getTotalSeconds() / 3600;
            if (hours == 1) return "CET";
            if (hours == 2) return "EET";
            if (hours == 0) return "WET";
        }
        // No universal three-letter code exists. Use a city shorthand, never cut a
        // seasonal code (e.g. CEST) to a different zone (CES).
        String city = city(id).toUpperCase(Locale.ROOT).replaceAll("[^A-Z]", "");
        return (city + "UTC").substring(0, 3);
    }
}
