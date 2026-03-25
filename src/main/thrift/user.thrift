namespace java com.devara.benchmark.thrift

struct Address {
    1: string street,
    2: string city,
    3: string state,
    4: string zipCode,
    5: string country
}

struct Order {
    1: string orderId,
    2: string product,
    3: i32 quantity,
    4: double price,
    5: bool shipped
}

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

