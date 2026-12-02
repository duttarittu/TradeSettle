package com.tradesettle.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.tradesettle.dto.AuthResponse;
import com.tradesettle.dto.LoginRequest;
import com.tradesettle.dto.RegisterRequest;
import com.tradesettle.entity.Role;
import com.tradesettle.entity.User;
import com.tradesettle.exception.DuplicateResourceException;
import com.tradesettle.exception.InvalidCredentialsException;
import com.tradesettle.repository.UserRepository;
import com.tradesettle.security.IssuedToken;
import com.tradesettle.security.JwtService;

@Service
public class AuthServiceImpl implements AuthService {

    // Deliberately identical for "no account with that email" and "wrong
    // password": two different messages would let a caller enumerate which
    // emails are registered just by trying logins against them.
    private static final String INVALID_CREDENTIALS_MESSAGE = "Invalid email or password";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthServiceImpl(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Override
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.findByEmail(request.email()).isPresent()) {
            throw new DuplicateResourceException("A user with email '" + request.email() + "' already exists");
        }

        User user = new User();
        user.setName(request.name());
        user.setEmail(request.email());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(Role.CLIENT);
        User saved = userRepository.save(user);

        return issueResponse(saved);
    }

    @Override
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new InvalidCredentialsException(INVALID_CREDENTIALS_MESSAGE));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new InvalidCredentialsException(INVALID_CREDENTIALS_MESSAGE);
        }

        return issueResponse(user);
    }

    private AuthResponse issueResponse(User user) {
        IssuedToken issuedToken = jwtService.createToken(user);
        return new AuthResponse(issuedToken.token(), issuedToken.expiresAt(), user.getRole());
    }
}
