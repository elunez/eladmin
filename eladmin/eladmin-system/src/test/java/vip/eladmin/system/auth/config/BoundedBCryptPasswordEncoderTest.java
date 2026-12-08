package vip.eladmin.system.auth.config;

import vip.eladmin.common.exception.BadRequestException;
import org.junit.jupiter.api.Test;
import java.util.Collections;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BoundedBCryptPasswordEncoderTest {

    private final BoundedBCryptPasswordEncoder encoder = new BoundedBCryptPasswordEncoder();

    @Test
    void rejectsPasswordsOverTheUtf8ByteLimit() {
        String password = String.join("", Collections.nCopies(24, "密"));
        String hash = encoder.encode(password);

        assertTrue(encoder.matches(password, hash));
        assertFalse(encoder.matches(password + "a", hash));
        assertThrows(BadRequestException.class, () -> encoder.encode(password + "a"));
    }
}
