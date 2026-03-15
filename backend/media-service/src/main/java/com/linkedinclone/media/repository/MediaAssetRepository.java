package com.linkedinclone.media.repository;

import com.linkedinclone.media.domain.model.MediaAsset;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MediaAssetRepository extends JpaRepository<MediaAsset, Long> {

    Optional<MediaAsset> findByObjectKey(String objectKey);
}
