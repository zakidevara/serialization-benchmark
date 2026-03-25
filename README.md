# Java Serialization Benchmark

A JMH-based benchmark comparing the **speed** and **payload size** of popular Java serialization frameworks.

## Frameworks Compared

| Framework | Type | Schema Required | Cross-Language |
|-----------|------|-----------------|----------------|
| [Protocol Buffers](https://protobuf.dev/) | Binary | Yes (`.proto`) | Yes |
| [Protostuff](https://protostuff.github.io/) | Binary | No (runtime) | Limited |
| [Kryo](https://github.com/EsotericSoftware/kryo) | Binary | No | No (JVM only) |
| [Apache Fury](https://fury.apache.org/) | Binary | No | Yes |
| [Jackson](https://github.com/FasterXML/jackson) | JSON (text) | No | Yes |
| [MessagePack](https://msgpack.org/) | Binary | No | Yes |
| [Apache Avro](https://avro.apache.org/) | Binary | Yes (`.avsc`) | Yes |
| [Apache Thrift](https://thrift.apache.org/) | Binary | Yes (`.thrift`) | Yes |

## How Each Serialization Framework Works

### 1. Protocol Buffers (Protobuf)

Google's language-neutral binary serialization format. You define a **schema** in a `.proto` file, and the `protoc` compiler generates strongly-typed Java classes.

**Schema (`user.proto`):**
```protobuf
message Address {
    string street   = 1;
    string city     = 2;
    string state    = 3;
    string zip_code = 4;
    string country  = 5;
}

message Order {
    string order_id = 1;
    string product  = 2;
    int32  quantity = 3;
    double price    = 4;
    bool   shipped  = 5;
}

message User {
    int32                id        = 1;
    string               name      = 2;
    string               email     = 3;
    bool                 is_active = 4;
    Address              address   = 5;
    repeated Order       orders    = 6;
    repeated string      tags      = 7;
    map<string, string>  metadata  = 8;
}
```

**Serialize:** The generated `User` class encodes fields into a compact binary wire format using field tags + varint encoding. Nested messages, repeated fields, and maps each have dedicated wire types.
```java
UserProto.User protoUser = UserProto.User.newBuilder()
    .setId(12345).setName("John Doe")
    .setEmail("john.doe@example.com").setIsActive(true)
    .setAddress(UserProto.Address.newBuilder().setStreet("123 Main Street")...)
    .addAllOrders(orderList)
    .addAllTags(List.of("premium", "early-adopter", "verified", "newsletter"))
    .putAllMetadata(Map.of("signup_source", "organic", ...))
    .build();
byte[] bytes = protoUser.toByteArray();
```

**Deserialize:** The generated `parseFrom` method reads tags and reconstructs the object from the binary stream.
```java
UserProto.User parsed = UserProto.User.parseFrom(bytes);
```

> **Key trait:** Schema-first, strongly-typed generated code, excellent cross-language support.

---

### 2. Protostuff

A schema-less alternative inspired by Protobuf. It derives a `Schema` at runtime from your existing POJO via reflection — **no `.proto` file needed**. The wire format is similar to Protobuf (tag + value), but the schema is generated on-the-fly.

**Serialize:** `RuntimeSchema` introspects the POJO's fields at startup. A reusable `LinkedBuffer` is used to avoid allocations during serialization.
```java
Schema<UserPojo> schema = RuntimeSchema.createFrom(UserPojo.class);
LinkedBuffer buffer = LinkedBuffer.allocate(512);
byte[] bytes = ProtostuffIOUtil.toByteArray(pojo, schema, buffer);
buffer.clear(); // reuse the buffer
```

**Deserialize:** A new empty POJO is created, then `mergeFrom` populates its fields from the binary data.
```java
UserPojo parsed = schema.newMessage();
ProtostuffIOUtil.mergeFrom(bytes, parsed, schema);
```

> **Key trait:** Zero-schema convenience with near-Protobuf wire format; requires a no-arg constructor.

---

### 3. Kryo

A JVM-only binary serializer optimized for speed. It assigns each registered class a small integer ID (instead of writing the full class name), and uses compact variable-length encoding for primitives.

**Serialize:** All classes (including nested types and collection implementations) are registered up front for optimal size. A reusable `Output` buffer wraps the byte stream.
```java
Kryo kryo = new Kryo();
kryo.register(UserPojo.class);
kryo.register(AddressPojo.class);
kryo.register(OrderPojo.class);
kryo.register(ArrayList.class);
kryo.register(HashMap.class);

Output output = new Output(4096, -1);
kryo.writeObject(output, pojo);
byte[] bytes = output.toBytes();
output.reset(); // reuse the buffer
```

**Deserialize:** An `Input` wraps the byte array, and Kryo reconstructs the object by reading fields in registration order.
```java
Input input = new Input(bytes);
UserPojo parsed = kryo.readObject(input, UserPojo.class);
```

> **Key trait:** Fastest-to-setup JVM serializer; not cross-language; class registration order matters.

---

### 4. Apache Fury

A high-performance multi-language serialization framework that uses **JIT (Just-In-Time) code generation** at runtime to produce optimized serializers — avoiding reflection overhead after warm-up.

**Serialize:** Fury is configured once with language mode and class registration. All POJO types (including nested ones) are registered. At first use it generates specialized bytecode for each registered class.
```java
Fury fury = Fury.builder()
    .withLanguage(Language.JAVA)
    .requireClassRegistration(true)
    .build();
fury.register(UserPojo.class);
fury.register(AddressPojo.class);
fury.register(OrderPojo.class);

byte[] bytes = fury.serialize(pojo);
```

**Deserialize:** Fury reads a small header (class info + flags) then delegates to the JIT-generated deserializer.
```java
Object parsed = fury.deserialize(bytes);
```

> **Key trait:** JIT-compiled serializers give it the highest throughput; slightly larger payloads due to type metadata header.

---

### 5. Jackson (JSON)

The industry-standard JSON library for Java. Converts POJOs to human-readable JSON text (`byte[]` encoded as UTF-8). Uses reflection and getter/setter introspection.

**Serialize:** `ObjectMapper` walks the POJO's getters and writes JSON tokens to a byte-array output stream.
```java
ObjectMapper objectMapper = new ObjectMapper();
byte[] bytes = objectMapper.writeValueAsBytes(pojo);
// produces: {"id":12345,"name":"John Doe","email":"john.doe@example.com","active":true}
```

**Deserialize:** The JSON parser tokenizes the UTF-8 bytes and maps keys to setter methods via reflection.
```java
UserPojo parsed = objectMapper.readValue(bytes, UserPojo.class);
```

> **Key trait:** Universal interoperability and human-readability; text-based overhead makes it the slowest and largest format.

---

### 6. MessagePack

A compact binary format often described as "binary JSON." In this benchmark we use the **jackson-dataformat-msgpack** module, which lets you swap `ObjectMapper`'s format from JSON to MessagePack with a single factory change — zero code changes to your POJOs.

**Serialize:** A `MessagePackFactory` replaces Jackson's default JSON factory. Field names are encoded as compact binary strings and values use efficient type-aware encoding.
```java
ObjectMapper msgpackMapper = new ObjectMapper(new MessagePackFactory());
byte[] bytes = msgpackMapper.writeValueAsBytes(pojo);
```

**Deserialize:** Identical API to Jackson — same `readValue` call, different underlying parser.
```java
UserPojo parsed = msgpackMapper.readValue(bytes, UserPojo.class);
```

> **Key trait:** Drop-in binary replacement for Jackson JSON; ~20% smaller payloads than JSON with the same schema-less flexibility, but slower than purpose-built binary frameworks.

---

### 7. Apache Avro

A schema-based binary framework from the Hadoop ecosystem. Schemas are defined in JSON (`.avsc`), and the `avro-maven-plugin` / `avro-gradle-plugin` generates Java classes with Builder patterns.

**Schema (`user.avsc`):**
```json
{
  "type": "record", "name": "UserAvro",
  "fields": [
    {"name": "id", "type": "int"},
    {"name": "name", "type": "string"},
    {"name": "address", "type": {"type": "record", "name": "AddressAvro", ...}},
    {"name": "orders", "type": {"type": "array", "items": "OrderAvro"}},
    {"name": "tags", "type": {"type": "array", "items": "string"}},
    {"name": "metadata", "type": {"type": "map", "values": "string"}}
  ]
}
```

**Serialize:** Uses `SpecificDatumWriter` with `BinaryEncoder` — field order is determined by the schema, so no field tags are written (smaller output).
```java
SpecificDatumWriter<UserAvro> writer = new SpecificDatumWriter<>(UserAvro.class);
ByteArrayOutputStream out = new ByteArrayOutputStream();
BinaryEncoder encoder = EncoderFactory.get().binaryEncoder(out, null);
writer.write(avroUser, encoder);
encoder.flush();
byte[] bytes = out.toByteArray();
```

**Deserialize:** `SpecificDatumReader` reconstructs the object using the schema.
```java
SpecificDatumReader<UserAvro> reader = new SpecificDatumReader<>(UserAvro.class);
BinaryDecoder decoder = DecoderFactory.get().binaryDecoder(bytes, null);
UserAvro parsed = reader.read(null, decoder);
```

> **Key trait:** Schema-evolution-friendly, very compact (no field tags in payload), ideal for Hadoop/Kafka pipelines. The ByteArrayOutputStream allocation adds overhead in micro-benchmarks.

---

### 8. Apache Thrift

Facebook-originated RPC and serialization framework. Schemas are defined in `.thrift` IDL files and the `thrift` compiler generates Java classes. This benchmark uses the **TCompactProtocol** for minimal payload size.

**Schema (`user.thrift`):**
```thrift
struct User {
    1: i32 id,
    2: string name,
    3: string email,
    4: bool isActive,
    5: Address address,
    6: list<Order> orders,
    7: list<string> tags,
    8: map<string, string> metadata
}
```

**Serialize:** `TSerializer` with `TCompactProtocol.Factory` produces a tight binary encoding using zigzag varint + delta encoding for field IDs.
```java
TSerializer serializer = new TSerializer(new TCompactProtocol.Factory());
byte[] bytes = serializer.serialize(thriftUser);
```

**Deserialize:** `TDeserializer` reads the compact binary back into a generated Thrift struct.
```java
TDeserializer deserializer = new TDeserializer(new TCompactProtocol.Factory());
User user = new User();
deserializer.deserialize(user, bytes);
```

> **Key trait:** Mature RPC framework with built-in service definitions; TCompactProtocol offers excellent payload size; strong cross-language support.

---

## Framework Comparison

| Feature | Protobuf | Protostuff | Kryo | Fury | Jackson | MsgPack | Avro | Thrift |
|---|---|---|---|---|---|---|---|---|
| **Format** | Binary | Binary | Binary | Binary | Text (JSON) | Binary | Binary | Binary |
| **Schema required** | Yes (`.proto`) | No | No | No | No | No | Yes (`.avsc`) | Yes (`.thrift`) |
| **Code generation** | Compile-time (`protoc`) | None | None | Runtime (JIT) | None | None | Compile-time (`avro`) | Compile-time (`thrift`) |
| **Cross-language** | ✅ Many | ⚠️ Limited | ❌ JVM only | ✅ Multi | ✅ Universal | ✅ Many | ✅ Many | ✅ Many |
| **Human-readable** | ❌ | ❌ | ❌ | ❌ | ✅ | ❌ | ❌ | ❌ |
| **Schema evolution** | ✅ Excellent | ⚠️ Basic | ❌ Fragile | ⚠️ Basic | ✅ Good | ✅ Good | ✅ Excellent | ✅ Good |
| **Zero-copy** | ❌ | ❌ | ❌ | ✅ | ❌ | ❌ | ❌ | ❌ |
| **Thread-safe** | ✅ Immutable | ⚠️ Buffer | ❌ | ❌ | ✅ | ✅ | ❌ Writer | ❌ |
| **No-arg constructor** | N/A | ✅ | ✅ | ✅ | ✅ | ✅ | N/A | N/A |
| **Best for** | gRPC, RPCs | Drop-in Protobuf | JVM cache | High-throughput | REST APIs | Binary JSON | Kafka, Hadoop | RPC services |

---

## Test Data

A realistic `UserPojo` with **nested POJOs**, a **list of objects**, a **list of strings**, and a **map** is used:

```
UserPojo
├── id: int                          = 12345
├── name: String                     = "John Doe"
├── email: String                    = "john.doe@example.com"
├── isActive: boolean                = true
├── address: AddressPojo             ← nested POJO
│   ├── street: String               = "123 Main Street"
│   ├── city: String                 = "Springfield"
│   ├── state: String                = "IL"
│   ├── zipCode: String              = "62704"
│   └── country: String              = "US"
├── orders: List<OrderPojo>          ← list of nested POJOs (3 items)
│   ├── [0] OrderPojo
│   │   ├── orderId: String          = "ORD-1001"
│   │   ├── product: String          = "Product 1"
│   │   ├── quantity: int            = 2
│   │   ├── price: double            = 19.99
│   │   └── shipped: boolean         = false
│   ├── [1] OrderPojo
│   │   ├── orderId: String          = "ORD-1002"
│   │   ├── product: String          = "Product 2"
│   │   ├── quantity: int            = 4
│   │   ├── price: double            = 39.98
│   │   └── shipped: boolean         = true
│   └── [2] OrderPojo
│       ├── orderId: String          = "ORD-1003"
│       ├── product: String          = "Product 3"
│       ├── quantity: int            = 6
│       ├── price: double            = 59.97
│       └── shipped: boolean         = false
├── tags: List<String>               ← list of primitives (4 items)
│   └── ["premium", "early-adopter", "verified", "newsletter"]
└── metadata: Map<String, String>    ← string-keyed map (4 entries)
    ├── "signup_source" → "organic"
    ├── "referral_code" → "REF-42X"
    ├── "locale"        → "en_US"
    └── "theme"         → "dark"
```

This exercises each framework's handling of:
- **Primitive fields** (int, boolean, double)
- **String fields**
- **Nested objects** (`AddressPojo` inside `UserPojo`)
- **Lists of objects** (`List<OrderPojo>`)
- **Lists of primitives** (`List<String>`)
- **Maps** (`Map<String, String>`)

## Prerequisites

- **Java 21+**
- **Gradle 8+** (wrapper included)
- **Thrift compiler** — `brew install thrift` (macOS) or [download](https://thrift.apache.org/download)

## How to Run

### Run All Benchmarks (Serialization + Deserialization + Payload Size)

```bash
./gradlew jmh
```

Results are written to `build/results/jmh/results.json`.

### Run Only the Speed Benchmark

```bash
./gradlew jmh -Pjmh.includes='.*SerializationBenchmark.*'
```

### Run Only the Payload Size Benchmark

```bash
./gradlew jmh -Pjmh.includes='.*PayloadSizeBenchmark.*'
```

### Build the JMH Fat JAR and Run Manually

```bash
./gradlew jmhJar
java -jar build/libs/serialization-benchmark-*-jmh.jar
```

You can pass JMH CLI flags:

```bash
java -jar build/libs/serialization-benchmark-*-jmh.jar -f 1 -wi 3 -i 5 -t 1 -rf json -rff results.json
```

## Benchmark Configuration

| Parameter | Value | Description |
|-----------|-------|-------------|
| Fork | 1 | Separate JVM per benchmark |
| Warmup | 3 × 2s | Warm-up iterations |
| Measurement | 5 × 2s | Measurement iterations |
| Heap | 512 MB | `-Xms512m -Xmx512m` |
| Modes | Throughput + AvgTime | ops/μs and μs/op |

## Benchmark Results

> **Environment:** macOS, Apple Silicon (M-series), JDK 21.0.4 (Amazon Corretto), JMH 1.36  
> _Your results will vary depending on hardware, JVM, and OS._

### Serialized Payload Size

| Framework | Size (bytes) | vs Smallest |
|-----------|-------------|-------------|
| Kryo | 255 | 1.00× ⭐ |
| Avro | 277 | 1.09× |
| Thrift (Compact) | 304 | 1.19× |
| Fury | 310 | 1.22× |
| Protobuf | 318 | 1.25× |
| Protostuff | 324 | 1.27× |
| MsgPack | 483 | 1.89× |
| Jackson (JSON) | 611 | 2.40× |

> Binary formats are **1.9–2.4× smaller** than JSON. Kryo achieves the smallest size due to integer class IDs and no field names/tags. Avro is a close second (no field tags in wire format, only field order).

### Serialization Throughput (ops/μs — higher is better)

| Framework | Throughput (ops/μs) | Relative |
|-----------|:-------------------:|----------|
| Fury | 7.375 | 🥇 3.2× fastest |
| Protobuf | 2.320 | 🥈 |
| Kryo | 2.201 | 🥉 |
| Protostuff | 1.861 | |
| Avro | 1.403 | |
| Thrift (Compact) | 1.136 | |
| Jackson (JSON) | 1.091 | |
| MsgPack | 0.652 | slowest |

### Deserialization Throughput (ops/μs — higher is better)

| Framework | Throughput (ops/μs) | Relative |
|-----------|:-------------------:|----------|
| Fury | 3.537 | 🥇 2.1× fastest |
| Thrift (Compact) | 1.668 | 🥈 |
| Protostuff | 1.182 | 🥉 |
| Kryo | 1.155 | |
| Protobuf | 0.995 | |
| Jackson (JSON) | 0.667 | |
| Avro | 0.622 | |
| MsgPack | 0.422 | slowest |

### Key Takeaways

1. **Fury** dominates both serialization (7.4 ops/μs) and deserialization (3.5 ops/μs) thanks to JIT-compiled codecs — **3× faster** than the next best serializer.
2. **Kryo** produces the **smallest payloads** (255 bytes) due to integer class IDs and no field tags, while maintaining good speed.
3. **Protobuf** offers the best balance of speed, size, schema evolution, and cross-language support — the safe default for gRPC/microservices.
4. **Thrift (Compact)** surprises with the **2nd fastest deserialization** (1.67 ops/μs), competitive payload size (304 bytes), and mature cross-language RPC support.
5. **Avro** achieves the **2nd smallest payload** (277 bytes) thanks to schema-ordered fields with no tags, making it ideal for Kafka/Hadoop where schema registries are available.
6. **Protostuff** delivers solid all-round performance with **zero schema overhead** — a great drop-in alternative when you can't define `.proto` files.
7. **Jackson (JSON)** is ~7× slower to serialize than Fury but remains essential for REST APIs and human-readable debugging.
8. **MessagePack** is the **slowest framework** in this benchmark despite being binary — the Jackson-based adapter layer adds overhead that negates the format advantage.

## Project Structure

```
src/
├── main/
│   ├── java/com/devara/benchmark/
│   │   ├── UserPojo.java              # Root POJO (nested address, orders, tags, metadata)
│   │   ├── AddressPojo.java           # Nested address POJO
│   │   ├── OrderPojo.java             # Nested order POJO
│   │   ├── TestDataFactory.java       # Shared test data builder (POJO, Protobuf, Avro, Thrift)
│   │   └── BenchmarkApplication.java  # Spring Boot entry point
│   ├── proto/
│   │   └── user.proto                 # Protobuf schema (User, Address, Order)
│   ├── avro/
│   │   └── user.avsc                  # Avro schema (UserAvro, AddressAvro, OrderAvro)
│   └── thrift/
│       └── user.thrift                # Thrift IDL (User, Address, Order)
└── jmh/
    └── java/com/devara/benchmark/
        ├── SerializationBenchmark.java # Speed benchmark (ser + deser, 8 frameworks)
        └── PayloadSizeBenchmark.java   # Payload size comparison (8 frameworks)
```

## Suggestions for Further Improvement

- **Larger payloads:** Benchmark with 1 KB, 10 KB, and 100 KB objects to see how frameworks scale.
- **More frameworks:** Consider adding FlatBuffers, Cap'n Proto, CBOR, or BSON.
- **GC profiling:** Add `-prof gc` to measure garbage collection pressure.
- **Allocation profiling:** Use JMH's `-prof alloc` or async-profiler to measure memory allocations per operation.
- **Multi-threaded:** Increase `@Threads` to test thread-safety and contention.

## License

This project is for educational and benchmarking purposes.

