package gest_cabinet_back.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DossierMedicalResponseDTO {

    private Long id;
    private String numeroDossier;
    private LocalDateTime dateCreation;
    private String groupeSanguin;
    private String antecedents;
    private String allergies;
    private String traitementsEnCours;
    private Long patientId;
    private String codePatient;
    private String nomPatient;
    private String prenomPatient;
}
