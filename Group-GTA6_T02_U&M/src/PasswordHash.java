import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * PasswordHash turns a password into a safe ONE-WAY hash, so data/users.txt
 * never stores a real password again.
 *
 * How it works (PBKDF2 - a standard password-hashing algorithm):
 * 1. A random 16-byte "salt" is made for every password, so two people with
 *    the same password still get different hashes, and ready-made hash
 *    tables from the internet cannot be used against the file.
 * 2. The password + salt are stretched through 64 000 rounds of HMAC-SHA256,
 *    which makes guessing millions of passwords by brute force slow.
 * 3. The result is stored as one text value:
 *       PBKDF2$iterations$saltBase64$hashBase64
 *
 * A hash cannot be turned back into the password. To check a login, the same
 * calculation is run again with the same salt and the two hashes are compared.
 * No javax.crypto knowledge is needed to use this class: call hash() when
 * saving and matches() when checking.
 */
public class PasswordHash {
    /** Number of PBKDF2 rounds (higher = slower to attack, a bit slower to log in). */
    public static final int ITERATIONS = 64000;
    /** Length of the random salt in bytes. */
    public static final int SALT_BYTES = 16;
    /** Length of the resulting hash in bits. */
    public static final int HASH_BITS = 256;
    /** Prefix that marks a hashed value in users.txt. */
    public static final String PREFIX = "PBKDF2";

    /** Returns the hashed form of a password (never store the plain password). */
    public static String hash(String password) {
        byte[] salt = new byte[SALT_BYTES];
        new SecureRandom().nextBytes(salt);
        byte[] derived = pbkdf2(password == null ? "" : password, salt, ITERATIONS);
        return PREFIX + "$" + ITERATIONS + "$"
                + Base64.getEncoder().encodeToString(salt) + "$"
                + Base64.getEncoder().encodeToString(derived);
    }

    /** True when the typed password matches the stored hash (or legacy plain value). */
    public static boolean matches(String typed, String stored) {
        if (stored == null || typed == null) {
            return false;
        }
        if (!isHashed(stored)) {
            return stored.equals(typed);        // legacy plain-text line (upgraded at load)
        }
        try {
            String[] p = stored.split("\\$");
            int iterations = Integer.parseInt(p[1]);
            byte[] salt = Base64.getDecoder().decode(p[2]);
            byte[] expected = Base64.getDecoder().decode(p[3]);
            byte[] actual = pbkdf2(typed, salt, iterations);
            return MessageDigest.isEqual(expected, actual);   // constant-time compare
        } catch (RuntimeException e) {
            return false;                        // damaged line -> refuse the login
        }
    }

    /** True when a stored value is already a PBKDF2 hash (not a plain password). */
    public static boolean isHashed(String stored) {
        return stored != null && stored.startsWith(PREFIX + "$");
    }

    /** The PBKDF2 calculation itself (password-based key derivation). */
    private static byte[] pbkdf2(String password, byte[] salt, int iterations) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iterations, HASH_BITS);
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return factory.generateSecret(spec).getEncoded();
        } catch (Exception e) {
            throw new IllegalStateException("Password hashing is not available: " + e.getMessage());
        }
    }
}
