package com.devara.benchmark;


import com.devara.benchmark.avro.UserAvro;
import com.devara.benchmark.proto.UserProto;
import com.esotericsoftware.kryo.Kryo;
import com.esotericsoftware.kryo.io.Input;
import com.esotericsoftware.kryo.io.Output;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.protostuff.LinkedBuffer;
import io.protostuff.ProtostuffIOUtil;
import io.protostuff.Schema;
import io.protostuff.runtime.RuntimeSchema;
import org.apache.avro.io.*;
import org.apache.avro.specific.SpecificDatumReader;
import org.apache.avro.specific.SpecificDatumWriter;
import org.apache.fury.Fury;
import org.apache.fury.config.Language;
import org.apache.thrift.TDeserializer;
import org.apache.thrift.TSerializer;
import org.apache.thrift.protocol.TCompactProtocol;
import org.msgpack.jackson.dataformat.MessagePackFactory;
import org.openjdk.jmh.annotations.*;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.concurrent.TimeUnit;

@BenchmarkMode({Mode.Throughput, Mode.AverageTime})
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@State(Scope.Thread)
@Fork(value = 1, jvmArgsAppend = {"-Xms512m", "-Xmx512m"})
@Warmup(iterations = 3, time = 2)
@Measurement(iterations = 5, time = 2)
public class SerializationBenchmark {

  private UserPojo pojo;
  private UserProto.User protoUser;
  private UserAvro avroUser;
  private com.devara.benchmark.thrift.User thriftUser;

  // Protostuff
  private Schema<UserPojo> schema;
  private LinkedBuffer buffer;
  private byte[] protostuffBytes;

  // Kryo
  private Kryo kryo;
  private Output kryoOutput;
  private byte[] kryoBytes;

  // Fury
  private Fury fury;
  private byte[] furyBytes;

  // Protobuf
  private byte[] protoBytes;

  // Jackson (JSON)
  private ObjectMapper objectMapper;
  private byte[] jacksonBytes;

  // MessagePack
  private ObjectMapper msgpackMapper;
  private byte[] msgpackBytes;

  // Avro
  private SpecificDatumWriter<UserAvro> avroWriter;
  private SpecificDatumReader<UserAvro> avroReader;
  private byte[] avroBytes;

  // Thrift
  private TSerializer thriftSerializer;
  private TDeserializer thriftDeserializer;
  private byte[] thriftBytes;

  @Setup(Level.Trial)
  public void setup() throws Exception {
    // 1. Initialize Test Data
    pojo = TestDataFactory.createUserPojo();
    protoUser = TestDataFactory.createProtoUser();
    avroUser = TestDataFactory.createAvroUser();
    thriftUser = TestDataFactory.createThriftUser();

    // 2. Configure Protostuff
    schema = RuntimeSchema.createFrom(UserPojo.class);
    buffer = LinkedBuffer.allocate(4096);
    protostuffBytes = ProtostuffIOUtil.toByteArray(pojo, schema, buffer);
    buffer.clear();

    // 3. Configure Kryo
    kryo = new Kryo();
    kryo.register(UserPojo.class);
    kryo.register(AddressPojo.class);
    kryo.register(OrderPojo.class);
    kryo.register(ArrayList.class);
    kryo.register(HashMap.class);
    kryoOutput = new Output(4096, -1);
    kryo.writeObject(kryoOutput, pojo);
    kryoBytes = kryoOutput.toBytes();
    kryoOutput.reset();

    // 4. Configure Fury
    fury = Fury.builder().withLanguage(Language.JAVA).requireClassRegistration(true).build();
    fury.register(UserPojo.class);
    fury.register(AddressPojo.class);
    fury.register(OrderPojo.class);
    furyBytes = fury.serialize(pojo);

    // 5. Configure Protobuf
    protoBytes = protoUser.toByteArray();

    // 6. Configure Jackson (JSON)
    objectMapper = new ObjectMapper();
    jacksonBytes = objectMapper.writeValueAsBytes(pojo);

    // 7. Configure MessagePack
    msgpackMapper = new ObjectMapper(new MessagePackFactory());
    msgpackBytes = msgpackMapper.writeValueAsBytes(pojo);

    // 8. Configure Avro
    avroWriter = new SpecificDatumWriter<>(UserAvro.class);
    avroReader = new SpecificDatumReader<>(UserAvro.class);
    avroBytes = serializeAvroInternal();

    // 9. Configure Thrift (TCompactProtocol for best size)
    thriftSerializer = new TSerializer(new TCompactProtocol.Factory());
    thriftDeserializer = new TDeserializer(new TCompactProtocol.Factory());
    thriftBytes = thriftSerializer.serialize(thriftUser);
  }

