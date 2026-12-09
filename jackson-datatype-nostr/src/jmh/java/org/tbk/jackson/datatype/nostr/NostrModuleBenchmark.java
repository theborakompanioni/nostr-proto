package org.tbk.jackson.datatype.nostr;

import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;
import org.tbk.nostr.proto.Request;
import org.tbk.nostr.proto.json.JsonReader;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.concurrent.TimeUnit;

/**
 * Compares reading messages through the Jackson module with reading them with {@link JsonReader}
 * directly, i.e. the cost of the token copy that the module adds.
 *
 * <p>Run with {@code ./gradlew :jackson-datatype-nostr:jmh}.
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 3, time = 2)
@Measurement(iterations = 5, time = 2)
@Fork(2)
public class NostrModuleBenchmark {

    private static final String HEX_32 = "40a1d1223bc059a54185c097b4f6f352cf24e27a483fd60d39e635883a09091e";
    private static final String HEX_64 = HEX_32 + HEX_32;

    /** A text note with a few tags, as a client publishes it. */
    private static final String EVENT_REQUEST = """
            ["EVENT",{"id":"%1$s","pubkey":"%1$s","created_at":1700000000,"kind":1,\
            "tags":[["e","%1$s","wss://relay.example.com","root"],["p","%1$s"],["t","nostr"]],\
            "content":"GM! Just setting up my nostr relay. Does anybody know a good client?",\
            "sig":"%2$s"}]""".formatted(HEX_32, HEX_64);

    /** A subscription to the latest notes of a few authors. */
    private static final String REQ_REQUEST = """
            ["REQ","feed",{"authors":["%1$s","%1$s","%1$s"],"kinds":[1,6,7],"since":1700000000,"limit":50}]\
            """.formatted(HEX_32);

    private final ObjectMapper mapper = JsonMapper.builder()
            .addModule(new NostrModule())
            .build();

    private final Request eventRequest = JsonReader.fromJson(EVENT_REQUEST, Request.newBuilder());

    @Benchmark
    public Request readEventRequestDirectly() {
        return JsonReader.fromJson(EVENT_REQUEST, Request.newBuilder());
    }

    @Benchmark
    public Request readEventRequestWithJackson() {
        return mapper.readValue(EVENT_REQUEST, Request.class);
    }

    @Benchmark
    public Request readReqRequestDirectly() {
        return JsonReader.fromJson(REQ_REQUEST, Request.newBuilder());
    }

    @Benchmark
    public Request readReqRequestWithJackson() {
        return mapper.readValue(REQ_REQUEST, Request.class);
    }

    @Benchmark
    public String writeEventRequestWithJackson() {
        return mapper.writeValueAsString(eventRequest);
    }
}
