package bank.cbao.ms_simulateur_credit.exception;

public class SimulationDejaPartageException extends RuntimeException {

    public SimulationDejaPartageException(String email) {
        super("Cette simulation a déjà été envoyée à " + email
                + " dans les dernières 24 heures.");
    }
}
