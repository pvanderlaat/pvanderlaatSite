package com.Telemetry;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Validates a beacon body from track.ts. The body is one JSON object or an array of them:
 *
 *   {"type":"web.pageview","path":"/projects","referrer":"https://news.ycombinator.com/item?id=1",
 *    "sw":1440,"utm_source":"newsletter","t":1765720000000}
 *   {"type":"web.event","path":"/resume","name":"resume_download","props":{"format":"pdf"}}
 *   {"type":"web.interaction","path":"/projects","items":[
 *     {"kind":"impression","name":"project-card","id":"9","parents":["projects-grid"],"ms":2300,"t":1765720000000},
 *     {"kind":"click","name":"project-open-button","id":"9","parents":["projects-grid","project-card"],"t":1765720004000}]}
 *
 * "t" is when the event happened, in epoch ms by the browser's clock (page views and interaction
 * items). The parser only reads it; IngestController decides whether to trust it.
 *
 * Unknown fields are dropped. A body that isn't JSON, an unknown type or a bad custom event
 * name rejects the whole request as bad_beacon. An interaction item with a bad element name
 * (not ^[a-z0-9-]{1,48}$), an id over 32 characters, a bad parent name or an unknown kind is
 * dropped on its own and reported in Parsed.dropped, so the rest of the batch still counts.
 */
public final class BeaconParser {
    public static final int MAX_EVENTS_PER_REQUEST = 50;
    /** Custom event names: the data-log name rule, plus underscores (resume_download, outbound_link). */
    static final Pattern EVENT_NAME = Pattern.compile("^[a-z0-9_-]{1,48}$");
    static final Pattern PROP_KEY = Pattern.compile("^[A-Za-z0-9_]{1,32}$");
    static final int MAX_PROPS = 10;
    static final int MAX_PROP_VALUE = 64;
    static final int MAX_REFERRER = 512;
    static final int MAX_UTM = 64;
    /** data-log element names. */
    static final Pattern ELEMENT_NAME = Pattern.compile("^[a-z0-9-]{1,48}$");
    static final int MAX_ITEM_ID = 32;
    static final int MAX_PARENTS = 10;
    /** Visible time is capped at 10 minutes. */
    static final long MAX_VISIBLE_MS = 600_000;

    private static final ObjectMapper MAPPER = new ObjectMapper();

    public static class BadBeaconException extends Exception {
        public BadBeaconException(String reason) { super(reason); }
    }

    /** A validated beacon event, before server enrichment. Fields not used by its type are null. */
    public record Beacon(String type, String path, String referrer, String referrerDomain,
                         String utmSource, String screenBucket, String name, String propertiesJson,
                         String kind, String itemId, String parents, Long visibleMs, Long clientTs) {

        static Beacon pageview(String path, String referrer, String domain, String utm, String bucket, Long clientTs) {
            return new Beacon(TelemetryEvent.PAGEVIEW, path, referrer, domain, utm, bucket, null, null, null, null, null, null, clientTs);
        }

        static Beacon customEvent(String path, String name, String propertiesJson) {
            return new Beacon(TelemetryEvent.CUSTOM_EVENT, path, null, null, null, null, name, propertiesJson, null, null, null, null, null);
        }

        static Beacon interaction(String path, String kind, String name, String itemId, String parents, Long visibleMs, Long clientTs) {
            return new Beacon(TelemetryEvent.INTERACTION, path, null, null, null, null, name, null, kind, itemId, parents, visibleMs, clientTs);
        }
    }

    /** The accepted events, and the reason for each interaction item that was dropped. */
    public record Parsed(List<Beacon> beacons, List<String> dropped) { }

    private BeaconParser() { }

