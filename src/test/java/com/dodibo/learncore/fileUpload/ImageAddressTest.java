package com.dodibo.learncore.fileUpload;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ImageAddressTest {

    private static final String BASE = "https://res.cloudinary.com/demo/image/upload/";

    @Test
    void findsTheCloudinaryIdInTheAddress() {
        assertThat(FileUploadServiceImpl.publicIdOf(BASE + "v1712/app/profile_pictures/a-1.png"))
                .isEqualTo("app/profile_pictures/a-1");
        assertThat(FileUploadServiceImpl.publicIdOf(BASE + "app/profile_pictures/a-1"))
                .isEqualTo("app/profile_pictures/a-1");
        assertThat(FileUploadServiceImpl.publicIdOf("https://example.com/me.png")).isNull();
    }
}
