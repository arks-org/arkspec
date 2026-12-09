package org.arks.ark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class ArkUrlTest {

    @Test
    void documentedExample() {
        ArkUrl ark = new ArkUrl(
                "https://familysearch.org/ark:/61903/1:2:MMXZ-YMY/v2/p3.gx.xml?lang=en&collectionId=32322");
        assertEquals("https://familysearch.org", ark.getBaseUrl());
        assertTrue(ark.isClassicArk());
        assertEquals("61903", ark.getNaan());
        assertEquals("1:2:MMXZ-YMY", ark.getName());
        assertEquals(Arrays.asList("v2", "p3"), ark.getSubParts());
        assertEquals("gx.xml", ark.getVariant());
        assertEquals("lang=en&collectionId=32322", ark.getQueryParameters());
    }

    @Test
    void minimalArkHasNullsForEverythingElse() {
        ArkUrl ark = new ArkUrl("ark:61903/12345");
        assertNull(ark.getBaseUrl());
        assertFalse(ark.isClassicArk());
        assertEquals("61903", ark.getNaan());
        assertEquals("12345", ark.getName());
        assertNull(ark.getSubParts());
        assertNull(ark.getVariant());
        assertNull(ark.getQueryParameters());
    }

    @Test
    void sharedVectors() throws IOException {
        String json = new String(
                Files.readAllBytes(Paths.get(System.getProperty("test.vectors"))), StandardCharsets.UTF_8);
        int valid = json.indexOf("\"valid\"");
        int invalid = json.indexOf("\"invalid\"");

        // Tiny purpose-built reader so the library and tests need no JSON dependency.
        Matcher objects = Pattern.compile("\\{[^{}]*\\}").matcher(json.substring(valid, invalid));
        int count = 0;
        while (objects.find()) {
            String o = objects.group();
            ArkUrl ark = new ArkUrl(str(o, "input"));
            assertEquals(str(o, "baseUrl"), ark.getBaseUrl(), o);
            assertEquals(Boolean.parseBoolean(raw(o, "isClassicArk")), ark.isClassicArk(), o);
            assertEquals(str(o, "naan"), ark.getNaan(), o);
            assertEquals(str(o, "name"), ark.getName(), o);
            assertEquals(list(o, "subParts"), ark.getSubParts(), o);
            assertEquals(str(o, "variant"), ark.getVariant(), o);
            assertEquals(str(o, "queryParameters"), ark.getQueryParameters(), o);
            assertEquals(str(o, "normalized"), ark.normalize(), o);
            assertEquals(ark.normalize(), new ArkUrl(ark.normalize()).normalize(), "idempotent: " + o);
            count++;
        }
        assertTrue(count > 0);

        Matcher strings = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(json.substring(invalid + 9));
        int bad = 0;
        while (strings.find()) {
            String input = unescape(strings.group(1));
            assertThrows(IllegalArgumentException.class, () -> new ArkUrl(input), "should reject: " + input);
            bad++;
        }
        assertTrue(bad > 0);
    }

    @Test
    void createRoundTrips() {
        ArkUrl ark = ArkUrl.create("https://familysearch.org", true, "61903", "1:2:MMXZ-YMY",
                Arrays.asList("v2", "p3"), "gx.xml", "lang=en");
        assertEquals("https://familysearch.org/ark:/61903/1:2:MMXZ-YMY/v2/p3.gx.xml?lang=en", ark.toString());
        assertEquals(ark, new ArkUrl(ark.toString()));
        assertEquals("ark:61903/12345", ArkUrl.create(null, false, "61903", "12345", null, null, null).toString());
    }

    @Test
    void createRejectsPartsThatWouldBeReinterpreted() {
        assertThrows(IllegalArgumentException.class,
                () -> ArkUrl.create(null, true, "61903", "abc", Arrays.asList("a/b"), null, null));
        assertThrows(IllegalArgumentException.class,
                () -> ArkUrl.create(null, true, "61903", "abc.def", null, null, null));
        assertThrows(IllegalArgumentException.class,
                () -> ArkUrl.create(null, true, "vowel", "abc", null, null, null));
    }

    // ---- minimal readers for the flat vector objects ----

    private static String raw(String obj, String key) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*(null|true|false|\"(?:[^\"\\\\]|\\\\.)*\"|\\[[^\\]]*\\])")
                .matcher(obj);
        if (!m.find()) {
            throw new IllegalStateException("missing " + key + " in " + obj);
        }
        return m.group(1);
    }

    private static String str(String obj, String key) {
        String r = raw(obj, key);
        return r.equals("null") ? null : unescape(r.substring(1, r.length() - 1));
    }

    private static List<String> list(String obj, String key) {
        String r = raw(obj, key);
        if (r.equals("null")) {
            return null;
        }
        Matcher m = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(r);
        List<String> out = new java.util.ArrayList<String>();
        while (m.find()) {
            out.add(unescape(m.group(1)));
        }
        return out;
    }

    private static String unescape(String s) {
        return s.replace("\\n", "\n").replace("\\\"", "\"").replace("\\\\", "\\");
    }
}
