package bank.cbao.ms_simulateur_credit.exception;

public class LimiteEnvoisAtteintException extends RuntimeException {

    private final String email;

    public LimiteEnvoisAtteintException(String email) {
        super("Limite d'envoi atteinte pour l'adresse " + email
                + ". Veuillez réessayer dans une heure.");
        this.email = email;
    }

    public String getEmail() {
        return email;
    }
}
