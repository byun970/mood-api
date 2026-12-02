package com.mood.api.user;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 창고 담당. 인터페이스만 선언하면 Spring이 구현을 알아서 만들어준다.
 * save(), findById(), delete() 같은 기본 기능은 JpaRepository가 이미 갖고 있다.
 */
public interface UserRepository extends JpaRepository<User, Long> {

    // 메서드 이름만 규칙대로 지으면 쿼리가 자동 생성된다.
    // -> SELECT * FROM users WHERE email = ?
    boolean existsByEmail(String email);

    boolean existsByNickname(String nickname);

    Optional<User> findByEmail(String email);
}
