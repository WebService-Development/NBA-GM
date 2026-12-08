package com.nbagm.config;

import com.nbagm.entity.Role;
import com.nbagm.entity.User;
import com.nbagm.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// NBA_ADMIN_PASSWORD가 있을 때만, 같은 아이디가 없으면 관리자 계정을 만든다
@Component
public class AdminAccountInitializer implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(AdminAccountInitializer.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String username;
    private final String password;

    public AdminAccountInitializer(UserRepository userRepository, PasswordEncoder passwordEncoder,
                                   @Value("${app.admin.username}") String username,
                                   @Value("${app.admin.password}") String password) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.username = username;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (password == null || password.isBlank()) {
            return;
        }
        var existing = userRepository.findByUsername(username);
        if (existing.isPresent()) {
            if (existing.get().getRole() != Role.ADMIN) {
                log.warn("관리자 아이디 {}가 일반 계정으로 이미 있어 관리자 계정을 만들지 않았습니다.", username);
            }
            return;
        }
        userRepository.save(new User(username, passwordEncoder.encode(password), Role.ADMIN));
        log.info("관리자 계정을 만들었습니다: {}", username);
    }
}
