package gest_cabinet_back.dto;

import gest_cabinet_back.model.DisponibiliteMedecin;
import gest_cabinet_back.model.Medecin;
import gest_cabinet_back.model.Specialite;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record MedecinResponseDTO(
        Long id,
        String nom,
        String prenom,
        String email,
        String telephone,
        String codeMedecin,
        boolean actif,
        List<SpecialiteResponse> specialites,
        List<DisponibiliteResponse> disponibilites) {

    public static MedecinResponseDTO from(Medecin medecin) {
        return new MedecinResponseDTO(
                medecin.getId(),
                medecin.getNom(),
                medecin.getPrenom(),
                medecin.getEmail(),
                medecin.getTelephone(),
                medecin.getCodeMedecin(),
                medecin.isActif(),
                medecin.getSpecialites().stream()
                        .map(SpecialiteResponse::from)
                        .toList(),
                medecin.getDisponibilites().stream()
                        .map(DisponibiliteResponse::from)
                        .toList()
        );
    }

    public record SpecialiteResponse(Long id, String code, String libelle, String description) {
        private static SpecialiteResponse from(Specialite specialite) {
            return new SpecialiteResponse(
                    specialite.getId(),
                    specialite.getCode(),
                    specialite.getLibelle(),
                    specialite.getDescription()
            );
        }
    }

    public record DisponibiliteResponse(
            Long id,
            LocalDate dateJour,
            LocalTime heureDebut,
            LocalTime heureFin,
            Integer dureeCreneauMinutes) {
        private static DisponibiliteResponse from(DisponibiliteMedecin disponibilite) {
            return new DisponibiliteResponse(
                    disponibilite.getId(),
                    disponibilite.getDateJour(),
                    disponibilite.getHeureDebut(),
                    disponibilite.getHeureFin(),
                    disponibilite.getDureeCreneauMinutes()
            );
        }
    }
}