  private byte[] serializeAvroInternal() throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream(512);
    BinaryEncoder encoder = EncoderFactory.get().binaryEncoder(out, null);
    avroWriter.write(avroUser, encoder);
    encoder.flush();
    return out.toByteArray();
  }

  // ==================== SERIALIZATION ====================

  @Benchmark
  public byte[] serializeProtobuf() {
    return protoUser.toByteArray();
  }

  @Benchmark
  public byte[] serializeProtostuff() {
    try {
      return ProtostuffIOUtil.toByteArray(pojo, schema, buffer);
    } finally {
      buffer.clear();
    }
  }

  @Benchmark
  public byte[] serializeKryo() {
    kryoOutput.reset();
    kryo.writeObject(kryoOutput, pojo);
    return kryoOutput.toBytes();
  }

  @Benchmark
  public byte[] serializeFury() {
    return fury.serialize(pojo);
  }

  @Benchmark
  public byte[] serializeJackson() throws IOException {
    return objectMapper.writeValueAsBytes(pojo);
  }

  @Benchmark
  public byte[] serializeMsgpack() throws IOException {
    return msgpackMapper.writeValueAsBytes(pojo);
  }

  @Benchmark
  public byte[] serializeAvro() throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream(512);
    BinaryEncoder encoder = EncoderFactory.get().binaryEncoder(out, null);
    avroWriter.write(avroUser, encoder);
    encoder.flush();
    return out.toByteArray();
  }

  @Benchmark
  public byte[] serializeThrift() throws Exception {
    return thriftSerializer.serialize(thriftUser);
  }

  // ==================== DESERIALIZATION ====================

  @Benchmark
  public UserProto.User deserializeProtobuf() throws Exception {
    return UserProto.User.parseFrom(protoBytes);
  }

  @Benchmark
  public UserPojo deserializeProtostuff() {
    UserPojo parsed = schema.newMessage();
    ProtostuffIOUtil.mergeFrom(protostuffBytes, parsed, schema);
    return parsed;
  }

  @Benchmark
  public UserPojo deserializeKryo() {
    Input input = new Input(kryoBytes);
    return kryo.readObject(input, UserPojo.class);
  }

  @Benchmark
  public Object deserializeFury() {
    return fury.deserialize(furyBytes);
  }

  @Benchmark
  public UserPojo deserializeJackson() throws IOException {
    return objectMapper.readValue(jacksonBytes, UserPojo.class);
  }

  @Benchmark
  public UserPojo deserializeMsgpack() throws IOException {
    return msgpackMapper.readValue(msgpackBytes, UserPojo.class);
  }

  @Benchmark
  public UserAvro deserializeAvro() throws IOException {
    BinaryDecoder decoder = DecoderFactory.get().binaryDecoder(avroBytes, null);
    return avroReader.read(null, decoder);
  }

  @Benchmark
  public com.devara.benchmark.thrift.User deserializeThrift() throws Exception {
    com.devara.benchmark.thrift.User user = new com.devara.benchmark.thrift.User();
    thriftDeserializer.deserialize(user, thriftBytes);
    return user;
  }
}
