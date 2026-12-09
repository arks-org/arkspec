import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';
import { ArkUrl } from '../src/ArkUrl.js';

const vectors = JSON.parse(
  readFileSync(new URL('../../test-vectors/ark-urls.json', import.meta.url), 'utf8'),
);

test('documented example', () => {
  const ark = new ArkUrl(
    'https://familysearch.org/ark:/61903/1:2:MMXZ-YMY/v2/p3.gx.xml?lang=en&collectionId=32322',
  );
  assert.equal(ark.baseUrl, 'https://familysearch.org');
  assert.equal(ark.isClassicArk, true);
  assert.equal(ark.naan, '61903');
  assert.equal(ark.name, '1:2:MMXZ-YMY');
  assert.deepEqual(ark.subParts, ['v2', 'p3']);
  assert.equal(ark.variant, 'gx.xml');
  assert.equal(ark.queryParameters, 'lang=en&collectionId=32322');
});

test('minimal ark has null for everything else', () => {
  const ark = new ArkUrl('ark:61903/12345');
  assert.equal(ark.baseUrl, null);
  assert.equal(ark.isClassicArk, false);
  assert.equal(ark.naan, '61903');
  assert.equal(ark.name, '12345');
  assert.equal(ark.subParts, null);
  assert.equal(ark.variant, null);
  assert.equal(ark.queryParameters, null);
});

test('shared valid vectors', () => {
  for (const v of vectors.valid) {
    const ark = new ArkUrl(v.input);
    assert.equal(ark.baseUrl, v.baseUrl, v.input);
    assert.equal(ark.isClassicArk, v.isClassicArk, v.input);
    assert.equal(ark.naan, v.naan, v.input);
    assert.equal(ark.name, v.name, v.input);
    assert.deepEqual(ark.subParts, v.subParts, v.input);
    assert.equal(ark.variant, v.variant, v.input);
    assert.equal(ark.queryParameters, v.queryParameters, v.input);
    assert.equal(ark.normalize(), v.normalized, v.input);
    assert.equal(new ArkUrl(ark.normalize()).normalize(), ark.normalize(), `idempotent: ${v.input}`);
  }
});

test('shared invalid vectors', () => {
  for (const bad of vectors.invalid) {
    assert.throws(() => new ArkUrl(bad), SyntaxError, `should reject: ${JSON.stringify(bad)}`);
  }
});

test('create round-trips', () => {
  const ark = ArkUrl.create({
    naan: '61903',
    name: '1:2:MMXZ-YMY',
    baseUrl: 'https://familysearch.org',
    subParts: ['v2', 'p3'],
    variant: 'gx.xml',
    queryParameters: 'lang=en',
  });
  assert.equal(ark.toString(), 'https://familysearch.org/ark:/61903/1:2:MMXZ-YMY/v2/p3.gx.xml?lang=en');
  assert.equal(new ArkUrl(ark.toString()).toString(), ark.toString());
  assert.equal(ArkUrl.create({ naan: '61903', name: '12345', isClassicArk: false }).toString(), 'ark:61903/12345');
});

test('create rejects parts that would be reinterpreted', () => {
  assert.throws(() => ArkUrl.create({ naan: '61903', name: 'abc', subParts: ['a/b'] }), SyntaxError);
  assert.throws(() => ArkUrl.create({ naan: '61903', name: 'abc.def' }), SyntaxError);
  assert.throws(() => ArkUrl.create({ naan: 'vowel', name: 'abc' }), SyntaxError);
});