    /**
     * @param body     the raw request body
     * @param siteHost the request's host (no port), used to drop the site's own referrers
     */
    public static Parsed parse(String body, String siteHost) throws BadBeaconException {
        JsonNode root;
        try {
            root = MAPPER.readTree(body);
        } catch (JsonProcessingException e) {
            throw new BadBeaconException("invalid_json");
        }
        if (root == null) throw new BadBeaconException("empty");
        List<JsonNode> items = new ArrayList<>();
        if (root.isArray()) root.forEach(items::add);
        else items.add(root);
        if (items.isEmpty()) throw new BadBeaconException("empty");
        if (items.size() > MAX_EVENTS_PER_REQUEST) throw new BadBeaconException("too_many_events");

        List<Beacon> out = new ArrayList<>();
        List<String> dropped = new ArrayList<>();
        for (JsonNode item : items) {
            if (!item.isObject()) throw new BadBeaconException("not_an_object");
            if (TelemetryEvent.INTERACTION.equals(text(item, "type"))) parseInteractions(item, out, dropped);
            else out.add(parseOne(item, siteHost));
            if (out.size() + dropped.size() > MAX_EVENTS_PER_REQUEST) throw new BadBeaconException("too_many_events");
        }
        return new Parsed(out, dropped);
    }

    /** One web.interaction message: a shared path and a batch of items. */
    private static void parseInteractions(JsonNode n, List<Beacon> out, List<String> dropped) throws BadBeaconException {
        String path = Routes.normalize(text(n, "path"));
        JsonNode items = n.get("items");
        if (items == null || !items.isArray() || items.isEmpty()) throw new BadBeaconException("empty");
        for (JsonNode item : items) {
            String reason = interactionProblem(item);
            if (reason != null) {
                dropped.add(reason);
                continue;
            }
            String kind = text(item, "kind");
            String id = text(item, "id");
            if (id != null && id.isEmpty()) id = null;
            List<String> parents = new ArrayList<>();
            JsonNode p = item.get("parents");
            if (p != null) p.forEach(x -> parents.add(x.asText()));
            Long ms = null;
            JsonNode msNode = item.get("ms");
            if ("impression".equals(kind) && msNode != null && msNode.isNumber()) {
                ms = Math.max(0, Math.min(MAX_VISIBLE_MS, msNode.asLong()));
            }
            out.add(Beacon.interaction(path, kind, text(item, "name"), id,
                parents.isEmpty() ? null : String.join(" > ", parents), ms, clientTime(item)));
        }
    }

    /** Why an interaction item must be dropped, or null if it is valid. */
    private static String interactionProblem(JsonNode item) {
        if (!item.isObject()) return "not_an_object";
        String kind = text(item, "kind");
        if (!"impression".equals(kind) && !"click".equals(kind)) return "bad_kind";
        String name = text(item, "name");
        if (name == null || !ELEMENT_NAME.matcher(name).matches()) return "bad_name";
        JsonNode id = item.get("id");
        if (id != null && !id.isNull()) {
            if (!id.isTextual() || id.asText().length() > MAX_ITEM_ID || id.asText().chars().anyMatch(Character::isISOControl)) {
                return "bad_id";
            }
        }
        JsonNode parents = item.get("parents");
        if (parents != null && !parents.isNull()) {
            if (!parents.isArray() || parents.size() > MAX_PARENTS) return "bad_parents";
            for (JsonNode parent : parents) {
                if (!parent.isTextual() || !ELEMENT_NAME.matcher(parent.asText()).matches()) return "bad_parents";
            }
        }
        return null;
    }

