package com.linkedinclone.user.mapper;

import com.linkedinclone.user.domain.model.UserEducation;
import com.linkedinclone.user.domain.model.UserExperience;
import com.linkedinclone.user.domain.model.UserProfile;
import com.linkedinclone.user.dto.response.UserProfileResponse;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-03-14T22:51:22-0600",
    comments = "version: 1.5.5.Final, compiler: Eclipse JDT (IDE) 3.45.0.v20260224-0835, environment: Java 21.0.10 (Eclipse Adoptium)"
)
@Component
public class UserProfileMapperImpl implements UserProfileMapper {

    @Override
    public UserProfileResponse toResponse(UserProfile profile) {
        if ( profile == null ) {
            return null;
        }

        UserProfileResponse.UserProfileResponseBuilder userProfileResponse = UserProfileResponse.builder();

        userProfileResponse.about( profile.getAbout() );
        userProfileResponse.bannerPhoto( profile.getBannerPhoto() );
        userProfileResponse.createdAt( profile.getCreatedAt() );
        userProfileResponse.educations( toEducationResponses( profile.getEducations() ) );
        userProfileResponse.email( profile.getEmail() );
        userProfileResponse.experiences( toExperienceResponses( profile.getExperiences() ) );
        userProfileResponse.fullName( profile.getFullName() );
        userProfileResponse.headline( profile.getHeadline() );
        userProfileResponse.location( profile.getLocation() );
        userProfileResponse.openToWork( profile.isOpenToWork() );
        userProfileResponse.profilePhoto( profile.getProfilePhoto() );
        userProfileResponse.userId( profile.getUserId() );
        userProfileResponse.websiteUrl( profile.getWebsiteUrl() );

        userProfileResponse.skills( profile.getSkills().stream().map(s -> s.getName()).toList() );

        return userProfileResponse.build();
    }

    @Override
    public UserProfileResponse.ExperienceResponse toExperienceResponse(UserExperience exp) {
        if ( exp == null ) {
            return null;
        }

        UserProfileResponse.ExperienceResponse.ExperienceResponseBuilder experienceResponse = UserProfileResponse.ExperienceResponse.builder();

        experienceResponse.companyName( exp.getCompanyName() );
        experienceResponse.current( exp.isCurrent() );
        experienceResponse.description( exp.getDescription() );
        experienceResponse.id( exp.getId() );
        experienceResponse.location( exp.getLocation() );
        experienceResponse.title( exp.getTitle() );

        experienceResponse.startDate( formatDate(exp.getStartDate()) );
        experienceResponse.endDate( formatDate(exp.getEndDate()) );

        return experienceResponse.build();
    }

    @Override
    public UserProfileResponse.EducationResponse toEducationResponse(UserEducation edu) {
        if ( edu == null ) {
            return null;
        }

        UserProfileResponse.EducationResponse.EducationResponseBuilder educationResponse = UserProfileResponse.EducationResponse.builder();

        educationResponse.degree( edu.getDegree() );
        educationResponse.description( edu.getDescription() );
        educationResponse.endYear( edu.getEndYear() );
        educationResponse.fieldStudy( edu.getFieldStudy() );
        educationResponse.id( edu.getId() );
        educationResponse.institution( edu.getInstitution() );
        educationResponse.startYear( edu.getStartYear() );

        return educationResponse.build();
    }

    @Override
    public List<UserProfileResponse.ExperienceResponse> toExperienceResponses(List<UserExperience> list) {
        if ( list == null ) {
            return null;
        }

        List<UserProfileResponse.ExperienceResponse> list1 = new ArrayList<UserProfileResponse.ExperienceResponse>( list.size() );
        for ( UserExperience userExperience : list ) {
            list1.add( toExperienceResponse( userExperience ) );
        }

        return list1;
    }

    @Override
    public List<UserProfileResponse.EducationResponse> toEducationResponses(List<UserEducation> list) {
        if ( list == null ) {
            return null;
        }

        List<UserProfileResponse.EducationResponse> list1 = new ArrayList<UserProfileResponse.EducationResponse>( list.size() );
        for ( UserEducation userEducation : list ) {
            list1.add( toEducationResponse( userEducation ) );
        }

        return list1;
    }
}
