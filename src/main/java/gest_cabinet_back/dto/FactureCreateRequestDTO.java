package gest_cabinet_back.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class FactureCreateRequestDTO {

    @NotNull(message = "L'identifiant de la consultation est obligatoire.")
    private Long consultationId;

    @Valid
    private List<LigneFactureRequestDTO> lignes;
}
