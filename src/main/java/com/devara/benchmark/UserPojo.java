package com.devara.benchmark;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

public class UserPojo implements Serializable {
  private int id;
  private String name;
  private String email;
  private boolean isActive;
  private AddressPojo address;
  private List<OrderPojo> orders;
  private List<String> tags;
  private Map<String, String> metadata;

  public UserPojo() {} // Required by Kryo and others

  // --- Getters and Setters ---
  public int getId() { return id; }
  public void setId(int id) { this.id = id; }
  public String getName() { return name; }
  public void setName(String name) { this.name = name; }
  public String getEmail() { return email; }
  public void setEmail(String email) { this.email = email; }
  public boolean isActive() { return isActive; }
  public void setActive(boolean active) { isActive = active; }
  public AddressPojo getAddress() { return address; }
  public void setAddress(AddressPojo address) { this.address = address; }
  public List<OrderPojo> getOrders() { return orders; }
  public void setOrders(List<OrderPojo> orders) { this.orders = orders; }
  public List<String> getTags() { return tags; }
  public void setTags(List<String> tags) { this.tags = tags; }
  public Map<String, String> getMetadata() { return metadata; }
  public void setMetadata(Map<String, String> metadata) { this.metadata = metadata; }
}
