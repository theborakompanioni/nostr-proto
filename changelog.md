# Changelog
All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [0.7.0] - 2026-12-31
### Breaking
- Read hex only in lowercase, as NIP-01 requires (e.g. `"AB"` is rejected): ids, pubkeys and signatures of events,
  `ids` and `authors` of filters, the event id of `OK` messages and the `hll` of `COUNT` messages
- `InvalidMessageException#getEventId` returns the event id only if it is a 64-character lowercase hex string, so
  that it can be sent back as it is (it returned any hex id, lowercased)

### Added
- Fuzz tests for the JSON readers (`just fuzz`, see `contributing.md`)

### Changed
- Downgrade Jackson from v3.3.0 to v3.1.9, the version managed by Spring Boot

### Removed
- Runtime dependency on `protobuf-java-util` (and with it Gson), which was not used. If you use it, e.g. for
  `JsonFormat`, declare `com.google.protobuf:protobuf-java-util` yourself; Gradle picks the matching version

## [0.6.0] - 2026-12-09
### Breaking
- Reject empty tags (`[]`) instead of silently dropping them, which changed the event id
- Separate parsing from validation: `JsonReader` checks the structure only, `JsonWriter` writes anything the model can hold, and the new `Nip01Validator` checks NIP-01 constraints on demand (see README)
- Throw `InvalidMessageException` (a final `IllegalArgumentException`) for all read errors, including `null` input and malformed JSON, with short client-safe messages and the message type, subscription id and event id where known, also for trailing content
- Read messages of types this library does not model (e.g. `NEG-OPEN` from NIP-77) as `UnknownMessage` (new `UNKNOWN` case of `Request` and `Response`) instead of failing, so that consumers can support other NIPs; `KIND_NOT_SET` is no longer accepted as a message type. `switch` expressions over `KindCase` without `default` must handle `UNKNOWN`
- Read values without conversion: tag values of events and filters, `search`, `content`, ids, messages and challenges must be strings, numbers must be JSON numbers, `approximate` must be a boolean (e.g. `["e",1]`, `"search": 5` and `"limit": "10"` are rejected)
- Reject `OK` messages whose success value is not a boolean
- Write `since`, `until` and `limit` whenever they are set, including `0` (`limit: 0` means no stored events)
- Wrap `ids`, `authors` and `kinds` of `Filter` in `IdList`/`KindList` messages so an empty list can be told apart from an absent one (e.g. `setIds(IdList.newBuilder().addValues(id))` instead of `addIds(id)`); field numbers 1-3 are reserved
- Keep multi-letter tag filters (e.g. `#alt`) instead of dropping them; treat `"#e": null` as absent
- Read and write `kinds`, `since`, `until` and `limit` of filters and `count` of `COUNT` responses as unsigned numbers, like `created_at` and `kind` of events: negative values are rejected (e.g. `"limit": -1`)

### Added
- `Nip01Validator`, which checks subscription ids (1 to 64 characters), `ids`/`authors` (32 bytes) and `kinds` (0 to 65535) of requests, subscription ids and the `OK` event id of responses, and `id`, `pubkey`, `sig` and `kind` of events, and returns violations with message type, subscription id and event id
- `NostrValidator`, a composable validator interface (`and`, `requireValid`), and `NostrViolation`, which names the path of the offending value (e.g. `filters[0].ids[1]`); `Nip01Validator.requests()`, `Nip01Validator.responses()` and `Nip01Validator.events()` return the NIP-01 rules, so custom rules (e.g. relay policy) can be added
- Write `UnknownMessage` as its JSON, unchanged and unchecked; an empty message type (`[""]`) is rejected as missing
- Read `REQ` and `COUNT` requests without filters
- Read integral floats as numbers (e.g. `1.0` and `1e3`, but not `1.5` or `10.0000000000000001`)
- Document JSON and Jackson usage in the README
- Document the supported NIPs, pinned to a specific commit
- `params` of `OK` and `CLOSED` messages; values that are not strings, as NIP-01 requires, are kept as their JSON text, whole numbers in plain form (e.g. `1e3` becomes `"1000"`, `{"a":1}` becomes `"{\"a\":1}"`)
- `hll` of `COUNT` responses (NIP-45); `Nip01Validator` checks that it is 256 bytes
- `birthday` profile metadata field (NIP-24)

