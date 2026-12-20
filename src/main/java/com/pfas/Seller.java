package com.pfas;

import jakarta.persistence.*;

@Entity
@DiscriminatorValue("SELLER")
public class Seller extends Person {

    public Seller() {
        super();
    }

    public Seller(String fullName, String phone) {
        super(fullName, phone);
    }
}
