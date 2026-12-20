package com.pfas;

import jakarta.persistence.*;

@Entity
@Table(name = "stores")
public class Store {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private String address;
    private String specialization;

    @ManyToOne(optional = false)
    @JoinColumn(name = "director_id", nullable = false)
    private Person director;

    public Store() {
    }

    public Store(String address, String specialization, Person director) {
        this.address = address;
        this.specialization = specialization;
        this.director = director;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getSpecialization() {
        return specialization;
    }

    public void setSpecialization(String specialization) {
        this.specialization = specialization;
    }

    public Person getDirector() {
        return director;
    }

    public void setDirector(Person director) {
        this.director = director;
    }

    @Override
    public String toString() {
        return address + " — " + specialization + " (№" + id + ")";
    }
}
