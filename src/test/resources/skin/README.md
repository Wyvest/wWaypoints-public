# Provider fallback fixture

`mcheads-steve-fallback.png` is the unmodified public response from
`https://mc-heads.net/skin/<username>`, observed on 2026-11-08. Both username
and UUID requests returned this Steve texture with HTTP 200, while Mojang returned
the account's custom skin. The regression test ensures this response is a
cache miss that permits official fallback. This fixture is test-only.
