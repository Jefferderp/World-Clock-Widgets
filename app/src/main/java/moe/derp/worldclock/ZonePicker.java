package moe.derp.worldclock;

import android.icu.util.TimeZone;
import java.text.Normalizer;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Immutable search index. Build off the UI thread; never fetch a location. */
final class ZonePicker {
    static final class Row {
        final String id, title, detail, key;
        Row(String id, Instant now) {
            this.id = id;
            ZoneId z = ZoneId.of(id);
            String region = TimeZone.getRegion(id);
            String country = region.equals("001") ? "" : new Locale("", region).getDisplayCountry(Locale.ENGLISH);
            title = Zones.city(id) + (country.isEmpty() ? "" : ", " + country);
            String offset = z.getRules().getOffset(now).getId().replace("Z", "+00:00");
            detail = Zones.code(now, z) + "   ·   UTC" + offset + "   ·   " + Zones.delta(now, ZoneId.systemDefault(), z) + " from phone";
            key = fold(title + " " + id + " " + detail + " " + region + " "
                    + DateTimeFormatter.ofPattern("zzzz", Locale.US).format(now.atZone(z)) + " " + aliases(id));
        }
        @Override public String toString() { return title + "\n" + detail; }
    }
    static String fold(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replace('_', ' ').trim();
    }
    private static String aliases(String id) {
        switch (id) {
            case "America/New_York": return "NYC Boston Washington Miami Philadelphia Atlanta Orlando Eastern";
            case "America/Chicago": return "Dallas Houston Austin Central";
            case "America/Los_Angeles": return "LA San Francisco Seattle Las Vegas San Diego Pacific";
            case "America/Denver": return "Salt Lake City Mountain";
            case "Asia/Kolkata": case "Asia/Calcutta": return "Mumbai Delhi Bangalore Kolkata Bengaluru Chennai";
            case "Asia/Tokyo": return "Osaka Kyoto";
            case "Asia/Shanghai": return "Beijing Shenzhen";
            case "Asia/Katmandu": return "Kathmandu";
            case "Europe/London": return "UK England Manchester Edinburgh";
            default: return "";
        }
    }
    static List<Row> load() {
        ArrayList<Row> rows = new ArrayList<>();
        Instant now = Instant.now();
        rows.add(new Row("UTC", now));
        Set<String> ids = ZoneId.getAvailableZoneIds();
        Set<String> used = new HashSet<>();
        List<String> sorted = new ArrayList<>(ids);
        sorted.sort(String::compareTo);
        for (String id : sorted) {
            if (!id.contains("/") || id.startsWith("Etc/") || id.startsWith("SystemV/")) continue;
            String canonical = TimeZone.getCanonicalID(id);
            if (canonical == null || !used.add(canonical)) continue;
            // Prefer the current IANA name over legacy CLDR spellings.
            if (canonical.equals("Asia/Calcutta") && ids.contains("Asia/Kolkata")) id = "Asia/Kolkata";
            else if (canonical.equals("Asia/Katmandu") && ids.contains("Asia/Kathmandu")) id = "Asia/Kathmandu";
            else if (canonical.equals("Europe/Kiev") && ids.contains("Europe/Kyiv")) id = "Europe/Kyiv";
            else if (ids.contains(canonical)) id = canonical;
            rows.add(new Row(id, now));
        }
        rows.subList(1, rows.size()).sort(Comparator.comparing(row -> row.title));
        return rows;
    }
}
