import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Rates passwords by how many guesses it would take to crack them, the approach used by zxcvbn.
 * There are no "must have a symbol" rules, since NIST SP 800-63B recommends against them: length
 * helps, while common words, repeats, sequences, keyboard runs and dates do not.
 *
 * All guess counts are stored as log10, so multiplying guesses means adding them here.
 */
public class LeeZhuPasswords implements LeeZhuIntFace {
    private static final int GENERATED_LENGTH = 16;
    // Characters that look alike (0/O, 1/l/I) are left out
    private static final String LOWER = "abcdefghijkmnopqrstuvwxyz";
    private static final String UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String DIGITS = "23456789";
    private static final String SYMBOLS = "!@#$%^&*-_=+?";
    private static final SecureRandom RANDOM = new SecureRandom();

    private static final String[] KEYBOARD_RUNS = {
        "`1234567890-=", "~!@#$%^&*()_+", "qwertyuiop[]\\", "asdfghjkl;'", "zxcvbnm,./",
        "1qaz2wsx3edc4rfv5tgb6yhn7ujm8ik,9ol.0p;/"
    };
    // day/month/year in any order, with or without separators
    private static final String DATE =
        "\\d{1,2}([-/._ ]?)\\d{1,2}\\1(\\d{2}|(19|20)\\d{2})|(19|20)\\d{2}([-/._ ]?)\\d{1,2}\\5\\d{1,2}";

    // word -> how common it is (1 is the most common)
    private static final Map<String, Integer> COMMON_WORDS = new HashMap<>();
    private static int longestWord = 0;

