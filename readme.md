[![Build](https://github.com/theborakompanioni/nostr-proto/actions/workflows/build.yml/badge.svg)](https://github.com/theborakompanioni/nostr-proto/actions/workflows/build.yml)
[![GitHub Release](https://img.shields.io/github/release/theborakompanioni/nostr-proto.svg?maxAge=3600)](https://github.com/theborakompanioni/nostr-proto/releases/latest)
[![Maven Central](https://img.shields.io/maven-central/v/io.github.theborakompanioni/nostr-proto.svg?maxAge=3600)](https://central.sonatype.com/artifact/io.github.theborakompanioni/nostr-proto)
[![License](https://img.shields.io/github/license/theborakompanioni/nostr-proto.svg?maxAge=2592000)](https://github.com/theborakompanioni/nostr-proto/blob/master/LICENSE)


<p align="center">
    <img src="https://github.com/theborakompanioni/nostr-proto/blob/master/docs/assets/images/logo.png" alt="Logo" width="255" />
</p>


nostr-proto
===

See [nostr-proto](./nostr-proto/src/main/proto/event.proto) for protobuf definitions of core nostr messages.

```protobuf
message Event {
  bytes id = 1 [json_name = "id"];
  bytes pubkey = 2 [json_name = "pubkey"];
  uint64 created_at = 3 [json_name = "created_at"];
  uint32 kind = 4 [json_name = "kind"];
  repeated TagValue tags = 5 [json_name = "tags"];
  string content = 6 [json_name = "content"];
  bytes sig = 7 [json_name = "sig"];
}

[...]
```


## Table of Contents

- [Supported NIPs](#supported-nips)
- [Install](#install)
- [Usage](#usage)
- [Development](#development)
- [Contributing](#contributing)
- [Resources](#resources)
- [License](#license)


## Supported NIPs

Implemented against the NIPs at commit
[`7b2b463`](https://github.com/nostr-protocol/nips/tree/7b2b4633a305db26e8356bb5454a6c190ad6083e) (2026-12-02).

| NIP                                                                                             | Scope                                              |
|-------------------------------------------------------------------------------------------------|----------------------------------------------------|
| [NIP-01](https://github.com/nostr-protocol/nips/blob/7b2b4633a305db26e8356bb5454a6c190ad6083e/01.md) | Events, filters, client and relay messages, `name`/`about`/`picture` metadata |
| [NIP-05](https://github.com/nostr-protocol/nips/blob/7b2b4633a305db26e8356bb5454a6c190ad6083e/05.md) | `nip05` metadata field                             |
| [NIP-24](https://github.com/nostr-protocol/nips/blob/7b2b4633a305db26e8356bb5454a6c190ad6083e/24.md) | `display_name`, `website`, `banner`, `bot`, `birthday` metadata fields |
| [NIP-42](https://github.com/nostr-protocol/nips/blob/7b2b4633a305db26e8356bb5454a6c190ad6083e/42.md) | `AUTH` messages                                    |
| [NIP-45](https://github.com/nostr-protocol/nips/blob/7b2b4633a305db26e8356bb5454a6c190ad6083e/45.md) | `COUNT` messages, including `hll`                  |
| [NIP-50](https://github.com/nostr-protocol/nips/blob/7b2b4633a305db26e8356bb5454a6c190ad6083e/50.md) | `search` filter                                    |
| [NIP-57](https://github.com/nostr-protocol/nips/blob/7b2b4633a305db26e8356bb5454a6c190ad6083e/57.md) | `lud16` metadata field                             |

Reading checks the structure of messages only; NIP-01 constraints such as id lengths or `kind`
ranges are checked by the opt-in `Nip01Validator` (see [Validation](#validation)). Signature
verification is left to the caller.


## Install

[Download](https://search.maven.org/#search|g%3A%22io.github.theborakompanioni%22) from Maven Central.

### Gradle
```groovy
repositories {
    mavenCentral()
}
```

```groovy
implementation "io.github.theborakompanioni:nostr-proto:${nostrProtoVersion}"
implementation "io.github.theborakompanioni:nostr-proto-json:${nostrProtoVersion}"
implementation "io.github.theborakompanioni:jackson-datatype-nostr:${nostrProtoVersion}"
```

## Usage

### JSON

The `nostr-proto-json` module reads and writes NIP-01 JSON messages.


```java
import org.tbk.nostr.identity.Signer;
import org.tbk.nostr.identity.SimpleSigner;
import org.tbk.nostr.proto.Event;
import org.tbk.nostr.proto.EventRequest;
import org.tbk.nostr.proto.Request;
import org.tbk.nostr.proto.json.JsonWriter;
import org.tbk.nostr.util.MoreEvents;

Signer signer = SimpleSigner.fromPrivateKeyHex(privateKey);
Event event = MoreEvents.finalize(signer, Event.newBuilder()
        .setCreatedAt(1714851835)
        .setKind(1)
        .setContent("GM"));

Request request = Request.newBuilder()
        .setEvent(EventRequest.newBuilder().setEvent(event))
        .build();

String json = JsonWriter.toJson(request);
// ["EVENT",{"id":"...","pubkey":"...","created_at":1714851835,"content":"GM",...}]
```

> The signing example uses `nostr-core` and `nostr-identity`
> (`io.github.theborakompanioni:nostr-core` and `io.github.theborakompanioni:nostr-identity`).

Read a request or response:

```java
import org.tbk.nostr.proto.Request;
import org.tbk.nostr.proto.Response;
import org.tbk.nostr.proto.json.JsonReader;

Request req = JsonReader.fromJson("""
        ["REQ", "subscription_id", {"kinds": [1], "limit": 10}]
        """, Request.newBuilder());

Response notice = JsonReader.fromJson("""
        ["NOTICE", "hello"]
        """, Response.newBuilder());
```

#### Messages of other NIPs

Message types this library does not model (e.g. `NEG-OPEN` and `NEG-MSG` from NIP-77) are read
as `UnknownMessage`, which keeps the type and the complete JSON (without surrounding whitespace),
so that consumers can support other NIPs themselves:

```java
Response response = JsonReader.fromJson(json, Response.newBuilder());
switch (response.getKindCase()) {
    case EVENT -> handleEvent(response.getEvent());
    // ...
    case UNKNOWN -> handleOther(response.getUnknown().getType(), response.getUnknown().getJson());
}
```

`JsonWriter` writes an `UnknownMessage` as its JSON (lone surrogates escaped), or as `["<type>"]`
without JSON. The JSON is untrusted input of
any size. The writer does not check it: messages read by `JsonReader` hold valid JSON, but an
`UnknownMessage` built by hand must too, so build its JSON with a JSON library instead of
concatenating strings (e.g. user input in `["NEG-MSG","sub","..."]` could inject elements).

#### Validation

Parsing and validation are separate, so that `nostr-proto` can also build and send invalid
messages, e.g. to test relays:

- `JsonWriter` is permissive: anything the model can hold is written, e.g. an empty subscription
  id or a `REQ` without filters.
- `JsonReader` checks the **structure** only: the JSON shape and value types must match the model,
  and values are not converted (tag values and `search` must be strings, numbers must be JSON
  numbers). Hex must be lowercase (the case is lost once decoded), but its length is not checked
  (`"ab"` is one byte, `"AB"` and `"xyz"` are errors). `["REQ","sub"]` without filters is accepted. Numbers may be integral floats (`1.0`,
  `1e3`), but not `1.5`.
- `Nip01Validator` checks the **NIP-01** constraints of client messages, relay messages and
  events: subscription ids are 1 to 64 characters, `ids` and `authors` are 32 bytes, `kinds` are
  between 0 and 65535, events have a 32-byte `id` and `pubkey` and a 64-byte `sig`, and `OK`
  messages have a 32-byte event id; the `hll` of `COUNT` messages, if present, is 256 bytes
  (NIP-45). Tag filter values (e.g. `#e`, `#p`) and unknown messages are
  not checked.

Both throw an `InvalidMessageException` (an `IllegalArgumentException`) with a short message that
contains no input. Where it could be read, the exception carries:

- `getType()`: the message type as sent, e.g. `REQ`
- `getSubscriptionId()`: the subscription id, if the message type has one (as sent, of any length)
- `getEventId()`: the event id, if the message has an event or event id and it is a 64-character
  lowercase hex string, so that it can be sent back as it is (e.g. in an `OK` message)

```java
import org.tbk.nostr.proto.json.InvalidMessageException;
import org.tbk.nostr.proto.json.Nip01Validator;

try {
    Request request = Nip01Validator.requireValid(JsonReader.fromJson(json, Request.newBuilder()));
    // ...
} catch (InvalidMessageException e) {
    // e.g. "Expected subscription id to be 1 to 64 characters"
    String reason = e.getMessage();
    Optional<String> subscriptionId = e.getSubscriptionId();
    // ...
}
```

`Nip01Validator.validate(request)` returns all violations instead of throwing. Each `NostrViolation`
has a client-safe message, the path of the offending value (e.g. `filters[0].ids[1]`, `event.sig` or
`subscription_id`) and the message type, subscription id and event id.

The NIP-01 rules are a `NostrValidator`, so additional rules can be added with `and`:

```java
import org.tbk.nostr.proto.json.NostrValidator;
import org.tbk.nostr.proto.json.NostrViolation;

NostrValidator<Request> maxTenFilters = request -> request.getReq().getFiltersCount() > 10
        ? List.of(new NostrViolation("Too many filters", "filters", "REQ", request.getReq().getId(), null))
        : List.of();

NostrValidator<Request> validator = Nip01Validator.requests().and(maxTenFilters);
Request valid = validator.requireValid(request);
```

`Nip01Validator.responses()` and `Nip01Validator.events()` provide the rules for relay messages
and events.

### Jackson

The `jackson-datatype-nostr` module registers (de)serializers for `Event`, `Request`, `Response`, and `ProfileMetadata`.

```java
import org.tbk.jackson.datatype.nostr.NostrModule;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

ObjectMapper mapper = JsonMapper.builder()
        .addModule(new NostrModule())
        .build();

String json = mapper.writeValueAsString(request);
Request parsed = mapper.readValue(json, Request.class);
```

The deserializers delegate to `JsonReader`, so they accept and reject the same input (except JSON
`null`, which Jackson reads as `null`): the JSON
is copied token by token, keeping numbers as written (e.g. `10.0000000000000001` is rejected as
a `limit`) and duplicate keys (rejected). Whitespace and string escapes are not kept, so an
`UnknownMessage` read through Jackson holds the same JSON value, but not necessarily the same text.

## Development

### Requirements
- java >=21

### Build
```shell script
./gradlew build -x test
```

### Test
```shell script
./gradlew test integrationTest --rerun-tasks --no-parallel
```

Run full test suite:
```shell script
CI=true ./gradlew test integrationTest e2eTest --rerun-tasks --no-parallel
```

### Benchmark
[JMH](https://github.com/openjdk/jmh) benchmarks for reading and writing messages live in `src/jmh`
of `nostr-proto-json` and `jackson-datatype-nostr`. `build` compiles and checks them, but does not
run them. Results depend on the machine, so compare runs on the same machine (e.g. before and after
a change).
```shell script
./gradlew jmh
# or a single module
./gradlew :nostr-proto-json:jmh
```
Results are written to `<module>/build/results/jmh/results.txt`.

## Contributing
All contributions and ideas are always welcome. For any question, bug or feature request,
please create an [issue](https://github.com/theborakompanioni/nostr-proto/issues).
Before you start, please read the [contributing guidelines](contributing.md).

## Resources

- nostr (GitHub): https://github.com/nostr-protocol/nostr
- NIPs (GitHub): https://github.com/nostr-protocol/nips

---

- nostr.com: https://nostr.com
- nostr Relay Registry: https://nostr-registry.netlify.app
- awesome-nostr (GitHub): https://github.com/aljazceru/awesome-nostr
- protocol-buffers: https://developers.google.com/protocol-buffers/docs/proto3#json

## License

The project is licensed under the Apache License. See [LICENSE](LICENSE) for details.
