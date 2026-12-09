package org.tbk.nostr.proto.json;

import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;
import org.tbk.nostr.proto.Event;
import org.tbk.nostr.proto.Request;

import java.util.concurrent.TimeUnit;

/**
 * Measures reading and writing typical messages with {@link JsonReader} and {@link JsonWriter}.
 *
 * <p>Run with {@code ./gradlew :nostr-proto-json:jmh}.
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 3, time = 2)
@Measurement(iterations = 5, time = 2)
@Fork(2)
public class JsonBenchmark {

    static final String HEX_32 = "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e";
    static final String HEX_64 = HEX_32 + HEX_32;

    /** A text note with a few tags, as a client publishes it. */
    static final String EVENT = """
            {"id":"%1$s","pubkey":"%1$s","created_at":1700000000,"kind":1,\
            "tags":[["e","%1$s","wss://relay.example.com","root"],["p","%1$s"],["t","nostr"]],\
            "content":"GM! Just setting up my nostr relay. Does anybody know a good client?",\
            "sig":"%2$s"}""".formatted(HEX_32, HEX_64);

    static final String EVENT_REQUEST = "[\"EVENT\"," + EVENT + "]";

    /** A subscription to the latest notes of a few authors. */
    static final String REQ_REQUEST = """
            ["REQ","feed",{"authors":["%1$s","%1$s","%1$s"],"kinds":[1,6,7],"since":1700000000,"limit":50}]\
            """.formatted(HEX_32);

    private final Request eventRequest = JsonReader.fromJson(EVENT_REQUEST, Request.newBuilder());
    private final Request reqRequest = JsonReader.fromJson(REQ_REQUEST, Request.newBuilder());

    @Benchmark
    public Request readEventRequest() {
        return JsonReader.fromJson(EVENT_REQUEST, Request.newBuilder());
    }

    @Benchmark
    public Request readReqRequest() {
        return JsonReader.fromJson(REQ_REQUEST, Request.newBuilder());
    }

    @Benchmark
    public Event readEvent() {
        return JsonReader.fromJson(EVENT, Event.newBuilder());
    }

    @Benchmark
    public String writeEventRequest() {
        return JsonWriter.toJson(eventRequest);
    }

    @Benchmark
    public String writeReqRequest() {
        return JsonWriter.toJson(reqRequest);
    }
}