    static {
        InputStream file = LeeZhuPasswords.class.getResourceAsStream("/common-words.txt");
        if (file == null) {
            throw new IllegalStateException("common-words.txt is missing, it should be next to the class files");
        }
        try (BufferedReader in = new BufferedReader(new InputStreamReader(file, StandardCharsets.UTF_8))) {
            String word;
            while ((word = in.readLine()) != null) {
                COMMON_WORDS.putIfAbsent(word, COMMON_WORDS.size() + 1);
                longestWord = Math.max(longestWord, word.length());
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not read common-words.txt", e);
        }
    }

    private String password;

    public LeeZhuPasswords() {
        password = "";
    }

    public LeeZhuPasswords(String password) {
        this.password = password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public int determineStrength() throws LeeZhuPasswordFormatException {
        if (!minRequirements()) {
            throw new LeeZhuPasswordFormatException(password.length() < MIN_LENGTH ? "Too short" : "Too long");
        }
        // The same cutoffs as zxcvbn
        double guesses = estimateGuesses();
        if (guesses < 3) {
            return 0; // very weak
        } else if (guesses < 6) {
            return 1; // weak
        } else if (guesses < 8.01) {
            return 2; // fair
        } else if (guesses < 10.01) {
            return 3; // good
        }
        return 4; // strong
    }

    public boolean minRequirements() {
        return password.length() >= MIN_LENGTH && password.length() <= MAX_LENGTH;
    }

    public double estimateGuesses() {
        return guessesFor(password, new HashMap<>());
    }

    /** Makes a random password that has a lowercase letter, uppercase letter, digit and symbol. */
    public static String generatePassword() {
        String all = LOWER + UPPER + DIGITS + SYMBOLS;
        String result;
        do {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < GENERATED_LENGTH; i++) {
                sb.append(all.charAt(RANDOM.nextInt(all.length())));
            }
            result = sb.toString();
        } while (!containsAny(result, LOWER) || !containsAny(result, UPPER)
                || !containsAny(result, DIGITS) || !containsAny(result, SYMBOLS));
        return result;
    }

    private static boolean containsAny(String text, String chars) {
        return text.chars().anyMatch(c -> chars.indexOf(c) >= 0);
    }

    // Splits the text into pieces in the way that is easiest to guess.
    // best[i] is the fewest guesses needed for the first i characters.
    private static double guessesFor(String text, Map<String, Double> done) {
        Double known = done.get(text);
        if (known != null) {
            return known;
        }
        double[] best = new double[text.length() + 1];
        Arrays.fill(best, Double.MAX_VALUE);
        best[0] = 0;
        for (int start = 0; start < text.length(); start++) {
            // A character that fits no pattern takes about 10 guesses
            best[start + 1] = Math.min(best[start + 1], best[start] + 1);

            for (int end = start + 3; end <= text.length(); end++) {
                double guesses = patternGuesses(text.substring(start, end));
                best[end] = Math.min(best[end], best[start] + guesses);
            }

            // Repeats such as "aaaa" or "abcabc" cost one block times the number of copies
            for (int size = 1; start + size * 2 <= text.length(); size++) {
                String block = text.substring(start, start + size);
                int copies = 1;
                while (text.startsWith(block, start + size * copies)) {
                    copies++;
                    int end = start + size * copies;
                    double guesses = guessesFor(block, done) + Math.log10(copies);
                    best[end] = Math.min(best[end], best[start] + guesses);
                }
            }
        }
        done.put(text, best[text.length()]);
        return best[text.length()];
    }

    // Fewest guesses if the whole piece is one known pattern, otherwise MAX_VALUE
    private static double patternGuesses(String piece) {
        double guesses = Math.min(wordGuesses(piece), Math.min(sequenceGuesses(piece), keyboardGuesses(piece)));
        if (piece.matches("(19|20)\\d{2}")) {
            guesses = Math.min(guesses, 2); // a year
        } else if (piece.length() >= 6 && piece.length() <= 10 && piece.matches(DATE)) {
            guesses = Math.min(guesses, Math.log10(365 * 100));
        }
        return guesses;
    }

    // Common words, including Capitalized, r3v3rs3d and l33t versions
    private static double wordGuesses(String piece) {
        if (piece.length() > longestWord) {
            return Double.MAX_VALUE;
        }
        String lower = piece.toLowerCase();
        String leet = lower.replace('4', 'a').replace('@', 'a').replace('3', 'e').replace('0', 'o')
                .replace('$', 's').replace('5', 's').replace('7', 't').replace('+', 't');
        String[] versions = {
            lower,
            leet.replace('1', 'i').replace('!', 'i'),
            leet.replace('1', 'l').replace('!', 'l')
        };

        double guesses = Double.MAX_VALUE;
        for (String version : versions) {
            String reversed = new StringBuilder(version).reverse().toString();
            double leetCost = version.equals(lower) ? 0 : Math.log10(2);
            Integer rank = COMMON_WORDS.get(version);
            if (rank != null) {
                guesses = Math.min(guesses, Math.log10(rank) + leetCost);
            }
            rank = COMMON_WORDS.get(reversed);
            if (rank != null) {
                guesses = Math.min(guesses, Math.log10(rank) + leetCost + Math.log10(2));
            }
        }
        if (guesses == Double.MAX_VALUE) {
            return guesses;
        }
        return Math.max(guesses + capitalGuesses(piece), Math.log10(50));
    }

    private static double capitalGuesses(String piece) {
        int upper = 0, letters = 0;
        for (char c : piece.toCharArray()) {
            if (Character.isLetter(c)) {
                letters++;
                if (Character.isUpperCase(c)) {
                    upper++;
                }
            }
        }
        if (upper == 0) {
            return 0;
        }
        boolean oneAtAnEnd = upper == 1 && (Character.isUpperCase(piece.charAt(0))
                || Character.isUpperCase(piece.charAt(piece.length() - 1)));
        if (oneAtAnEnd || upper == letters) {
            return Math.log10(2); // the first things attackers try
        }
        // Number of ways to pick up to that many letters to capitalize
        double ways = 0, choose = 1;
        for (int i = 1; i <= Math.min(upper, letters - upper); i++) {
            choose = choose * (letters - i + 1) / i;
            ways += choose;
        }
        return Math.log10(ways);
    }

    // abcd, 4321, ...
    private static double sequenceGuesses(String piece) {
        int step = piece.charAt(1) - piece.charAt(0);
        if (step != 1 && step != -1) {
            return Double.MAX_VALUE;
        }
        for (int i = 0; i < piece.length(); i++) {
            if (!Character.isLetterOrDigit(piece.charAt(i))
                    || (i > 0 && piece.charAt(i) - piece.charAt(i - 1) != step)) {
                return Double.MAX_VALUE;
            }
        }
        char first = piece.charAt(0);
        int starts = "aAzZ019".indexOf(first) >= 0 ? 4 : Character.isDigit(first) ? 10 : 26;
        return Math.max(Math.log10(starts * piece.length() * (step == 1 ? 1 : 2)), Math.log10(50));
    }

    // qwerty, lkjh, 1qaz2wsx, ...
    private static double keyboardGuesses(String piece) {
        String lower = piece.toLowerCase();
        String reversed = new StringBuilder(lower).reverse().toString();
        for (String run : KEYBOARD_RUNS) {
            if (run.contains(lower) || run.contains(reversed)) {
                return Math.log10(100 * piece.length()) + capitalGuesses(piece);
            }
        }
        return Double.MAX_VALUE;
    }
}
