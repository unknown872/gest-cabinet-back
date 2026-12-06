package gest_cabinet_back.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class FichierResultatDTO {
    private byte[] contenu;
    private String nomFichier;
    private String contentType;
}
