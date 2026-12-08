package com.nbagm.service;

import com.nbagm.dto.LoginRequest;
import com.nbagm.dto.SignupRequest;
import com.nbagm.dto.UserResponse;
import com.nbagm.entity.Role;
import com.nbagm.entity.User;
import com.nbagm.exception.NotFoundException;
import com.nbagm.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final SecurityContextHolderStrategy contextHolder = SecurityContextHolder.getContextHolderStrategy();
    private final String adminUsername;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       SecurityContextRepository securityContextRepository,
                       @Value("${app.admin.username}") String adminUsername) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.adminUsername = adminUsername;
    }

    @Transactional
    public UserResponse signup(SignupRequest request) {
        // 관리자 아이디는 미리 가입해서 선점할 수 없게 막는다
        if (request.username().equalsIgnoreCase(adminUsername) || userRepository.existsByUsername(request.username())) {
            throw duplicate();
        }
        // 가입은 항상 일반 사용자. 관리자는 AdminAccountInitializer로만 만든다.
        User user = new User(request.username(), passwordEncoder.encode(request.password()), Role.USER);
        try {
            return UserResponse.from(userRepository.saveAndFlush(user));
        } catch (DataIntegrityViolationException e) {
            // 같은 아이디로 동시에 가입하면 위 검사를 둘 다 통과할 수 있어 DB unique 제약으로 한 번 더 막는다
            throw duplicate();
        }
    }

    private static ResponseStatusException duplicate() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "이미 사용 중인 아이디입니다.");
    }

    public UserResponse login(LoginRequest request, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(request.username(), request.password()));
        } catch (AuthenticationException e) {
            // 아이디가 없는지 비밀번호가 틀렸는지 구분하지 않는다
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "아이디 또는 비밀번호가 올바르지 않습니다.");
        }

        // 세션 고정 공격 방지: 로그인 전에 쓰던 세션 id를 바꾼다
        if (httpRequest.getSession(false) != null) {
            httpRequest.changeSessionId();
        }
        SecurityContext context = contextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        contextHolder.setContext(context);
        // Spring Security 6은 자동 저장하지 않으므로 세션에 직접 저장해야 다음 요청에서도 로그인 상태가 유지된다
        securityContextRepository.saveContext(context, httpRequest, httpResponse);
        return me(authentication.getName());
    }

    public UserResponse me(String username) {
        return userRepository.findByUsername(username)
                .map(UserResponse::from)
                .orElseThrow(() -> new NotFoundException("사용자를 찾을 수 없습니다."));
    }
}
