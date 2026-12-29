package com.dodibo.learncore.auth;


import org.springframework.util.StringUtils;
import com.dodibo.learncore.handler.BusinessErrorCode;
import com.dodibo.learncore.exception.AccountAlreadyExistsException;
import com.dodibo.learncore.auth.dto.ActivateAccountRequest;
import com.dodibo.learncore.auth.dto.AuthenticationRequest;
import com.dodibo.learncore.auth.dto.AuthenticationResponse;
import com.dodibo.learncore.auth.dto.ChangePasswordRequest;
import com.dodibo.learncore.auth.dto.ForgotPasswordRequest;
import com.dodibo.learncore.auth.dto.RefreshTokenRequest;
import com.dodibo.learncore.auth.dto.ResendActivationRequest;
import com.dodibo.learncore.auth.dto.ResetPasswordRequest;
import com.dodibo.learncore.auth.dto.StudentRegistrationRequest;
import com.dodibo.learncore.common.EmailUtils;
import com.dodibo.learncore.common.tenant.AuthScope;
import com.dodibo.learncore.common.tenant.TenantContext;
import com.dodibo.learncore.email.EmailSender;
import com.dodibo.learncore.email.EmailService;
import com.dodibo.learncore.email.EmailTemplateName;
import com.dodibo.learncore.exception.OperationNotPermittedException;
import com.dodibo.learncore.exception.ResourceNotFoundException;
import com.dodibo.learncore.exception.TenantSelectionRequiredException;
import com.dodibo.learncore.role.RoleNames;
import com.dodibo.learncore.role.RoleRepository;
import com.dodibo.learncore.security.JwtService;
import com.dodibo.learncore.security.SecurityUtils;
import com.dodibo.learncore.security.TokenHashUtils;
import com.dodibo.learncore.staff.Staff;
import com.dodibo.learncore.staff.StaffRepository;
import com.dodibo.learncore.student.Student;
import com.dodibo.learncore.student.StudentRepository;
import com.dodibo.learncore.tenant.Tenant;
import com.dodibo.learncore.tenant.TenantService;
import com.dodibo.learncore.user.RefreshToken;
import com.dodibo.learncore.user.RefreshTokenRepository;
import com.dodibo.learncore.user.Token;
import com.dodibo.learncore.user.TokenPurpose;
import com.dodibo.learncore.user.TokenRepository;
import com.dodibo.learncore.user.User;
import com.dodibo.learncore.user.UserRepository;
import jakarta.mail.MessagingException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.jsonwebtoken.JwtException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
/**
 * AuthenticationService is a service class that handles the authentication of users.
 * It is responsible for registering students, activating accounts, logging in students, staff, and super admins,
 * refreshing access tokens, and building authentication responses.
 */
@Service
@RequiredArgsConstructor
public class AuthenticationService {

    /** Stands for "no tenant" when choosing an account. Cannot clash with a slug: slugs have no '@'. */
    private static final String PLATFORM_CHOICE = "@platform";

    /** Tries allowed for one emailed code; asking for a new code starts again from zero. */
    private static final int MAX_CODE_ATTEMPTS = 5;

    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserRepository userRepository;
    private final TokenRepository tokenRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final EmailService emailService;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final TenantService tenantService;
    private final StudentRepository studentRepository;
    private final StaffRepository staffRepository;

    @Value("${application.mailing.frontend.activation-url}")
    private String activationUrl;

    @Value("${application.mailing.frontend.reset-password-url}")
    private String resetPasswordUrl;

    @Transactional
    public void registerStudent(String tenantSlug, StudentRegistrationRequest request) throws MessagingException {
        Tenant tenant = tenantService.getBySlug(tenantSlug);
        String email = EmailUtils.normalize(request.getEmail());

        if (userRepository.existsByEmailIgnoreCaseAndTenant_Id(email, tenant.getId())) {
            throw new AccountAlreadyExistsException(BusinessErrorCode.EMAIL_ALREADY_USED);
        }

        String username = request.getUsername().trim();
        if (studentRepository.existsByUsernameAndTenant_Id(username, tenant.getId())) {
            throw new AccountAlreadyExistsException(BusinessErrorCode.USERNAME_TAKEN);
        }

        var studentRole = roleRepository.findByNameAndTenantIsNull(RoleNames.STUDENT)
                .orElseThrow(() -> new IllegalStateException("STUDENT role was not initialized"));

        var student = Student.builder()
                .firstname(trimToNull(request.getFirstname()))
                .lastname(trimToNull(request.getLastname()))
                .email(email)
                .username(username)
                .dateOfBirth(request.getDateOfBirth() != null ? request.getDateOfBirth().toString() : null)
                .password(passwordEncoder.encode(request.getPassword()))
                .tenant(tenant)
                .accountLocked(false)
                .activated(false)
                .roles(List.of(studentRole))
                .createdDate(LocalDateTime.now())
                .build();

        userRepository.save(student);
        sendValidationEmail(student, tenant);
    }