### Changed
- Serialize event and filter JSON in a deterministic order
- Deploy all modules as a single Maven Central deployment from GitHub Actions on release tags (see `deploy.md`)
- Read tag filters and tags with fewer copies, and validate valid events with `Nip01Validator` without formatting their id
- Publish `nostr-proto-json` and `jackson-databind` as compile dependencies of `jackson-datatype-nostr`, as its serializers and deserializers expose their types

### Fixed
- Escape lone surrogates in all written JSON, not only when serializing for signing; they were replaced with `?` when sent as UTF-8, which changed the content and the id of events
- Read messages in the Jackson module by copying the JSON tokens instead of going through a tree, which rounded numbers (e.g. `10.0000000000000001`) and dropped duplicate keys, so that it accepts and rejects the same input as `JsonReader`
- Write `created_at` and `kind` of events as unsigned numbers, matching the serialization for signing; reject negative values when reading, naming the property in the error
- Sign with a subkey in CI (`signingKeyId`) and treat unset (blank) signing secrets as absent
- Serialize events for signing with lowercase escapes for control characters, matching other implementations
- Escape lone surrogates when serializing events for signing (e.g. `\ud800`) instead of replacing them with `?`, matching `JSON.stringify`
- Report malformed tags with an `IllegalArgumentException`
- Read profile metadata leniently: `null` and mistyped properties keep the builder's value
- Parse all filters in `COUNT` requests
- Run Checkstyle and SpotBugs when scheduled and write reports to the expected directory
- Reject trailing content after JSON messages
- Report clear errors for non-object events, filters, and count results
- Report a missing `count` property in `COUNT` responses
- Write the parts of a `birthday` as unsigned numbers (e.g. `4294967295` instead of `-1`); reading still ignores parts above `2147483647`

## [0.5.0] - 2026-09-05
## Breaking
- update jackson-jr-all to v3.2.2
- update jackson-databind to v3.2.2

## [0.4.0] - 2025-12-29
### Added
- ProfileMetadata serializers
- Request serializers
- Response serializers

## Changed
- update jackson-jr-all from v2.20.0 to v2.20.1

## [0.3.0] - 2025-09-07
### Added
- add module jackson-datatype-nostr

## Changed
- update grpc from v1.56.0 to v1.75.0
- update jackson-jr-all from v2.16.1 to v2.20.0
- update protobuf from v3.22.3 to v4.32.0


## [0.2.0] - 2025-01-06
### Added
- add ProfileMetadata message to protobuf definitions

### Removed
- Remove dependency to guava


## [0.1.0] - 2024-12-21
### Added
- Initial release

[Unreleased]: https://github.com/theborakompanioni/nostr-proto/compare/0.7.0...HEAD
[0.7.0]: https://github.com/theborakompanioni/nostr-proto/compare/0.6.0...0.7.0
[0.6.0]: https://github.com/theborakompanioni/nostr-proto/compare/0.5.0...0.6.0
[0.5.0]: https://github.com/theborakompanioni/nostr-proto/compare/0.4.0...0.5.0
[0.4.0]: https://github.com/theborakompanioni/nostr-proto/compare/0.3.0...0.4.0
[0.3.0]: https://github.com/theborakompanioni/nostr-proto/compare/0.2.0...0.3.0
[0.2.0]: https://github.com/theborakompanioni/nostr-proto/compare/0.1.0...0.2.0
[0.1.0]: https://github.com/theborakompanioni/nostr-proto/releases/tag/0.1.0
