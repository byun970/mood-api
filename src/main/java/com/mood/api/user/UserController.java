package com.mood.api.user;

import com.mood.api.user.dto.SignupRequest;
import jakarta.validation.Valid;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import com.mood.api.user.dto.LoginRequest;
import com.mood.api.user.dto.LoginResponse;
import com.mood.api.user.dto.MeResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor

public class UserController {
  
  private final UserService userService;

  @PostMapping("/signup")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Long> signup(@Valid @RequestBody SignupRequest request){
    Long id = userService.signup(request);
    return Map.of("id", id);
  }

  @PostMapping("/login")
  public LoginResponse login(@Valid @RequestBody LoginRequest request){
    return userService.login(request);
  }

  @GetMapping("/me")
  public MeResponse getMe(@AuthenticationPrincipal Long userId) {
    return userService.getMe(userId);
  }
}
