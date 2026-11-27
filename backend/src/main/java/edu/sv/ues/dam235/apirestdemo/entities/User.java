package edu.sv.ues.dam235.apirestdemo.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Data;

@Data
@Entity
@Table(name = "medichart_users",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_medichart_users_email", columnNames = "email"),
                @UniqueConstraint(name = "uk_medichart_users_code", columnNames = "code")
        })
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(length = 150)
    private String fullName;

    @Column(length = 190, nullable = false)
    private String email;

    @Column(length = 255, nullable = false)
    private String password;

    @Column(length = 30, nullable = false)
    private String role;

    @Column(length = 30)
    private String phone;

    @Column(length = 10)
    private String sex;

    @Column(length = 30)
    private String birthDate;

    @Column(length = 50)
    private String code;

    @Column(length = 10)
    private String bloodType;

    @Column(length = 150)
    private String specialty;

    @Column(length = 150)
    private String institution;

    @Column(length = 255)
    private String address;

    @Column(length = 500)
    private String services;

    private Boolean active;
}
