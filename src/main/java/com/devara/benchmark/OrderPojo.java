package com.devara.benchmark;

import java.io.Serializable;

public class OrderPojo implements Serializable {
  private String orderId;
  private String product;
  private int quantity;
  private double price;
  private boolean shipped;

  public OrderPojo() {}

  // --- Getters and Setters ---
  public String getOrderId() { return orderId; }
  public void setOrderId(String orderId) { this.orderId = orderId; }
  public String getProduct() { return product; }
  public void setProduct(String product) { this.product = product; }
  public int getQuantity() { return quantity; }
  public void setQuantity(int quantity) { this.quantity = quantity; }
  public double getPrice() { return price; }
  public void setPrice(double price) { this.price = price; }
  public boolean isShipped() { return shipped; }
  public void setShipped(boolean shipped) { this.shipped = shipped; }
}

