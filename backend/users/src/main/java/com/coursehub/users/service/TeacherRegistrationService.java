package com.coursehub.users.service;

import com.coursehub.users.dto.TeacherRegistrationConfigResponse;
import com.coursehub.users.dto.TeacherRegistrationRequest;
import com.coursehub.users.dto.TeacherRegistrationResponse;
import com.coursehub.users.dto.UserProfileResponse;
import com.coursehub.users.exception.AlreadyTeacherException;
import com.coursehub.users.exception.PaymentNotAvailableException;
import com.coursehub.users.exception.UserBannedException;
import com.coursehub.users.exception.UserNotFoundException;
import com.coursehub.users.model.TeacherRegistration;
import com.coursehub.users.model.UserAccount;
import com.coursehub.users.repository.TeacherRegistrationRepository;
import com.coursehub.users.repository.UserAccountRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TeacherRegistrationService {

    private final UserAccountRepository userAccountRepository;
    private final TeacherRegistrationRepository teacherRegistrationRepository;
    private final Clock clock;
    private final long registrationFee;

    public TeacherRegistrationService(
            UserAccountRepository userAccountRepository,
            TeacherRegistrationRepository teacherRegistrationRepository,
            Clock clock,
            @Value("${coursehub.teacher.registration-fee:0}") long registrationFee) {
        this.userAccountRepository = userAccountRepository;
        this.teacherRegistrationRepository = teacherRegistrationRepository;
        this.clock = clock;
        this.registrationFee = registrationFee;
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getProfile(String subject) {
        UserAccount account = loadActiveAccount(parseUserId(subject));
        return new UserProfileResponse(
                account.getId().toString(),
                account.getEmail(),
                account.getFirstName(),
                account.getLastName(),
                account.getRole().name(),
                account.getStatus().name(),
                account.getPhone(),
                account.getAvatarUrl(),
                account.getCreatedAt());
    }

    @Transactional(readOnly = true)
    public TeacherRegistrationConfigResponse getConfig(String subject) {
        UserAccount account = loadActiveAccount(parseUserId(subject));
        return new TeacherRegistrationConfigResponse(
                registrationFee,
                "VND",
                registrationFee > 0,
                account.getRole().name(),
                account.isStudent());
    }

    @Transactional(readOnly = true)
    public List<TeacherRegistrationResponse> getMyRegistrations(String subject) {
        UserAccount account = loadActiveAccount(parseUserId(subject));
        return teacherRegistrationRepository.findByUserIdOrderByCreatedAtDesc(account.getId())
                .stream()
                .map(reg -> toResponse(reg, account.getRole().name()))
                .toList();
    }

    @Transactional
    public TeacherRegistrationResponse registerAsTeacher(String subject, TeacherRegistrationRequest request) {
        Long userId = parseUserId(subject);
        UserAccount account = userAccountRepository.findByIdForUpdate(userId)
                .orElseThrow(UserNotFoundException::new);

        if (!account.isActive()) {
            throw new UserBannedException();
        }
        if (!account.isStudent()) {
            throw new AlreadyTeacherException();
        }
        if (registrationFee > 0) {
            throw new PaymentNotAvailableException();
        }

        Instant now = clock.instant();
        TeacherRegistration saved = teacherRegistrationRepository.saveAndFlush(
                TeacherRegistration.completedFree(userId, request.expertise(), request.motivation(), now));
        account.promoteToTeacher(now);

        return toResponse(saved, account.getRole().name());
    }

    private UserAccount loadActiveAccount(Long userId) {
        UserAccount account = userAccountRepository.findById(userId)
                .orElseThrow(UserNotFoundException::new);
        if (!account.isActive()) {
            throw new UserBannedException();
        }
        return account;
    }

    private Long parseUserId(String subject) {
        if (subject == null) {
            throw new UserNotFoundException();
        }
        try {
            return Long.parseLong(subject);
        } catch (NumberFormatException exception) {
            throw new UserNotFoundException();
        }
    }

    private TeacherRegistrationResponse toResponse(TeacherRegistration registration, String currentRole) {
        boolean paymentRequired = registration.getStatus() == TeacherRegistration.Status.PENDING_PAYMENT;
        return new TeacherRegistrationResponse(
                registration.getId().toString(),
                registration.getUserId().toString(),
                registration.getExpertise(),
                registration.getMotivation(),
                registration.getFeeAmount(),
                registration.getCurrency(),
                registration.getPaymentStatus().name(),
                registration.getStatus().name(),
                paymentRequired,
                null,
                currentRole,
                registration.getCreatedAt(),
                registration.getCompletedAt());
    }
}