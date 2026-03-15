package com.linkedinclone.user.mapper;

import com.linkedinclone.user.domain.model.UserEducation;
import com.linkedinclone.user.domain.model.UserExperience;
import com.linkedinclone.user.domain.model.UserProfile;
import com.linkedinclone.user.dto.response.UserProfileResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.time.LocalDate;
import java.util.List;

@Mapper(componentModel = "spring")
public interface UserProfileMapper {

    @Mapping(target = "skills", expression = "java(profile.getSkills().stream().map(s -> s.getName()).toList())")
    UserProfileResponse toResponse(UserProfile profile);

    @Mapping(target = "startDate", expression = "java(formatDate(exp.getStartDate()))")
    @Mapping(target = "endDate",   expression = "java(formatDate(exp.getEndDate()))")
    UserProfileResponse.ExperienceResponse toExperienceResponse(UserExperience exp);

    UserProfileResponse.EducationResponse toEducationResponse(UserEducation edu);

    List<UserProfileResponse.ExperienceResponse> toExperienceResponses(List<UserExperience> list);
    List<UserProfileResponse.EducationResponse>  toEducationResponses(List<UserEducation> list);

    default String formatDate(LocalDate date) {
        return date != null ? date.toString() : null;
    }
}
