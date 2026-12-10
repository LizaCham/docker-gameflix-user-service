package com.gameflix.userservice.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

/**
 * USERS table from the Module 3 ERD.
 * user_id (PK), email (AK -> unique constraint), password_hash, display_name,
 * subscription_tier, created_at.
 */
@Entity
@Table(
        name = "users",
        // Email uniqueness is enforced by the DATABASE, not just an app-side check.
        uniqueConstraints = @UniqueConstraint(name = User.EMAIL_UNIQUE_CONSTRAINT, columnNames = "email")
)
public class User{

    public static final String EMAIL_UNIQUE_CONSTRAINT = "uk_users_email";
    public static final String DEFAULT_TIER = "FREE"; // placeholder until the business model is decided

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Long id;

    @Column(name = "email", nullable = false, length = 255)
    private String email;

    // Sized for the HASH, not the password: {bcrypt}-prefixed hashes are 68 chars,
    // Argon2id ~100. VARCHAR(60) would silently truncate and break every login.
    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "display_name", nullable = false, length = 100)
    private String displayName;

    @Column(name = "subscription_tier", nullable = false, length = 20)
    private String subscriptionTier;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected User() {
        // for JPA
    }

    public User(String email, String passwordHash, String displayName){
        this.email = email;
        this.passwordHash = passwordHash;
        this.displayName = displayName;
        this.subscriptionTier = DEFAULT_TIER;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (subscriptionTier == null) {
            subscriptionTier = DEFAULT_TIER;
        }
    }

    public Long getId() 
        {return id;}
    public String getEmail() 
        {return email;}
    public String getPasswordHash() 
        {return passwordHash;}
    public String getDisplayName() 
        {return displayName;}
    public String getSubscriptionTier()
        {return subscriptionTier;}
    public LocalDateTime getCreatedAt() 
        {return createdAt;}

    // Deliberately no toString() that includes passwordHash, so it can't end up in a log.
    @Override
    public String toString(){
        return "User{id=" + id + ", displayName='" + displayName + "'}";
    }
}
