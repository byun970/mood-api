package com.mood.api.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 회원 엔티티. DB의 users 테이블 한 줄과 1:1로 대응된다.
 */
@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JPA가 내부적으로 쓰는 빈 생성자 (밖에서는 못 쓰게 막음)
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY) // 번호는 DB가 1, 2, 3... 자동으로 매겨준다
    private Long id;

    @Column(nullable = false, unique = true, length = 100) // 필수 + 중복 불가
    private String email;

    @Column(nullable = false) // 비밀번호는 "원문"이 아니라 암호화된 값을 저장한다
    private String password;

    @Column(nullable = false, unique = true, length = 30)
    private String nickname;

    @Column(nullable = false, updatable = false) // 가입일은 한 번 정해지면 수정 불가
    private LocalDateTime createdAt;

    public User(String email, String password, String nickname) {
        this.email = email;
        this.password = password;
        this.nickname = nickname;
        this.createdAt = LocalDateTime.now();
    }
}
