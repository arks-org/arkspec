"""An immutable, parsed ARK URL.

Implements the ``ark-url`` grammar proposed in
https://github.com/arks-org/arkspec/issues/6 ::

    [nma] ark [query]
    e.g. https://familysearch.org/ark:/61903/1:2:MMXZ-YMY/v2/p3.gx.xml?lang=en

Every accessor returns ``None`` when that part is absent, so ``ArkUrl("ark:61903/12345")``
is valid and has only a NAAN and a name.
"""

import re
from typing import Optional, Sequence, Tuple

_NAME_CHAR = r"(?:[A-Za-z0-9=~*+@_$:\-]|%[0-9A-Fa-f]{2})"

# "ark:" and NAAN letters are ABNF literals, hence case-insensitive.
_ARK = re.compile(
    r"(?:(?P<nma>https?://[^/?\s]+(?:/[^/?\s]*)*?)/)?"
    r"ark:(?P<slash>/?)(?P<naan>[0-9bcdfghjkmnpqrstvwxz]+)"
    r"/(?P<name>" + _NAME_CHAR + r"+)"
    r"(?P<components>(?:/" + _NAME_CHAR + r"+)*)"
    r"(?P<variants>(?:\." + _NAME_CHAR + r"+)*)",
    re.IGNORECASE,
)
_PCT = re.compile(r"%[0-9A-Fa-f]{2}")
_STRUCTURAL_RUN = re.compile(r"([/.])[/.]+")
_STRUCTURAL_ENDS = re.compile(r"^[/.]+|[/.]+$")
_VCHARS = re.compile(r"[\x21-\x7E]*")


class ArkUrl:
    """A parsed ARK URL. Raises ``ValueError`` if the string is not a valid ARK URL."""

    __slots__ = (
        "_base_url", "_is_classic_ark", "_naan", "_name",
        "_sub_parts", "_variant", "_query_parameters",
    )

    def __init__(self, url: str) -> None:
        if not isinstance(url, str):
            raise TypeError("url must be a str")

        rest, query = url, None
        if "?" in url:
            rest, query = url.split("?", 1)
            if not _VCHARS.fullmatch(query):
                raise ValueError("Invalid ARK query string in: %r" % url)
            query = query or None

        m = _ARK.fullmatch(rest)
        if not m:
            raise ValueError("Not a valid ARK URL: %r" % url)

        components = m.group("components")
        variants = m.group("variants")
        self._base_url = m.group("nma")
        self._is_classic_ark = bool(m.group("slash"))
        self._naan = m.group("naan")
        self._name = m.group("name")
        self._sub_parts = tuple(components.split("/")[1:]) if components else None
        self._variant = variants[1:] if variants else None
        self._query_parameters = query

    @classmethod
    def create(
        cls,
        naan: str,
        name: str,
        *,
        base_url: Optional[str] = None,
        is_classic_ark: bool = True,
        sub_parts: Optional[Sequence[str]] = None,
        variant: Optional[str] = None,
        query_parameters: Optional[str] = None,
    ) -> "ArkUrl":
        """Build an ARK URL from its parts; the result is validated by parsing it.

        ``base_url`` has no trailing slash, ``variant`` no leading dot and
        ``query_parameters`` no leading ``?``.
        """
        s = (base_url + "/" if base_url else "") + "ark:" + ("/" if is_classic_ark else "")
        s += naan + "/" + name
        s += "".join("/" + p for p in (sub_parts or ()))
        if variant:
            s += "." + variant
        if query_parameters:
            s += "?" + query_parameters
        parsed = cls(s)

        # Reject parts that were silently re-interpreted (e.g. a sub-part containing '/').
        if (
            parsed.base_url != (base_url or None)
            or parsed.naan != naan
            or parsed.name != name
            or parsed.sub_parts != (tuple(sub_parts) if sub_parts else None)
            or parsed.variant != (variant or None)
            or parsed.query_parameters != (query_parameters or None)
        ):
            raise ValueError("Parts do not form a valid ARK URL: %r" % s)
        return parsed

    @property
    def base_url(self) -> Optional[str]:
        """The Name Mapping Authority, e.g. ``https://familysearch.org`` (no trailing slash)."""
        return self._base_url

    @property
    def is_classic_ark(self) -> bool:
        """True if the label is ``ark:/`` (classic form), False for ``ark:``."""
        return self._is_classic_ark

    @property
    def naan(self) -> str:
        """The Name Assigning Authority Number, e.g. ``61903``."""
        return self._naan

    @property
    def name(self) -> str:
        """The ARK name (shoulder + blade), e.g. ``1:2:MMXZ-YMY``. Hyphens are kept as given."""
        return self._name

    @property
    def sub_parts(self) -> Optional[Tuple[str, ...]]:
        """Component paths after the name, e.g. ``('v2', 'p3')``."""
        return self._sub_parts

    @property
    def variant(self) -> Optional[str]:
        """The variant without its leading dot, e.g. ``gx.xml``."""
        return self._variant

    @property
    def query_parameters(self) -> Optional[str]:
        """The raw query string without the leading ``?``, e.g. ``lang=en&collectionId=32322``."""
        return self._query_parameters

    def normalize(self) -> str:
        """Return the normalized ARK string used for lexical-equivalence comparison.

        Per the "Normalization and Lexical Equivalence" section of the ARK specification: the
        NMA and query are dropped, the label becomes ``ark:``, the NAAN is lowercased, ``%xx``
        escapes are uppercased, hyphens are removed and runs of structural characters
        (``/`` and ``.``) are collapsed. Case elsewhere is preserved.

        >>> ArkUrl("https://familysearch.org/ark:/61903/1:2:MMXZ-YMY/v2?lang=en").normalize()
        'ark:61903/1:2:MMXZYMY/v2'

        Parse the result for a normalized ``ArkUrl``.
        """
        s = self._naan.lower() + "/" + self._name
        s += "".join("/" + p for p in (self._sub_parts or ()))
        if self._variant:
            s += "." + self._variant
        s = s.replace("-", "")
        s = _PCT.sub(lambda m: m.group().upper(), s)
        # Collapse runs of '/' and '.' to the first character, then trim them from both ends.
        s = _STRUCTURAL_RUN.sub(r"\1", s)
        return "ark:" + _STRUCTURAL_ENDS.sub("", s)

    def __str__(self) -> str:
        s = (self._base_url + "/" if self._base_url else "")
        s += "ark:" + ("/" if self._is_classic_ark else "") + self._naan + "/" + self._name
        s += "".join("/" + p for p in (self._sub_parts or ()))
        if self._variant:
            s += "." + self._variant
        if self._query_parameters:
            s += "?" + self._query_parameters
        return s

    def __repr__(self) -> str:
        return "ArkUrl(%r)" % str(self)

    def __eq__(self, other: object) -> bool:
        return isinstance(other, ArkUrl) and str(self) == str(other)

    def __hash__(self) -> int:
        return hash(str(self))
