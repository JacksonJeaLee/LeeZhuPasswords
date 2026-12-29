public interface LeeZhuIntFace {

    // NIST SP 800-63B: require at least 8 characters and allow at least 64
    int MIN_LENGTH = 8;
    int MAX_LENGTH = 64;

    // 0 (very weak) to 4 (strong)
    int determineStrength() throws LeeZhuPasswordFormatException;

    boolean minRequirements();

    // log10 of the number of guesses an attacker would need
    double estimateGuesses();
}
