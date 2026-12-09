package com.nbagm.config;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nbagm.entity.Role;
import com.nbagm.entity.User;
import com.nbagm.repository.UserRepository;
import org.junit.jupiter.api.Test;
import java.util.Optional;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import static org.assertj.core.api.Assertions.assertThat;

class AdminAccountInitializerTest {
    private final UserRepository repository = mock(UserRepository.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @Test
    void createsAdminOnlyWhenPasswordIsGiven() {
        new AdminAccountInitializer(repository, encoder, "admin", "").run(null);
        verify(repository, never()).save(any());

        new AdminAccountInitializer(repository, encoder, "admin", "admin-pass-123").run(null);
        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getRole()).isEqualTo(Role.ADMIN);
        assertThat(encoder.matches("admin-pass-123", saved.getValue().getPassword())).isTrue();
    }

    @Test
    void doesNotOverwriteExistingAccount() {
        when(repository.findByUsername("admin")).thenReturn(Optional.of(new User("admin", "hash", Role.USER)));
        new AdminAccountInitializer(repository, encoder, "admin", "admin-pass-123").run(null);
        verify(repository, never()).save(any());
    }
}
