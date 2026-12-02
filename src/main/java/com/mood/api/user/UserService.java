package com.mood.api.user;

import com.mood.api.user.dto.LoginResponse;
import com.mood.api.user.dto.SignupRequest;
import lombok.RequiredArgsConstructor;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.mood.api.auth.JwtProvider;        
import com.mood.api.user.dto.LoginRequest;   
import com.mood.api.user.dto.MeResponse;

@Service 
@RequiredArgsConstructor 

public class UserService {
  private final UserRepository userRepository;
  private final PasswordEncoder passwordEncoder;
  private final JwtProvider jwtProvider;
  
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

  @Transactional(readOnly = true)
  public LoginResponse login(LoginRequest request) {
    User user = userRepository.findByEmail(request.email())
        .orElseThrow(() -> new BadCredentialsException("이메일 또는 비밀번호가 올바르지 않습니다."));
    if(!passwordEncoder.matches(request.password(), user.getPassword())){
      throw new BadCredentialsException("이메일 또는 비밀번호가 올바르지 않습니다.");
    }

    String token = jwtProvider.createToken(user.getId());
    return new LoginResponse(token);
  }

  @Transactional(readOnly = true)
  public MeResponse getMe(Long userId) {
    User user = userRepository.findById(userId)
        .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 회원입니다."));
    return MeResponse.from(user);
  }
}
