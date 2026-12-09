/**
 * JSON support for the protobuf messages in {@code org.tbk.nostr.proto}.
 *
 * <p>{@link org.tbk.nostr.proto.json.JsonReader} reads NIP-01 client and relay messages and
 * {@link org.tbk.nostr.proto.json.JsonWriter} writes them. Both operate on the generated protobuf
 * types, so no additional model classes are needed.
 *
 * <p>The reader checks the structure of messages only and throws an
 * {@link org.tbk.nostr.proto.json.InvalidMessageException}; the writer is permissive.
 * {@link org.tbk.nostr.proto.json.Nip01Validator} checks the constraints of NIP-01 on demand; its
 * rules are {@link org.tbk.nostr.proto.json.NostrValidator}s that can be combined with custom rules.
 *
 * @see <a href="https://github.com/nostr-protocol/nips/blob/7b2b4633a305db26e8356bb5454a6c190ad6083e/01.md">NIP-01</a>
 */
package org.tbk.nostr.proto.json;
