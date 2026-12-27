package enit.auth.api.dto;

public class JetonsResponse {
    public String accessToken;
    /** absent pour un service, qui redemande un jeton avec son secret */
    public String refreshToken;
    public String tokenType = "Bearer";
    /** duree de vie de accessToken, en secondes */
    public long expiresIn;
}