    // A refused code must still count the try, and keep the replacement that was emailed if it had expired
    @Transactional(noRollbackFor = {OperationNotPermittedException.class, ResourceNotFoundException.class})
    public void activateAccount(String tenantSlug, ActivateAccountRequest request) throws MessagingException {
        Token savedToken = findEmailedCode(
                request.getEmail(), tenantSlug, request.getToken(), TokenPurpose.ACCOUNT_ACTIVATION);

        if (savedToken.getValidatedAt() != null) {
            throw new OperationNotPermittedException("Activation token has already been used");
        }

        if (LocalDateTime.now().isAfter(savedToken.getExpiresAt())) {
            sendValidationEmail(savedToken.getUser(), savedToken.getUser().getTenant());
            throw new OperationNotPermittedException("Activation token has expired. A new token has been sent.");
        }

        User user = userRepository.findById(savedToken.getUser().getId())
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        user.setActivated(true);
        userRepository.save(user);
        savedToken.setValidatedAt(LocalDateTime.now());
        tokenRepository.save(savedToken);
    }

    @Transactional
    public AuthenticationResponse loginStudent(String tenantSlug, AuthenticationRequest request) {
        Tenant tenant = tenantService.getBySlug(tenantSlug);
        String email = EmailUtils.normalize(request.getEmail());
        TenantContext.setTenantId(tenant.getId());
        TenantContext.setAuthScope(AuthScope.TENANT_USER);
        try {
            var auth = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, request.getPassword())
            );
            User user = (User) auth.getPrincipal();
            if (!(user instanceof Student)) {
                throw new OperationNotPermittedException("Not a student account");
            }
            return buildResponse(user);
        } finally {
            TenantContext.clear();
        }
    }

    /**
     * @param tenantSlug optional; needed only when the same email and password open several accounts
     */
    @Transactional
    public AuthenticationResponse loginStaff(String tenantSlug, AuthenticationRequest request) {
        String email = EmailUtils.normalize(request.getEmail());
        Staff staff = findStaffToLogin(email, request.getPassword(), tenantSlug);

        if (staff.isPlatformStaff()) {
            TenantContext.setAuthScope(AuthScope.PLATFORM_STAFF);
        } else {
            TenantContext.setTenantId(staff.getTenantId());
            TenantContext.setAuthScope(AuthScope.TENANT_USER);
        }

        try {
            var auth = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, request.getPassword())
            );
            User user = (User) auth.getPrincipal();
            if (!(user instanceof Staff)) {
                throw new BadCredentialsException("Invalid credentials");
            }
            return buildResponse(user);
        } finally {
            TenantContext.clear();
        }
    }

    private Staff findStaffToLogin(String email, String password, String tenantSlug) {
        List<Staff> accounts = staffRepository.findAllByEmailIgnoreCase(email).stream()
                .filter(staff -> matchesTenant(staff, tenantSlug))
                .toList();
        if (accounts.size() > 1) {
            // Checked before asking to choose, so that tenants are only revealed to the account owner
            accounts = accounts.stream()
                    .filter(staff -> passwordEncoder.matches(password, staff.getPassword()))
                    .toList();
        }
        if (accounts.isEmpty()) {
            throw new BadCredentialsException("Invalid credentials");
        }
        if (accounts.size() > 1) {
            Map<String, String> choices = new LinkedHashMap<>();
            for (Staff staff : accounts) {
                choices.put(tenantChoice(staff),
                        staff.isPlatformStaff() ? "LearnCore platform" : staff.getTenant().getName());
            }
            throw new TenantSelectionRequiredException(choices);
        }
        return accounts.get(0);
    }

    private static boolean matchesTenant(User user, String tenantSlug) {
        return tenantSlug == null || tenantSlug.isBlank() || tenantSlug.trim().equalsIgnoreCase(tenantChoice(user));
    }

    private static String tenantChoice(User user) {
        return user.isPlatformUser() ? PLATFORM_CHOICE : user.getTenant().getSlug();
    }

    private List<User> findAccounts(String email, String tenantSlug) {
        return userRepository.findAllByEmailIgnoreCase(EmailUtils.normalize(email)).stream()
                .filter(user -> matchesTenant(user, tenantSlug))
                .toList();
    }

    @Transactional
    public AuthenticationResponse loginSuperAdmin(AuthenticationRequest request) {
        String email = EmailUtils.normalize(request.getEmail());
        TenantContext.setAuthScope(AuthScope.PLATFORM_STAFF);
        try {
            var auth = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, request.getPassword())
            );
            User user = (User) auth.getPrincipal();
            if (!(user instanceof Staff) || !hasRole(user, RoleNames.SUPER_ADMIN)) {
                throw new OperationNotPermittedException("Not a super admin account");
            }
            return buildResponse(user);
        } finally {
            TenantContext.clear();
        }
    }

    public AuthenticationResponse refreshAccessToken(RefreshTokenRequest request) {
        String refreshTokenValue = request.getRefreshToken();
        String tokenHash = TokenHashUtils.sha256(refreshTokenValue);

        RefreshToken storedToken = refreshTokenRepository.findByTokenHashAndRevokedFalse(tokenHash)
                .orElseThrow(() -> new BadCredentialsException("Invalid refresh token"));

        if (LocalDateTime.now().isAfter(storedToken.getExpiresAt())) {
            storedToken.setRevoked(true);
            refreshTokenRepository.save(storedToken);
            throw new BadCredentialsException("Refresh token has expired");
        }

        try {
            if (!jwtService.isRefreshToken(refreshTokenValue)) {
                throw new BadCredentialsException("Invalid refresh token");
            }
        } catch (JwtException ex) {
            storedToken.setRevoked(true);
            refreshTokenRepository.save(storedToken);
            throw new BadCredentialsException("Invalid or expired refresh token");
        }

        User user = userRepository.findById(storedToken.getUser().getId())
                .orElseThrow(() -> new BadCredentialsException("Invalid refresh token"));

        if (!user.isEnabled()) {
            throw new BadCredentialsException("Account is disabled");
        }
        if (!user.isAccountNonLocked()) {
            throw new LockedException("Account is suspended");
        }
        // Same rule as loginStudent: a suspended tenant closes its students' sessions
        if (studentRepository.existsByIdAndTenant_ActiveFalse(user.getId())) {
            throw new LockedException("Tenant is suspended");
        }

        Long jwtUserId = jwtService.extractUserId(refreshTokenValue);
        if (jwtUserId == null || !jwtUserId.equals(user.getId())) {
            throw new BadCredentialsException("Invalid refresh token");
        }

        return toResponse(user, jwtService.generateAccessToken(user), refreshTokenValue);
    }

    @Transactional
    public void logout(RefreshTokenRequest request) {
        String tokenHash = TokenHashUtils.sha256(request.getRefreshToken());
        RefreshToken storedToken = refreshTokenRepository.findByTokenHashAndRevokedFalse(tokenHash)
                .orElseThrow(() -> new BadCredentialsException("Invalid refresh token"));
        storedToken.setRevoked(true);
        refreshTokenRepository.save(storedToken);
    }

    @Transactional
    public void changePassword(ChangePasswordRequest request) {
        User currentUser = resolveAuthenticatedUser();
        User user = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new BadCredentialsException("Current password is incorrect");
        }
        if (passwordEncoder.matches(request.getNewPassword(), user.getPassword())) {
            throw new OperationNotPermittedException("New password must be different from the current password");
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
        refreshTokenRepository.deleteByUser_Id(user.getId());
    }

    /** Without a tenant, sends one email per account that uses this address; each names its tenant. */
    @Transactional
    public void forgotPassword(String tenantSlug, ForgotPasswordRequest request) throws MessagingException {
        for (User user : findAccounts(request.getEmail(), tenantSlug)) {
            sendPasswordResetEmail(user);
        }
    }

    // A wrong code is refused, but the try must stay counted
    @Transactional(noRollbackFor = ResourceNotFoundException.class)
    public void resetPassword(String tenantSlug, ResetPasswordRequest request) {
        Token savedToken = findEmailedCode(
                request.getEmail(), tenantSlug, request.getToken(), TokenPurpose.PASSWORD_RESET);

        if (savedToken.getValidatedAt() != null) {
            throw new OperationNotPermittedException("Reset token has already been used");
        }
        if (LocalDateTime.now().isAfter(savedToken.getExpiresAt())) {
            throw new OperationNotPermittedException("Reset token has expired");
        }

        User user = userRepository.findById(savedToken.getUser().getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        savedToken.setValidatedAt(LocalDateTime.now());
        tokenRepository.save(savedToken);
        refreshTokenRepository.deleteByUser_Id(user.getId());
    }

    /** Gives the same answer for an unknown email, a wrong code and too many tries, to reveal nothing. */
    private Token findEmailedCode(String email, String tenantSlug, String code, TokenPurpose purpose) {
        List<Long> userIds = findAccounts(email, tenantSlug).stream().map(User::getId).toList();
        for (Long userId : userIds) {
            if (tokenRepository.countAttempt(userId, purpose, MAX_CODE_ATTEMPTS) == 0) {
                continue;
            }
            Optional<Token> token = tokenRepository
                    .findFirstByUser_IdAndPurposeOrderByIdTokenDesc(userId, purpose)
                    .filter(saved -> saved.getToken().equals(code.trim()));
            if (token.isPresent()) {
                return token.get();
            }
        }
        throw new ResourceNotFoundException("Invalid code. Check it or request a new one.");
    }

    /** Without a tenant, sends one email per account of this address that is still to be activated. */
    @Transactional
    public void resendActivation(String tenantSlug, ResendActivationRequest request) throws MessagingException {
        List<User> accounts = findAccounts(request.getEmail(), tenantSlug);
        if (accounts.isEmpty()) {
            throw new ResourceNotFoundException("Account not found");
        }

        List<User> toActivate = accounts.stream().filter(user -> !user.isEnabled()).toList();
        if (toActivate.isEmpty()) {
            throw new OperationNotPermittedException("Account is already activated");
        }

        List<User> tenantAccounts = toActivate.stream().filter(user -> !user.isPlatformUser()).toList();
        if (tenantAccounts.isEmpty()) {
            throw new OperationNotPermittedException("Activation resend is only supported for tenant accounts");
        }

        for (User user : tenantAccounts) {
            sendValidationEmail(user, user.getTenant());
        }
    }

    private AuthenticationResponse buildResponse(User user) {
        refreshTokenRepository.deleteByUser_Id(user.getId());

        String refreshTokenValue = jwtService.generateRefreshToken(user);

        var refreshToken = RefreshToken.builder()
                .tokenHash(TokenHashUtils.sha256(refreshTokenValue))
                .user(user)
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusSeconds(jwtService.getRefreshTokenExpirationMs() / 1000))
                .revoked(false)
                .build();
        refreshTokenRepository.save(refreshToken);

        return toResponse(user, jwtService.generateAccessToken(user), refreshTokenValue);
    }

    /** Shared by login and refresh, so that the app gets the same profile both ways. */
    private static AuthenticationResponse toResponse(User user, String accessToken, String refreshToken) {
        return AuthenticationResponse.builder()
                .accessToken(accessToken)
                .email(user.getEmail())
                .firstname(user.getFirstname())
                .lastname(user.getLastname())
                .refreshToken(refreshToken)
                .tenantUuid(user.getTenant() != null ? user.getTenant().getUuid() : null)
                .userUuid(user.getUuid())
                .roles(user.getRoles() == null ? List.of() :
                        user.getRoles().stream().map(r -> r.getName()).toList())
                .build();
    }

    private void sendValidationEmail(User user, Tenant tenant) throws MessagingException {
        String token = generateAndSaveToken(user, TokenPurpose.ACCOUNT_ACTIVATION);
        emailService.sendEmail(
                user.getEmail(),
                user.fullName(),
                EmailTemplateName.ACTIVATE_ACCOUNT,
                activationUrl + "?tenant=" + tenant.getSlug(),
                token,
                "Activate your " + tenant.getName() + " account",
                EmailSender.of(tenant)
        );
    }

    private void sendPasswordResetEmail(User user) throws MessagingException {
        String token = generateAndSaveToken(user, TokenPurpose.PASSWORD_RESET);
        String confirmationUrl = resetPasswordUrl;
        if (user.getTenant() != null) {
            confirmationUrl = resetPasswordUrl + "?tenant=" + user.getTenant().getSlug();
        }
        emailService.sendEmail(
                user.getEmail(),
                user.fullName(),
                EmailTemplateName.RESET_PASSWORD,
                confirmationUrl,
                token,
                "Reset your " + (user.getTenant() != null ? user.getTenant().getName() : "LearnCore") + " password",
                EmailSender.of(user.getTenant())
        );
    }

    private String generateAndSaveToken(User user, TokenPurpose purpose) {
        tokenRepository.deleteByUser_IdAndPurpose(user.getId(), purpose);
        String generatedToken = generateActivationCode(6);
        var token = Token.builder()
                .token(generatedToken)
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusMinutes(15))
                .purpose(purpose)
                .user(user)
                .build();
        tokenRepository.save(token);
        return generatedToken;
    }

    private User resolveAuthenticatedUser() {
        try {
            return SecurityUtils.getCurrentUser();
        } catch (IllegalStateException ex) {
            throw new OperationNotPermittedException("Authentication required");
        }
    }

    private static String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String generateActivationCode(int length) {
        String characters = "0123456789";
        StringBuilder codeBuilder = new StringBuilder();
        SecureRandom secureRandom = new SecureRandom();
        for (int i = 0; i < length; i++) {
            int randomIndex = secureRandom.nextInt(characters.length());
            codeBuilder.append(characters.charAt(randomIndex));
        }
        return codeBuilder.toString();
    }

    private boolean hasRole(User user, String roleName) {
        return user.getRoles() != null && user.getRoles().stream()
                .anyMatch(role -> roleName.equals(role.getName()));
    }
}
