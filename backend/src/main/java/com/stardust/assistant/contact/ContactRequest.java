package com.stardust.assistant.contact;

import lombok.Data;

@Data
public class ContactRequest {
    private String name;
    private String email;
    private String phone;
    private int priority = 3;
    private String role;
    private String relationship;
    private String tags;
    private Boolean active;
    private Boolean starred;
}
