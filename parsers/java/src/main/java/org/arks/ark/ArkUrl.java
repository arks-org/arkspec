package org.arks.ark;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * An immutable, parsed ARK (Archival Resource Key) URL.
 *
 * <p>Implements the {@code ark-url} grammar proposed in
 * <a href="https://github.com/arks-org/arkspec/issues/6">arkspec issue 6</a>:
 *
 * <pre>
 * [nma] ark [query]
 * e.g. https://familysearch.org/ark:/61903/1:2:MMXZ-YMY/v2/p3.gx.xml?lang=en
 * </pre>
 *
 * <p>Every accessor returns {@code null} when that part is absent, so
 * {@code new ArkUrl("ark:61903/12345")} is valid and has only a NAAN and a name.
 */
public final class ArkUrl {

    private static final String NAME_CHAR = "(?:[A-Za-z0-9=~*+@_$:\\-]|%[0-9A-Fa-f]{2})";

    // "ark:" and NAAN letters are ABNF literals, hence case-insensitive.
    private static final Pattern ARK = Pattern.compile(
            "(?:(?<nma>https?://[^/?\\s]+(?:/[^/?\\s]*)*?)/)?"
            + "ark:(?<slash>/?)(?<naan>[0-9bcdfghjkmnpqrstvwxz]+)"
            + "/(?<name>" + NAME_CHAR + "+)"
            + "(?<components>(?:/" + NAME_CHAR + "+)*)"
            + "(?<variants>(?:\\." + NAME_CHAR + "+)*)",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern PCT = Pattern.compile("%[0-9A-Fa-f]{2}");
    private static final Pattern STRUCTURAL_RUN = Pattern.compile("([/.])[/.]+");
    private static final Pattern STRUCTURAL_ENDS = Pattern.compile("^[/.]+|[/.]+$");
    private static final Pattern VCHARS = Pattern.compile("[\\x21-\\x7E]*");

    private final String baseUrl;
    private final boolean isClassicArk;
    private final String naan;
    private final String name;
    private final List<String> subParts;
    private final String variant;
    private final String queryParameters;

    /**
     * Parses an ARK URL.
     *
     * @param url a full URL, or a bare ARK such as {@code ark:/61903/12345}
     * @throws IllegalArgumentException if {@code url} does not match the ARK grammar
     */
    public ArkUrl(String url) {
        Objects.requireNonNull(url, "url");

        String rest = url;
        String query = null;
        int q = url.indexOf('?');
        if (q >= 0) {
            rest = url.substring(0, q);
            query = url.substring(q + 1);
            if (!VCHARS.matcher(query).matches()) {
                throw new IllegalArgumentException("Invalid ARK query string in: " + url);
            }
            if (query.isEmpty()) {
                query = null;
            }
        }

        Matcher m = ARK.matcher(rest);
        if (!m.matches()) {
            throw new IllegalArgumentException("Not a valid ARK URL: " + url);
        }

        this.baseUrl = m.group("nma");
        this.isClassicArk = !m.group("slash").isEmpty();
        this.naan = m.group("naan");
        this.name = m.group("name");
        this.subParts = split(m.group("components"), "/");
        String v = m.group("variants");
        this.variant = v.isEmpty() ? null : v.substring(1);
        this.queryParameters = query;
    }

    /**
     * Builds an ARK URL from its parts. Only {@code naan} and {@code name} are required;
     * pass {@code null} for the rest. The result is validated by parsing it.
     *
     * @param baseUrl         e.g. {@code https://familysearch.org} (no trailing slash), or null
     * @param isClassicArk      true for {@code ark:/}, false for {@code ark:}
     * @param naan            Name Assigning Authority Number
     * @param name            shoulder + blade
     * @param subParts        component paths, e.g. {@code ["v2", "p3"]}, or null
     * @param variant         e.g. {@code gx.xml} (no leading dot), or null
     * @param queryParameters e.g. {@code lang=en} (no leading '?'), or null
     * @throws IllegalArgumentException if the parts do not form a valid ARK URL
     */
    public static ArkUrl create(String baseUrl, boolean isClassicArk, String naan, String name,
                                List<String> subParts, String variant, String queryParameters) {
        StringBuilder sb = new StringBuilder();
        if (baseUrl != null) {
            sb.append(baseUrl).append('/');
        }
        sb.append("ark:").append(isClassicArk ? "/" : "").append(naan).append('/').append(name);
        if (subParts != null) {
            for (String part : subParts) {
                sb.append('/').append(part);
            }
        }
        if (variant != null) {
            sb.append('.').append(variant);
        }
        if (queryParameters != null) {
            sb.append('?').append(queryParameters);
        }
        ArkUrl parsed = new ArkUrl(sb.toString());

        // Reject parts that were silently re-interpreted (e.g. a sub-part containing '/').
        boolean same = Objects.equals(parsed.baseUrl, baseUrl)
                && parsed.naan.equals(naan)
                && parsed.name.equals(name)
                && Objects.equals(parsed.subParts, subParts == null || subParts.isEmpty() ? null : subParts)
                && Objects.equals(parsed.variant, variant == null || variant.isEmpty() ? null : variant)
                && Objects.equals(parsed.queryParameters,
                        queryParameters == null || queryParameters.isEmpty() ? null : queryParameters);
        if (!same) {
            throw new IllegalArgumentException("Parts do not form a valid ARK URL: " + sb);
        }
        return parsed;
    }

    private static List<String> split(String s, String sep) {
        if (s.isEmpty()) {
            return null;
        }
        // s starts with the separator, so the first element is empty; skip it.
        String[] parts = s.split(Pattern.quote(sep));
        return Collections.unmodifiableList(new ArrayList<String>(Arrays.asList(parts).subList(1, parts.length)));
    }

    /** The Name Mapping Authority, e.g. {@code https://familysearch.org}; no trailing slash. Null if absent. */
    public String getBaseUrl() {
        return baseUrl;
    }

    /** True if the label is {@code ark:/} (classic form), false for {@code ark:}. */
    public boolean isClassicArk() {
        return isClassicArk;
    }

    /** The Name Assigning Authority Number, e.g. {@code 61903}. */
    public String getNaan() {
        return naan;
    }

    /** The ARK name (shoulder + blade), e.g. {@code 1:2:MMXZ-YMY}. Hyphens are preserved as given. */
    public String getName() {
        return name;
    }

    /** Unmodifiable list of component paths after the name, e.g. {@code [v2, p3]}. Null if none. */
    public List<String> getSubParts() {
        return subParts;
    }

    /** The variant without its leading dot, e.g. {@code gx.xml}. Null if none. */
    public String getVariant() {
        return variant;
    }

    /** The raw query string without the leading '?', e.g. {@code lang=en&collectionId=32322}. Null if none. */
    public String getQueryParameters() {
        return queryParameters;
    }

    /**
     * Returns the normalized ARK string used for lexical-equivalence comparison, per the
     * "Normalization and Lexical Equivalence" section of the ARK specification: the NMA and
     * query are dropped, the label becomes {@code ark:}, the NAAN is lowercased, {@code %xx}
     * escapes are uppercased, hyphens are removed and runs of structural characters
     * ({@code /} and {@code .}) are collapsed. Case elsewhere is preserved.
     *
     * <p>For example {@code https://familysearch.org/ark:/61903/1:2:MMXZ-YMY/v2?lang=en}
     * normalizes to {@code ark:61903/1:2:MMXZYMY/v2}. Parse the result for a normalized
     * {@code ArkUrl}.
     */
    public String normalize() {
        StringBuilder sb = new StringBuilder(naan.toLowerCase(Locale.ROOT)).append('/').append(name);
        if (subParts != null) {
            for (String part : subParts) {
                sb.append('/').append(part);
            }
        }
        if (variant != null) {
            sb.append('.').append(variant);
        }
        String s = sb.toString().replace("-", "");

        Matcher m = PCT.matcher(s);
        StringBuffer out = new StringBuffer();
        while (m.find()) {
            m.appendReplacement(out, m.group().toUpperCase(Locale.ROOT));
        }
        m.appendTail(out);

        // Collapse runs of '/' and '.' to the first character, then trim them from both ends.
        s = STRUCTURAL_RUN.matcher(out).replaceAll("$1");
        s = STRUCTURAL_ENDS.matcher(s).replaceAll("");
        return "ark:" + s;
    }

    /** Reassembles the URL from its parts. */
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        if (baseUrl != null) {
            sb.append(baseUrl).append('/');
        }
        sb.append("ark:").append(isClassicArk ? "/" : "").append(naan).append('/').append(name);
        if (subParts != null) {
            for (String part : subParts) {
                sb.append('/').append(part);
            }
        }
        if (variant != null) {
            sb.append('.').append(variant);
        }
        if (queryParameters != null) {
            sb.append('?').append(queryParameters);
        }
        return sb.toString();
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof ArkUrl && toString().equals(o.toString());
    }

    @Override
    public int hashCode() {
        return toString().hashCode();
    }
}
