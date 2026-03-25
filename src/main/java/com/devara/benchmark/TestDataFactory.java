package com.devara.benchmark;

import com.devara.benchmark.avro.AddressAvro;
import com.devara.benchmark.avro.OrderAvro;
import com.devara.benchmark.avro.UserAvro;
import com.devara.benchmark.proto.UserProto;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Factory for building identical test data across POJO, Protobuf, Avro, and Thrift representations.
 */
public final class TestDataFactory {

  private TestDataFactory() {}

  public static UserPojo createUserPojo() {
    // Address (nested POJO)
    AddressPojo address = new AddressPojo();
    address.setStreet("123 Main Street");
    address.setCity("Springfield");
    address.setState("IL");
    address.setZipCode("62704");
    address.setCountry("US");

    // Orders (list of nested POJOs)
    List<OrderPojo> orders = new ArrayList<>();
    for (int i = 1; i <= 3; i++) {
      OrderPojo order = new OrderPojo();
      order.setOrderId("ORD-" + (1000 + i));
      order.setProduct("Product " + i);
      order.setQuantity(i * 2);
      order.setPrice(19.99 * i);
      order.setShipped(i % 2 == 0);
      orders.add(order);
    }

    // Tags (list of strings)
    List<String> tags = new ArrayList<>(List.of("premium", "early-adopter", "verified", "newsletter"));

    // Metadata (map of string -> string)
    Map<String, String> metadata = new HashMap<>();
    metadata.put("signup_source", "organic");
    metadata.put("referral_code", "REF-42X");
    metadata.put("locale", "en_US");
    metadata.put("theme", "dark");

    // Root user
    UserPojo pojo = new UserPojo();
    pojo.setId(12345);
    pojo.setName("John Doe");
    pojo.setEmail("john.doe@example.com");
    pojo.setActive(true);
    pojo.setAddress(address);
    pojo.setOrders(orders);
    pojo.setTags(tags);
    pojo.setMetadata(metadata);
    return pojo;
  }

  public static UserProto.User createProtoUser() {
    UserProto.Address address = UserProto.Address.newBuilder()
        .setStreet("123 Main Street")
        .setCity("Springfield")
        .setState("IL")
        .setZipCode("62704")
        .setCountry("US")
        .build();

    List<UserProto.Order> orders = new ArrayList<>();
    for (int i = 1; i <= 3; i++) {
      orders.add(UserProto.Order.newBuilder()
          .setOrderId("ORD-" + (1000 + i))
          .setProduct("Product " + i)
          .setQuantity(i * 2)
          .setPrice(19.99 * i)
          .setShipped(i % 2 == 0)
          .build());
    }

    return UserProto.User.newBuilder()
        .setId(12345)
        .setName("John Doe")
        .setEmail("john.doe@example.com")
        .setIsActive(true)
        .setAddress(address)
        .addAllOrders(orders)
        .addAllTags(List.of("premium", "early-adopter", "verified", "newsletter"))
        .putAllMetadata(Map.of(
            "signup_source", "organic",
            "referral_code", "REF-42X",
            "locale", "en_US",
            "theme", "dark"))
        .build();
  }

  public static UserAvro createAvroUser() {
    AddressAvro address = AddressAvro.newBuilder()
        .setStreet("123 Main Street")
        .setCity("Springfield")
        .setState("IL")
        .setZipCode("62704")
        .setCountry("US")
        .build();

    List<OrderAvro> orders = new ArrayList<>();
    for (int i = 1; i <= 3; i++) {
      orders.add(OrderAvro.newBuilder()
          .setOrderId("ORD-" + (1000 + i))
          .setProduct("Product " + i)
          .setQuantity(i * 2)
          .setPrice(19.99 * i)
          .setShipped(i % 2 == 0)
          .build());
    }

    return UserAvro.newBuilder()
        .setId(12345)
        .setName("John Doe")
        .setEmail("john.doe@example.com")
        .setIsActive(true)
        .setAddress(address)
        .setOrders(orders)
        .setTags(List.of("premium", "early-adopter", "verified", "newsletter"))
        .setMetadata(Map.of(
            "signup_source", "organic",
            "referral_code", "REF-42X",
            "locale", "en_US",
            "theme", "dark"))
        .build();
  }

  public static com.devara.benchmark.thrift.User createThriftUser() {
    com.devara.benchmark.thrift.Address address = new com.devara.benchmark.thrift.Address();
    address.setStreet("123 Main Street");
    address.setCity("Springfield");
    address.setState("IL");
    address.setZipCode("62704");
    address.setCountry("US");

    List<com.devara.benchmark.thrift.Order> orders = new ArrayList<>();
    for (int i = 1; i <= 3; i++) {
      com.devara.benchmark.thrift.Order order = new com.devara.benchmark.thrift.Order();
      order.setOrderId("ORD-" + (1000 + i));
      order.setProduct("Product " + i);
      order.setQuantity(i * 2);
      order.setPrice(19.99 * i);
      order.setShipped(i % 2 == 0);
      orders.add(order);
    }

    Map<String, String> metadata = new HashMap<>();
    metadata.put("signup_source", "organic");
    metadata.put("referral_code", "REF-42X");
    metadata.put("locale", "en_US");
    metadata.put("theme", "dark");

    com.devara.benchmark.thrift.User user = new com.devara.benchmark.thrift.User();
    user.setId(12345);
    user.setName("John Doe");
    user.setEmail("john.doe@example.com");
    user.setIsActive(true);
    user.setAddress(address);
    user.setOrders(orders);
    user.setTags(List.of("premium", "early-adopter", "verified", "newsletter"));
    user.setMetadata(metadata);
    return user;
  }
}
