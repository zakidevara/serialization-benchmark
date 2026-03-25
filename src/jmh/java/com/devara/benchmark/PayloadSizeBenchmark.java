package com.devara.benchmark;

import com.devara.benchmark.avro.UserAvro;
import com.devara.benchmark.proto.UserProto;
import com.esotericsoftware.kryo.Kryo;
import com.esotericsoftware.kryo.io.Output;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.protostuff.LinkedBuffer;
import io.protostuff.ProtostuffIOUtil;
import io.protostuff.Schema;
import io.protostuff.runtime.RuntimeSchema;
import org.apache.avro.io.BinaryEncoder;
import org.apache.avro.io.EncoderFactory;
import org.apache.avro.specific.SpecificDatumWriter;
import org.apache.fury.Fury;
import org.apache.fury.config.Language;
import org.apache.thrift.TSerializer;
import org.apache.thrift.protocol.TCompactProtocol;
import org.msgpack.jackson.dataformat.MessagePackFactory;
import org.openjdk.jmh.annotations.*;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.concurrent.TimeUnit;

/**
 * Measures the serialized payload size (in bytes) for each framework.
 * Uses {@link Mode#AverageTime} with a single measurement iteration so the
 * auxiliary counter {@code payloadBytes} reports the serialized size.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@State(Scope.Thread)
@Fork(1)
@Warmup(iterations = 0)
@Measurement(iterations = 1)
public class PayloadSizeBenchmark {

  private UserPojo pojo;
  private UserProto.User protoUser;
  private UserAvro avroUser;
  private com.devara.benchmark.thrift.User thriftUser;

  private Schema<UserPojo> schema;
  private LinkedBuffer buffer;

  private Kryo kryo;
  private Output kryoOutput;

  private Fury fury;

  private ObjectMapper objectMapper;
  private ObjectMapper msgpackMapper;

  private SpecificDatumWriter<UserAvro> avroWriter;
  private TSerializer thriftSerializer;

  // Store sizes to report
  @AuxCounters(AuxCounters.Type.EVENTS)
  @State(Scope.Thread)
  public static class PayloadCounters {
    public long payloadBytes;
  }

  @Setup(Level.Trial)
  public void setup() throws Exception {
    pojo = TestDataFactory.createUserPojo();
    protoUser = TestDataFactory.createProtoUser();
    avroUser = TestDataFactory.createAvroUser();
    thriftUser = TestDataFactory.createThriftUser();

    schema = RuntimeSchema.createFrom(UserPojo.class);
    buffer = LinkedBuffer.allocate(4096);

    kryo = new Kryo();
    kryo.register(UserPojo.class);
    kryo.register(AddressPojo.class);
    kryo.register(OrderPojo.class);
    kryo.register(ArrayList.class);
    kryo.register(HashMap.class);
    kryoOutput = new Output(4096, -1);

    fury = Fury.builder().withLanguage(Language.JAVA).requireClassRegistration(true).build();
    fury.register(UserPojo.class);
    fury.register(AddressPojo.class);
    fury.register(OrderPojo.class);

    objectMapper = new ObjectMapper();
    msgpackMapper = new ObjectMapper(new MessagePackFactory());

    avroWriter = new SpecificDatumWriter<>(UserAvro.class);
    thriftSerializer = new TSerializer(new TCompactProtocol.Factory());

    // Print payload sizes at setup for easy reference
    System.out.println("\n=== Serialized Payload Sizes ===");
    System.out.printf("  Protobuf   : %d bytes%n", protoUser.toByteArray().length);
    System.out.printf("  Protostuff : %d bytes%n", ProtostuffIOUtil.toByteArray(pojo, schema, buffer).length);
    buffer.clear();
    kryoOutput.reset();
    kryo.writeObject(kryoOutput, pojo);
    System.out.printf("  Kryo       : %d bytes%n", kryoOutput.toBytes().length);
    kryoOutput.reset();
    System.out.printf("  Fury       : %d bytes%n", fury.serialize(pojo).length);
    System.out.printf("  Jackson    : %d bytes%n", objectMapper.writeValueAsBytes(pojo).length);
    System.out.printf("  MsgPack    : %d bytes%n", msgpackMapper.writeValueAsBytes(pojo).length);
    ByteArrayOutputStream avroOut = new ByteArrayOutputStream();
    BinaryEncoder enc = EncoderFactory.get().binaryEncoder(avroOut, null);
    avroWriter.write(avroUser, enc);
    enc.flush();
    System.out.printf("  Avro       : %d bytes%n", avroOut.toByteArray().length);
    System.out.printf("  Thrift     : %d bytes%n", thriftSerializer.serialize(thriftUser).length);
    System.out.println("================================\n");
  }

  @Benchmark
  public byte[] payloadProtobuf(PayloadCounters counters) {
    byte[] bytes = protoUser.toByteArray();
    counters.payloadBytes = bytes.length;
    return bytes;
  }

  @Benchmark
  public byte[] payloadProtostuff(PayloadCounters counters) {
    try {
      byte[] bytes = ProtostuffIOUtil.toByteArray(pojo, schema, buffer);
      counters.payloadBytes = bytes.length;
      return bytes;
    } finally {
      buffer.clear();
    }
  }

  @Benchmark
  public byte[] payloadKryo(PayloadCounters counters) {
    kryoOutput.reset();
    kryo.writeObject(kryoOutput, pojo);
    byte[] bytes = kryoOutput.toBytes();
    counters.payloadBytes = bytes.length;
    return bytes;
  }

  @Benchmark
  public byte[] payloadFury(PayloadCounters counters) {
    byte[] bytes = fury.serialize(pojo);
    counters.payloadBytes = bytes.length;
    return bytes;
  }

  @Benchmark
  public byte[] payloadJackson(PayloadCounters counters) throws Exception {
    byte[] bytes = objectMapper.writeValueAsBytes(pojo);
    counters.payloadBytes = bytes.length;
    return bytes;
  }

  @Benchmark
  public byte[] payloadMsgpack(PayloadCounters counters) throws Exception {
    byte[] bytes = msgpackMapper.writeValueAsBytes(pojo);
    counters.payloadBytes = bytes.length;
    return bytes;
  }

  @Benchmark
  public byte[] payloadAvro(PayloadCounters counters) throws Exception {
    ByteArrayOutputStream out = new ByteArrayOutputStream(512);
    BinaryEncoder encoder = EncoderFactory.get().binaryEncoder(out, null);
    avroWriter.write(avroUser, encoder);
    encoder.flush();
    byte[] bytes = out.toByteArray();
    counters.payloadBytes = bytes.length;
    return bytes;
  }

  @Benchmark
  public byte[] payloadThrift(PayloadCounters counters) throws Exception {
    byte[] bytes = thriftSerializer.serialize(thriftUser);
    counters.payloadBytes = bytes.length;
    return bytes;
  }
}
