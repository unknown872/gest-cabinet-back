package gest_cabinet_back.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class EmailVerificationConfirmDTO {

    @NotBlank(message = "Le jeton de confirmation est obligatoire.")
    private String token;
}
