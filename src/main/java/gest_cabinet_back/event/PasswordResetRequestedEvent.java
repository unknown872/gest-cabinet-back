package gest_cabinet_back.event;

public record PasswordResetRequestedEvent(Long userId, String email, String firstName, String token) {
}
