package com.mood.api.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SignupRequest (
  @NotBlank @Email @Size(max = 100)
  String email,

  @NotBlank @Size (min = 8, max = 50, message="비밀번호는 8~50자여야 합니다")
  String password,

  @NotBlank @Size (min = 2, max =30)
  String nickname
){
  
}