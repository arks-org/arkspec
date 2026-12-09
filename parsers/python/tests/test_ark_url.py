import json
import os
import unittest

from ark_url import ArkUrl

VECTORS = os.path.join(os.path.dirname(__file__), "..", "..", "test-vectors", "ark-urls.json")


class ArkUrlTest(unittest.TestCase):
    def test_documented_example(self):
        ark = ArkUrl(
            "https://familysearch.org/ark:/61903/1:2:MMXZ-YMY/v2/p3.gx.xml?lang=en&collectionId=32322"
        )
        self.assertEqual("https://familysearch.org", ark.base_url)
        self.assertTrue(ark.is_classic_ark)
        self.assertEqual("61903", ark.naan)
        self.assertEqual("1:2:MMXZ-YMY", ark.name)
        self.assertEqual(("v2", "p3"), ark.sub_parts)
        self.assertEqual("gx.xml", ark.variant)
        self.assertEqual("lang=en&collectionId=32322", ark.query_parameters)

    def test_minimal_ark_has_none_for_everything_else(self):
        ark = ArkUrl("ark:61903/12345")
        self.assertIsNone(ark.base_url)
        self.assertFalse(ark.is_classic_ark)
        self.assertEqual("61903", ark.naan)
        self.assertEqual("12345", ark.name)
        self.assertIsNone(ark.sub_parts)
        self.assertIsNone(ark.variant)
        self.assertIsNone(ark.query_parameters)

    def test_shared_vectors(self):
        with open(VECTORS, encoding="utf-8") as f:
            vectors = json.load(f)
        for v in vectors["valid"]:
            with self.subTest(input=v["input"]):
                ark = ArkUrl(v["input"])
                self.assertEqual(v["baseUrl"], ark.base_url)
                self.assertEqual(v["isClassicArk"], ark.is_classic_ark)
                self.assertEqual(v["naan"], ark.naan)
                self.assertEqual(v["name"], ark.name)
                expected = tuple(v["subParts"]) if v["subParts"] is not None else None
                self.assertEqual(expected, ark.sub_parts)
                self.assertEqual(v["variant"], ark.variant)
                self.assertEqual(v["queryParameters"], ark.query_parameters)
                self.assertEqual(v["normalized"], ark.normalize())
                self.assertEqual(ark.normalize(), ArkUrl(ark.normalize()).normalize())
        for bad in vectors["invalid"]:
            with self.subTest(invalid=bad):
                with self.assertRaises(ValueError):
                    ArkUrl(bad)

    def test_create_round_trips(self):
        ark = ArkUrl.create(
            "61903", "1:2:MMXZ-YMY", base_url="https://familysearch.org",
            sub_parts=["v2", "p3"], variant="gx.xml", query_parameters="lang=en",
        )
        self.assertEqual("https://familysearch.org/ark:/61903/1:2:MMXZ-YMY/v2/p3.gx.xml?lang=en", str(ark))
        self.assertEqual(ark, ArkUrl(str(ark)))
        self.assertEqual("ark:61903/12345", str(ArkUrl.create("61903", "12345", is_classic_ark=False)))

    def test_create_rejects_parts_that_would_be_reinterpreted(self):
        with self.assertRaises(ValueError):
            ArkUrl.create("61903", "abc", sub_parts=["a/b"])
        with self.assertRaises(ValueError):
            ArkUrl.create("61903", "abc.def")
        with self.assertRaises(ValueError):
            ArkUrl.create("vowel", "abc")


if __name__ == "__main__":
    unittest.main()
