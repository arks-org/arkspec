# ARK URL parsers

Small, dependency-free libraries for parsing and building ARK URLs, implementing the
`ark-url` grammar proposed in [issue #6](https://github.com/arks-org/arkspec/issues/6). It is based on the version of the Ark spec tagged with "draft-kunze-ark-44" (as of December 8, 2026).

*If there is a discrepancy between this code and the spec, trust the spec and open a Pull Request or file an issue.*

Each language directory is self-contained and uses that language's standard layout.

| Language   | Directory      | Build / test                                              | Requires   |
|------------|----------------|-----------------------------------------------------------|------------|
| Java       | `java/`        | `mvn test`                                                | Java 8+    |
| Python     | `python/`      | `PYTHONPATH=src python -m unittest discover -s tests`     | Python 3.8+|
| JavaScript | `javascript/`  | `npm test`                                                | Node 16+   |

All three expose the same information for
`https://familysearch.org/ark:/61903/1:2:MMXZ-YMY/v2/p3.gx.xml?lang=en&collectionId=32322`:

| Part            | Java               | Python             | JavaScript         | Value                          |
|-----------------|--------------------|--------------------|--------------------|--------------------------------|
| NMA / base URL  | `getBaseUrl()`     | `base_url`         | `baseUrl`          | `https://familysearch.org`     |
| classic form?   | `isClassicArk()`   | `is_classic_ark`   | `isClassicArk`     | `true` (`ark:/` vs `ark:`)     |
| NAAN            | `getNaan()`        | `naan`             | `naan`             | `61903`                        |
| name            | `getName()`        | `name`             | `name`             | `1:2:MMXZ-YMY`                 |
| sub-parts       | `getSubParts()`    | `sub_parts`        | `subParts`         | `v2`, `p3`                     |
| variant         | `getVariant()`     | `variant`          | `variant`          | `gx.xml`                       |
| query           | `getQueryParameters()` | `query_parameters` | `queryParameters` | `lang=en&collectionId=32322` |

`normalize()` returns the spec's normalized ARK string for equivalence comparison (see below); parse
it if you want a normalized object.

Absent parts are `null`/`None` (so `ark:61903/12345` is valid). Invalid input throws
(`IllegalArgumentException`, `ValueError`, `SyntaxError`). Each library can also build a URL from
its parts (`ArkUrl.create(...)`) and reassemble it with `toString()`/`str()`.

## Behavior notes

* Parsing is strict to the grammar below; the query string may contain any `VCHAR`.
* ABNF literals are case-insensitive, so `ARK:/...` and `HTTPS://` are accepted. Values are returned as written.
* Getters return values as written. `normalize()` implements the draft's "Normalization and Lexical
  Equivalence" steps: it drops the NMA and query, writes the label as `ark:`, lowercases the NAAN,
  uppercases `%xx`, removes hyphens and collapses `//`, `./` etc. Other case is preserved. Example:
  `https://familysearch.org/ark:/61903/1:2:MMXZ-YMY/v2?lang=en` → `ark:61903/1:2:MMXZYMY/v2`.
  Inflection removal (step 7) is resolver-specific and not done; non-ASCII hyphen-like characters
  are rejected by the parser rather than normalized.
* The base URL has no trailing slash and the variant no leading dot.
* Anything before `ark:` must be an `http(s)://` URL; bare hosts and relative paths (`/ark:/...`) are rejected.

## Grammar

```
ark-url        = [nma] ark [query]
nma            = ("https://" / "http://") host *("/" segment) "/"
                 ; host, segment: as defined in RFC 3986
query          = "?" *VCHAR                 ; includes "?info"; not part of the ARK

ark            = ark-label naan "/" name [qualifiers]
ark-label      = "ark:" ["/"]               ; "ark:/" is the classic form
naan           = 1*betanumeric              ; all assigned NAANs are 5 digits
betanumeric    = DIGIT / "b" / "c" / "d" / "f" / "g" / "h" / "j" / "k" / "m"
               / "n" / "p" / "q" / "r" / "s" / "t" / "v" / "w" / "x" / "z"

name           = 1*name-char                ; shoulder + blade, no delimiter between them
qualifiers     = 1*component-path *variant-path / 1*variant-path
component-path = "/" 1*name-char
variant-path   = "." 1*name-char

name-char      = ALPHA / DIGIT
               / "=" / "~" / "*" / "+" / "@" / "_" / "$" / ":"
               / "-"                        ; insignificant; removed in normalization
               / pct-encoded
pct-encoded    = "%" HEXDIG HEXDIG          ; uppercase hex in normalized form
```

One deliberate relaxation: the grammar's `host` is RFC 3986's, and the parsers also accept an
optional `:port` after it, as is common in practice.

## Tests

`test-vectors/ark-urls.json` holds the valid and invalid inputs (with every expected getter value)
that all three test suites run, so the implementations stay in agreement. Add new cases there.

## License

Contributions here fall under the IETF contribution rules in the top-level `CONTRIBUTING.md`
(code components: Revised BSD license).
