package com.nbagm.auth;

import java.nio.charset.StandardCharsets;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;

public class AccountPasswordEncoder implements PasswordEncoder {
    static final String LEGACY_PREFIX = "{legacy-pbkdf2}";
    private final PasswordEncoder bcrypt = new BCryptPasswordEncoder();
    private final PasswordEncoder legacy = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();

    public static boolean fitsBcrypt(CharSequence password) {
        return password.toString().getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    @Override
    public String encode(CharSequence password) {
        return bcrypt.encode(password);
    }

    @Override
    public boolean matches(CharSequence password, String hash) {
        if (hash.startsWith(LEGACY_PREFIX)) {
            return legacy.matches(password, hash.substring(LEGACY_PREFIX.length()));
        }
        return fitsBcrypt(password) && bcrypt.matches(password, hash);
    }
}
