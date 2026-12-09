# ark-url (JavaScript)

Dependency-free parser and builder for ARK URLs. ES module; works in Node 16+ and modern browsers.

```js
import { ArkUrl } from '@arks-org/ark-url';

const ark = new ArkUrl('https://familysearch.org/ark:/61903/1:2:MMXZ-YMY/v2/p3.gx.xml?lang=en&collectionId=32322');
ark.baseUrl;          // 'https://familysearch.org'
ark.isClassicArk;     // true
ark.naan;             // '61903'
ark.name;             // '1:2:MMXZ-YMY'
ark.subParts;         // ['v2', 'p3']
ark.variant;          // 'gx.xml'
ark.queryParameters;  // 'lang=en&collectionId=32322'
```

Absent parts are `null`. Invalid input throws `SyntaxError`.

Run the tests with `npm test`.
