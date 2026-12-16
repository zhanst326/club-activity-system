package com.campus.club.auth.repository;

import com.campus.club.auth.domain.User;
import java.util.Optional;

public interface UserRepository {
    Optional<User> findByAccount(String account);
    Optional<User> findById(long id);
}
