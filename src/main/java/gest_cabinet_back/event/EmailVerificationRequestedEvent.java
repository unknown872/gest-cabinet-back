package gest_cabinet_back.event;

public record EmailVerificationRequestedEvent(
        Long userId,
        String email,
        String firstName,
        String token,
        boolean passwordSetupRequired) {
}
