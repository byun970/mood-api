package com.mood.api.user;

import com.mood.api.user.dto.SignupRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service 
@RequiredArgsConstructor 

public class UserService {
  private final UserRepository userRepository;
  private final PasswordEncoder passwordEncoder;
  
  @Transactional 
  public long signup(SignupRequest request){
    if(userRepository.existsByEmail(request.email())){
      throw new IllegalArgumentException("이미 가입된 이메일입니다");
    }
    if (userRepository.existsByNickname(request.nickname())){
      throw new IllegalArgumentException("이미 가입된 닉네임입니다");
    }

    String encoded = passwordEncoder.encode(request.password());
    User user = new User(request.email(), encoded, request.nickname());

    return userRepository.save(user).getId();
  }
}
