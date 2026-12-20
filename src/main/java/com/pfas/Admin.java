package com.pfas;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

@Entity
@DiscriminatorValue("ADMIN")
public class Admin extends Person {

    public Admin() {
        super();
    }

    public Admin(String fullName) {
        super(fullName, "");
    }

    public Admin(String fullName, String phone) {
        super(fullName, phone);
    }
}
