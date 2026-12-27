package enit.auth.domain;

public enum Role {
    /** le client qui reserve des tours */
    CLIENT,
    /** gere les stocks et les comptes de paiement */
    ADMIN,
    /** un microservice de TripFlow (jamais une personne) */
    SERVICE
}
