package com.coursehub.courses.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "COURSE_THUMBNAIL")
public class CourseThumbnail {

    public enum Provider {
        CLOUDINARY,
        EXTERNAL
    }

    @Id
    @Column(name = "COURSE_ID")
    private Long courseId;

    @Enumerated(EnumType.STRING)
    @Column(name = "PROVIDER", nullable = false, length = 30)
    private Provider provider;

    @Column(name = "PROVIDER_ASSET_ID", length = 255)
    private String providerAssetId;

    @Column(name = "PROVIDER_PUBLIC_ID", length = 255)
    private String providerPublicId;

    @Column(name = "SOURCE_URL", length = 2000)
    private String sourceUrl;

    @Column(name = "FILE_FORMAT", length = 30)
    private String fileFormat;

    @Column(name = "FILE_SIZE_BYTES")
    private Long fileSizeBytes;

    protected CourseThumbnail() {
    }

    public CourseThumbnail(
            Long courseId,
            Provider provider,
            String sourceUrl,
            String providerAssetId,
            String providerPublicId,
            String fileFormat,
            Long fileSizeBytes) {
        this.courseId = courseId;
        this.provider = provider;
        this.sourceUrl = sourceUrl;
        this.providerAssetId = providerAssetId;
        this.providerPublicId = providerPublicId;
        this.fileFormat = fileFormat;
        this.fileSizeBytes = fileSizeBytes;
    }

    public Long getCourseId() {
        return courseId;
    }

    public Provider getProvider() {
        return provider;
    }

    public String getProviderAssetId() {
        return providerAssetId;
    }

    public String getProviderPublicId() {
        return providerPublicId;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    public String getFileFormat() {
        return fileFormat;
    }

    public Long getFileSizeBytes() {
        return fileSizeBytes;
    }
}