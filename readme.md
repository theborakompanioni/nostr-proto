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

Event, filter and message validation is intentionally lenient where the spec leaves room (e.g. id
lengths or `kind` ranges are not checked); signature verification is left to the caller.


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
