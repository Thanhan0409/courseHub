package com.coursehub.users.service;

import com.coursehub.users.dto.TeacherRegistrationConfigResponse;
import com.coursehub.users.dto.TeacherRegistrationRequest;
import com.coursehub.users.dto.TeacherRegistrationResponse;
import com.coursehub.users.dto.UserProfileResponse;
import com.coursehub.users.exception.AlreadyTeacherException;
import com.coursehub.users.exception.AuthServiceUnavailableException;
import com.coursehub.users.exception.PaymentNotAvailableException;
import com.coursehub.users.exception.UserBannedException;
import com.coursehub.users.exception.UserNotFoundException;
import com.coursehub.users.messaging.AuthRpcClient;
import com.coursehub.users.messaging.AuthUserSnapshotReply;
import com.coursehub.users.messaging.PromoteTeacherReply;
import com.coursehub.users.messaging.UserProfileSyncService;
import com.coursehub.users.model.TeacherRegistration;
import com.coursehub.users.model.UserProfile;
import com.coursehub.users.repository.TeacherRegistrationRepository;
import com.coursehub.users.repository.UserProfileRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TeacherRegistrationService {

    private final UserProfileRepository userProfileRepository;
    private final TeacherRegistrationRepository teacherRegistrationRepository;
    private final UserProfileSyncService userProfileSyncService;
    private final AuthRpcClient authRpcClient;
    private final Clock clock;
    private final long registrationFee;

    public TeacherRegistrationService(
            UserProfileRepository userProfileRepository,
            TeacherRegistrationRepository teacherRegistrationRepository,
            UserProfileSyncService userProfileSyncService,
            AuthRpcClient authRpcClient,
            Clock clock,
            @Value("${coursehub.teacher.registration-fee:0}") long registrationFee) {
        this.userProfileRepository = userProfileRepository;
        this.teacherRegistrationRepository = teacherRegistrationRepository;
        this.userProfileSyncService = userProfileSyncService;
        this.authRpcClient = authRpcClient;
        this.clock = clock;
        this.registrationFee = registrationFee;
    }

    @Transactional
    public UserProfileResponse getProfile(String subject) {
        UserProfile profile = loadActiveProfile(parseUserId(subject));
        return new UserProfileResponse(
                profile.getId().toString(),
                profile.getEmail(),
                profile.getFirstName(),
                profile.getLastName(),
                profile.getRole().name(),
                profile.getStatus().name(),
                profile.getPhone(),
                profile.getAvatarUrl(),
                profile.getCreatedAt());
    }

    @Transactional
    public TeacherRegistrationConfigResponse getConfig(String subject) {
        UserProfile profile = loadActiveProfile(parseUserId(subject));
        return new TeacherRegistrationConfigResponse(
                registrationFee,
                "VND",
                registrationFee > 0,
                profile.getRole().name(),
                profile.isStudent());
    }

    @Transactional
    public List<TeacherRegistrationResponse> getMyRegistrations(String subject) {
        UserProfile profile = loadActiveProfile(parseUserId(subject));
        return teacherRegistrationRepository.findByUserIdOrderByCreatedAtDesc(profile.getId())
                .stream()
                .map(reg -> toResponse(reg, profile.getRole().name()))
                .toList();
    }

    @Transactional
    public TeacherRegistrationResponse registerAsTeacher(String subject, TeacherRegistrationRequest request) {
        Long userId = parseUserId(subject);
        ensureProfileExists(userId);

        UserProfile profile = userProfileRepository.findByIdForUpdate(userId)
                .orElseThrow(UserNotFoundException::new);

        if (!profile.isActive()) {
            throw new UserBannedException();
        }
        if (!profile.isStudent()) {
            throw new AlreadyTeacherException();
        }
        if (registrationFee > 0) {
            throw new PaymentNotAvailableException();
        }

        // Promote authoritative role in CH_AUTH via RabbitMQ RPC before persisting locally
        // so that the frontend's immediate POST /api/auth/refresh always sees ROLE = TEACHER.
        PromoteTeacherReply rpcReply = authRpcClient.promoteToTeacher(userId);
        if (rpcReply == null || rpcReply.outcome() == null) {
            throw new AuthServiceUnavailableException("Invalid empty reply from Auth Service");
        }
        switch (rpcReply.outcome()) {
            case PromoteTeacherReply.OUTCOME_PROMOTED -> {
                // Proceed to record TEACHER_REGISTRATION and update local USER_PROFILE snapshot.
            }
            case PromoteTeacherReply.OUTCOME_ALREADY_TEACHER -> {
                profile.promoteToTeacher(clock.instant());
                throw new AlreadyTeacherException();
            }
            case PromoteTeacherReply.OUTCOME_USER_BANNED -> throw new UserBannedException();
            case PromoteTeacherReply.OUTCOME_USER_NOT_FOUND -> throw new UserNotFoundException();
            default -> throw new AuthServiceUnavailableException(
                    "Unexpected role promotion outcome from Auth Service: " + rpcReply.outcome());
        }

        Instant now = clock.instant();
        TeacherRegistration saved = teacherRegistrationRepository.saveAndFlush(
                TeacherRegistration.completedFree(userId, request.expertise(), request.motivation(), now));
        profile.promoteToTeacher(now);

        return toResponse(saved, profile.getRole().name());
    }

    private UserProfile loadActiveProfile(Long userId) {
        UserProfile profile = ensureProfileExists(userId);
        if (!profile.isActive()) {
            throw new UserBannedException();
        }
        return profile;
    }

    private UserProfile ensureProfileExists(Long userId) {
        return userProfileRepository.findById(userId)
                .orElseGet(() -> {
                    AuthUserSnapshotReply snapshot = authRpcClient.fetchUserSnapshot(userId)
                            .orElseThrow(UserNotFoundException::new);
                    return userProfileSyncService.upsertProfile(
                            snapshot.userId(),
                            snapshot.email(),
                            snapshot.firstName(),
                            snapshot.lastName(),
                            snapshot.role(),
                            snapshot.status(),
                            snapshot.createdAt());
                });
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
