package com.coursehub.courses.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "LESSON_RESOURCE")
public class LessonResource {

    public enum MediaKind {
        VIDEO,
        DOCUMENT
    }

    public enum Provider {
        CLOUDINARY,
        YOUTUBE,
        EXTERNAL
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "LESSON_RESOURCE_ID")
    private Long id;

    @Column(name = "LESSON_ID", nullable = false, updatable = false)
    private Long lessonId;

    @Enumerated(EnumType.STRING)
    @Column(name = "MEDIA_KIND", nullable = false, length = 20)
    private MediaKind mediaKind;

    @Enumerated(EnumType.STRING)
    @Column(name = "PROVIDER", nullable = false, length = 30)
    private Provider provider;

    @Column(name = "PROVIDER_ASSET_ID", length = 255)
    private String providerAssetId;

    @Column(name = "PROVIDER_PUBLIC_ID", length = 255)
    private String providerPublicId;

    @Column(name = "SOURCE_URL", length = 2000)
    private String sourceUrl;

    @Column(name = "FILE_NAME", length = 255)
    private String fileName;

    @Column(name = "FILE_FORMAT", length = 30)
    private String fileFormat;

    @Column(name = "FILE_SIZE_BYTES")
    private Long fileSizeBytes;

    protected LessonResource() {
    }

    public LessonResource(
            Long lessonId,
            MediaKind mediaKind,
            Provider provider,
            String providerAssetId,
            String providerPublicId,
            String sourceUrl,
            String fileName,
            String fileFormat,
            Long fileSizeBytes) {
        this.lessonId = lessonId;
        this.mediaKind = mediaKind;
        this.provider = provider;
        this.providerAssetId = providerAssetId;
        this.providerPublicId = providerPublicId;
        this.sourceUrl = sourceUrl;
        this.fileName = fileName;
        this.fileFormat = fileFormat;
        this.fileSizeBytes = fileSizeBytes;
    }

    public Long getId() {
        return id;
    }

    public Long getLessonId() {
        return lessonId;
    }

    public MediaKind getMediaKind() {
        return mediaKind;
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

    public String getFileName() {
        return fileName;
    }

    public String getFileFormat() {
        return fileFormat;
    }

    public Long getFileSizeBytes() {
        return fileSizeBytes;
    }
}
