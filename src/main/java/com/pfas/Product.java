package com.pfas;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;

@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private String name;
    private double price;
    private int quantity;

    @ManyToOne
    @JoinColumn(name = "store_id")
    private Store store;

    public Product() {
    }

    public Product(String name, double price, int quantity, Store store) {
        this.name = name;
        this.price = price;
        this.quantity = quantity;
        this.store = store;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public double getPrice() {
        return price;
    }

    public void setPrice(double price) {
        this.price = price;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public Store getStore() {
        return store;
    }

    public void setStore(Store store) {
        this.store = store;
    }

    /** Цена одной единицы в прейскуранте и на экране. */
    public BigDecimal getRoundedPrice() {
        return BigDecimal.valueOf(price).setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal getStockValue() {
        return getRoundedPrice().multiply(BigDecimal.valueOf(quantity));
    }
}
