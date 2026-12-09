/**
 * An immutable, parsed ARK (Archival Resource Key) URL.
 *
 * Implements the `ark-url` grammar proposed in
 * https://github.com/arks-org/arkspec/issues/6 :
 *
 *     [nma] ark [query]
 *     e.g. https://familysearch.org/ark:/61903/1:2:MMXZ-YMY/v2/p3.gx.xml?lang=en
 *
 * Every accessor returns `null` when that part is absent, so `new ArkUrl('ark:61903/12345')`
 * is valid and has only a NAAN and a name.
 */

const NAME_CHAR = '(?:[A-Za-z0-9=~*+@_$:\\-]|%[0-9A-Fa-f]{2})';

// "ark:" and NAAN letters are ABNF literals, hence case-insensitive.
const ARK = new RegExp(
  '^(?:(?<nma>https?://[^/?\\s]+(?:/[^/?\\s]*)*?)/)?' +
    'ark:(?<slash>/?)(?<naan>[0-9bcdfghjkmnpqrstvwxz]+)' +
    `/(?<name>${NAME_CHAR}+)` +
    `(?<components>(?:/${NAME_CHAR}+)*)` +
    `(?<variants>(?:\\.${NAME_CHAR}+)*)$`,
  'i',
);
const VCHARS = /^[\x21-\x7E]*$/;

export class ArkUrl {
  #baseUrl;
  #isClassicArk;
  #naan;
  #name;
  #subParts;
  #variant;
  #queryParameters;

  /**
   * @param {string} url a full URL, or a bare ARK such as `ark:/61903/12345`
   * @throws {SyntaxError} if `url` does not match the ARK grammar
   */
  constructor(url) {
    if (typeof url !== 'string') {
      throw new TypeError('url must be a string');
    }

    let rest = url;
    let query = null;
    const q = url.indexOf('?');
    if (q >= 0) {
      rest = url.slice(0, q);
      query = url.slice(q + 1);
      if (!VCHARS.test(query)) {
        throw new SyntaxError(`Invalid ARK query string in: ${JSON.stringify(url)}`);
      }
      if (query === '') query = null;
    }

    const m = ARK.exec(rest);
    if (!m) {
      throw new SyntaxError(`Not a valid ARK URL: ${JSON.stringify(url)}`);
    }
    const { nma, slash, naan, name, components, variants } = m.groups;

    this.#baseUrl = nma ?? null;
    this.#isClassicArk = slash !== '';
    this.#naan = naan;
    this.#name = name;
    this.#subParts = components ? Object.freeze(components.split('/').slice(1)) : null;
    this.#variant = variants ? variants.slice(1) : null;
    this.#queryParameters = query;
  }

  /**
   * Build an ARK URL from its parts; the result is validated by parsing it.
   * `baseUrl` has no trailing slash, `variant` no leading dot, `queryParameters` no leading '?'.
   *
   * @param {{naan: string, name: string, baseUrl?: string|null, isClassicArk?: boolean,
   *          subParts?: string[]|null, variant?: string|null, queryParameters?: string|null}} parts
   * @returns {ArkUrl}
   */
  static create({
    naan,
    name,
    baseUrl = null,
    isClassicArk = true,
    subParts = null,
    variant = null,
    queryParameters = null,
  }) {
    let s = (baseUrl ? `${baseUrl}/` : '') + 'ark:' + (isClassicArk ? '/' : '') + `${naan}/${name}`;
    for (const p of subParts ?? []) s += `/${p}`;
    if (variant) s += `.${variant}`;
    if (queryParameters) s += `?${queryParameters}`;
    const parsed = new ArkUrl(s);

    // Reject parts that were silently re-interpreted (e.g. a sub-part containing '/').
    const sameParts =
      (parsed.subParts?.join('/') ?? null) === (subParts?.length ? subParts.join('/') : null) &&
      (parsed.subParts?.length ?? 0) === (subParts?.length ?? 0);
    if (
      parsed.baseUrl !== (baseUrl || null) ||
      parsed.naan !== naan ||
      parsed.name !== name ||
      !sameParts ||
      parsed.variant !== (variant || null) ||
      parsed.queryParameters !== (queryParameters || null)
    ) {
      throw new SyntaxError(`Parts do not form a valid ARK URL: ${JSON.stringify(s)}`);
    }
    return parsed;
  }

  /** The Name Mapping Authority, e.g. `https://familysearch.org` (no trailing slash), or null. */
  get baseUrl() {
    return this.#baseUrl;
  }

  /** True if the label is `ark:/` (classic form), false for `ark:`. */
  get isClassicArk() {
    return this.#isClassicArk;
  }

  /** The Name Assigning Authority Number, e.g. `61903`. */
  get naan() {
    return this.#naan;
  }

  /** The ARK name (shoulder + blade), e.g. `1:2:MMXZ-YMY`. Hyphens are kept as given. */
  get name() {
    return this.#name;
  }

  /** Frozen array of component paths after the name, e.g. `['v2', 'p3']`, or null. */
  get subParts() {
    return this.#subParts;
  }

  /** The variant without its leading dot, e.g. `gx.xml`, or null. */
  get variant() {
    return this.#variant;
  }

  /** The raw query string without the leading '?', e.g. `lang=en&collectionId=32322`, or null. */
  get queryParameters() {
    return this.#queryParameters;
  }

  /**
   * Returns the normalized ARK string used for lexical-equivalence comparison, per the
   * "Normalization and Lexical Equivalence" section of the ARK specification: the NMA and
   * query are dropped, the label becomes `ark:`, the NAAN is lowercased, `%xx` escapes are
   * uppercased, hyphens are removed and runs of structural characters (`/` and `.`) are
   * collapsed. Case elsewhere is preserved.
   *
   * For example `https://familysearch.org/ark:/61903/1:2:MMXZ-YMY/v2?lang=en` normalizes to
   * `ark:61903/1:2:MMXZYMY/v2`. Parse the result for a normalized `ArkUrl`.
   *
   * @returns {string}
   */
  normalize() {
    let s = `${this.#naan.toLowerCase()}/${this.#name}`;
    for (const p of this.#subParts ?? []) s += `/${p}`;
    if (this.#variant) s += `.${this.#variant}`;
    s = s
      .replaceAll('-', '')
      .replace(/%[0-9A-Fa-f]{2}/g, (m) => m.toUpperCase())
      // Collapse runs of '/' and '.' to the first character, then trim them from both ends.
      .replace(/([/.])[/.]+/g, '$1')
      .replace(/^[/.]+|[/.]+$/g, '');
    return `ark:${s}`;
  }

  /** Reassembles the URL from its parts. */
  toString() {
    let s = (this.#baseUrl ? `${this.#baseUrl}/` : '');
    s += 'ark:' + (this.#isClassicArk ? '/' : '') + `${this.#naan}/${this.#name}`;
    for (const p of this.#subParts ?? []) s += `/${p}`;
    if (this.#variant) s += `.${this.#variant}`;
    if (this.#queryParameters) s += `?${this.#queryParameters}`;
    return s;
  }

  toJSON() {
    return this.toString();
  }
}
