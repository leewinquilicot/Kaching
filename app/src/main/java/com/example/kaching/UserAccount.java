package com.example.kaching;

public class UserAccount {
    private final String id;
    private final String name;
    private final String email;
    private final String initials;
    private String role; // "Admin" or "Employee"
    private boolean active;

    public UserAccount(String id, String name, String email, String initials, String role, boolean active) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.initials = initials;
        this.role = role;
        this.active = active;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getInitials() {
        return initials;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
