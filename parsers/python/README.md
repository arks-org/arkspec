# ark-url (Python)

Dependency-free parser and builder for ARK URLs. Python 3.8+.

```python
from ark_url import ArkUrl

ark = ArkUrl("https://familysearch.org/ark:/61903/1:2:MMXZ-YMY/v2/p3.gx.xml?lang=en&collectionId=32322")
ark.base_url          # 'https://familysearch.org'
ark.is_classic_ark    # True
ark.naan              # '61903'
ark.name              # '1:2:MMXZ-YMY'
ark.sub_parts         # ('v2', 'p3')
ark.variant           # 'gx.xml'
ark.query_parameters  # 'lang=en&collectionId=32322'
```

Absent parts are `None`. Invalid input raises `ValueError`.

Run the tests with `python -m unittest discover -s tests` (from this directory, with `PYTHONPATH=src`).
