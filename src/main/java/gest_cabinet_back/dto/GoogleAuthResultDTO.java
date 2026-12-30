package gest_cabinet_back.dto;
import gest_cabinet_back.model.Role;
public record GoogleAuthResultDTO(boolean profileRequired, String email, String nom, String prenom, String token, Role role) {}
