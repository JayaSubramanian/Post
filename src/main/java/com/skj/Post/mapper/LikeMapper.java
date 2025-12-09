package com.skj.Post.mapper;

import com.skj.Post.dto.enums.Role;
import com.skj.Post.dto.response.LikeResponseDto;
import com.skj.Post.dto.response.UserResponse;
import com.skj.Post.entity.Like;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

@Component
public class LikeMapper {

//    public LikeResponseDto toDto(Like like) {
//        if (like == null) {
//            return null;
//        }
//
//        UserResponse userResponse = UserResponse.builder()
//                .id(like.getUser().getId())
//                .username(like.getUser().getUsername())
//                .firstName(like.getUser().getFirstName())
//                .lastName(like.getUser().getLastName())
//                .build();
//
//        return LikeResponseDto.builder()
//                .id(like.getId())
//                .user(userResponse)
//                .postId(like.getPost().getId())
//                .likedAt(like.getLikedAt())
//                .build();
//    }
//
//    // Batch conversion
//    public List<LikeResponseDto> toDtoList(List<Like> likes) {
//        return likes.stream()
//                .map(this::toDto)
//                .collect(Collectors.toList());
//    }

    public LikeResponseDto toDto(Like like) {
        return LikeResponseDto.builder()
                .id(like.getId())
                .user(UserResponse.builder()
                        .id(like.getUser().getId())
                        .username(like.getUser().getUsername())
                        .firstName(like.getUser().getFirstName())
                        .lastName(like.getUser().getLastName())
                        .role(Role.valueOf(like.getUser().getRole().getName()))
                        .active(like.getUser().isEnabled())
                        .build())
                .postId(like.getPost().getId())
                .likedAt(like.getLikedAt())
                .build();
    }

}
