package vbs.com.expensetracker.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.*;

public record RegisterRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Email @Size(max = 254) String email,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        @NotBlank @Size(min = 12, max = 72) String password) {
    // Records normally print all fields. Never include credentials in diagnostic output.
    @Override
    public String toString() { return "RegisterRequest[credentials redacted]"; }
}