    private static Beacon parseOne(JsonNode n, String siteHost) throws BadBeaconException {
        String type = text(n, "type");
        String path = Routes.normalize(text(n, "path"));
        if (TelemetryEvent.PAGEVIEW.equals(type)) {
            String referrer = cleanReferrer(text(n, "referrer"));
            String domain = referrerDomain(referrer);
            if (domain != null && siteHost != null && domain.equalsIgnoreCase(stripWww(siteHost))) {
                referrer = null; // internal navigation, not a referrer
                domain = null;
            }
            String utm = text(n, "utm_source");
            if (utm != null) {
                utm = utm.trim().toLowerCase(Locale.ROOT);
                if (utm.isEmpty()) utm = null;
                else if (utm.length() > MAX_UTM) utm = utm.substring(0, MAX_UTM);
            }
            JsonNode sw = n.get("sw");
            String bucket = sw != null && sw.isNumber() ? screenBucket(sw.asInt()) : null;
            return Beacon.pageview(path, referrer, domain, utm, bucket, clientTime(n));
        }
        if (TelemetryEvent.CUSTOM_EVENT.equals(type)) {
            String name = text(n, "name");
            if (name == null || !EVENT_NAME.matcher(name).matches()) throw new BadBeaconException("bad_name");
            return Beacon.customEvent(path, name, props(n.get("props")));
        }
        throw new BadBeaconException("unknown_type");
    }

    /** The client's event time "t" if it is a whole number, else null. */
    private static Long clientTime(JsonNode n) {
        JsonNode t = n.get("t");
        return t != null && t.isIntegralNumber() && t.canConvertToLong() ? t.asLong() : null;
    }

    private static String text(JsonNode n, String field) {
        JsonNode v = n.get(field);
        return v != null && v.isTextual() ? v.asText() : null;
    }

    /** Keeps up to 10 entries with simple keys and string, number or boolean values. */
    private static String props(JsonNode p) {
        if (p == null || !p.isObject()) return null;
        ObjectNode kept = MAPPER.createObjectNode();
        Iterator<Map.Entry<String, JsonNode>> it = p.fields();
        while (it.hasNext() && kept.size() < MAX_PROPS) {
            Map.Entry<String, JsonNode> e = it.next();
            if (!PROP_KEY.matcher(e.getKey()).matches()) continue;
            JsonNode v = e.getValue();
            if (v.isTextual()) {
                String s = v.asText();
                kept.put(e.getKey(), s.length() > MAX_PROP_VALUE ? s.substring(0, MAX_PROP_VALUE) : s);
            } else if (v.isNumber() || v.isBoolean()) {
                kept.set(e.getKey(), v);
            }
        }
        return kept.isEmpty() ? null : kept.toString();
    }

    /** The referrer URL without its query string or fragment; null unless it's http(s). */
    static String cleanReferrer(String raw) {
        if (raw == null || raw.isBlank() || raw.length() > MAX_REFERRER * 4) return null;
        try {
            URI u = new URI(raw.trim());
            String scheme = u.getScheme();
            if (scheme == null || u.getHost() == null) return null;
            scheme = scheme.toLowerCase(Locale.ROOT);
            if (!scheme.equals("http") && !scheme.equals("https")) return null;
            String path = u.getRawPath() == null ? "" : u.getRawPath();
            String port = u.getPort() >= 0 ? ":" + u.getPort() : "";
            String clean = scheme + "://" + u.getHost().toLowerCase(Locale.ROOT) + port + path;
            return clean.length() > MAX_REFERRER ? clean.substring(0, MAX_REFERRER) : clean;
        } catch (URISyntaxException e) {
            return null;
        }
    }

    static String referrerDomain(String cleanReferrer) {
        if (cleanReferrer == null) return null;
        try {
            return stripWww(new URI(cleanReferrer).getHost());
        } catch (URISyntaxException e) {
            return null;
        }
    }

    private static String stripWww(String host) {
        if (host == null) return null;
        String h = host.toLowerCase(Locale.ROOT);
        return h.startsWith("www.") ? h.substring(4) : h;
    }

    /** Screen-width buckets (CSS breakpoints). */
    static String screenBucket(int width) {
        if (width <= 0 || width > 20_000) return null;
        if (width < 576) return "<576";
        if (width < 768) return "576-767";
        if (width < 992) return "768-991";
        if (width < 1200) return "992-1199";
        if (width < 1600) return "1200-1599";
        return "1600+";
    }
}
