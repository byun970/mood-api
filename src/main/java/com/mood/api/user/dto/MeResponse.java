package com.mood.api.user.dto;

import com.mood.api.user.User;

public record MeResponse(
  Long id,
  String email,
  String nickname
) {
  public static MeResponse from(User user) {
    return new MeResponse(user.getId(), user.getEmail(), user.getNickname());
  }
}
