package gest_cabinet_back.dto;

import gest_cabinet_back.model.TypeDocument;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DocumentMedicalResponseDTO {

    private Long id;
    private String titre;
    private TypeDocument typeDocument;
    private LocalDateTime dateTeleversement;
    private String description;
    private String urlTelechargement;
}
