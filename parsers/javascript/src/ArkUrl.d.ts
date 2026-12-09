export interface ArkParts {
  naan: string;
  name: string;
  baseUrl?: string | null;
  isClassicArk?: boolean;
  subParts?: readonly string[] | null;
  variant?: string | null;
  queryParameters?: string | null;
}

export class ArkUrl {
  /** @throws {SyntaxError} if `url` is not a valid ARK URL */
  constructor(url: string);
  /** @throws {SyntaxError} if the parts do not form a valid ARK URL */
  static create(parts: ArkParts): ArkUrl;

  /** Name Mapping Authority, e.g. `https://familysearch.org` (no trailing slash). */
  readonly baseUrl: string | null;
  /** True for `ark:/`, false for `ark:`. */
  readonly isClassicArk: boolean;
  readonly naan: string;
  readonly name: string;
  readonly subParts: readonly string[] | null;
  /** Without the leading dot, e.g. `gx.xml`. */
  readonly variant: string | null;
  /** Raw query string without the leading '?'. */
  readonly queryParameters: string | null;

  /**
   * Normalized ARK string for lexical-equivalence comparison (no NMA or query, `ark:` label,
   * lowercase NAAN, uppercase %xx, hyphens removed). Parse the result for an `ArkUrl`.
   */
  normalize(): string;
  toString(): string;
  toJSON(): string;
}
