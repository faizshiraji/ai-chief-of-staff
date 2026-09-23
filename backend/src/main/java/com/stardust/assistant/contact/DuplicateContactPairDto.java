package com.stardust.assistant.contact;

import lombok.Data;

@Data
public class DuplicateContactPairDto {
    private Contact emailOnly;
    private Contact phoneOnly;
    private String normalizedName;
    private String reason;
}
