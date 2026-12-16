package com.campus.club.auth.infrastructure;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.club.auth.domain.User;
import com.campus.club.auth.repository.UserRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public class MybatisUserRepository implements UserRepository {
    private final UserMapper mapper;

    public MybatisUserRepository(UserMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Optional<User> findByAccount(String account) {
        return Optional.ofNullable(mapper.selectOne(
                Wrappers.<User>lambdaQuery().eq(User::getStudentNo, account)));
    }

    @Override
    public Optional<User> findById(long id) {
        return Optional.ofNullable(mapper.selectOne(Wrappers.<User>lambdaQuery()
                .select(User::getId, User::getStudentNo, User::getName, User::getRole, User::getEnabled)
                .eq(User::getId, id)));
    }
}
