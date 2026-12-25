package com.coursehub.users.messaging;

import java.util.Optional;

public interface AuthRpcClient {

    Optional<AuthUserSnapshotReply> fetchUserSnapshot(Long userId);

    PromoteTeacherReply promoteToTeacher(Long userId);
}
