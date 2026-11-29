import com.example.tcms.config.PasswordConfig;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;

public class PasswordHashingTest {
    private final PasswordEncoder encoder=new PasswordConfig().passwordEncoder();

    @Test
    void hash_isNeverThePlainPassword_andStartsWithAlgorithmId() {
        String hash=encoder.encode("secret1");

        assertFalse(hash.contains("secret1"));
        assertTrue(hash.startsWith("{bcrypt}$2a$10$"));
    }

    @Test
    void samePassword_givesDifferentHashes_becauseOfTheSalt() {
        String first = encoder.encode("secret1");
        String second = encoder.encode("secret1");

        assertNotEquals(first, second);
        assertTrue(encoder.matches("secret1", first));
        assertTrue(encoder.matches("secret1", second));
    }

    @Test
    void wrongPassword_doesNotMatch() {
        String hash = encoder.encode("secret1");

        assertFalse(encoder.matches("Secret1", hash));
    }

    @Test
    void oldPlainTextRow_markedNoop_stillMatches_andNeedsUpgrade() {
        String oldRow = "{noop}secret1";

        assertTrue(encoder.matches("secret1", oldRow));
        assertTrue(encoder.upgradeEncoding(oldRow));
        assertFalse(encoder.upgradeEncoding(encoder.encode("secret1")));
    }

}
