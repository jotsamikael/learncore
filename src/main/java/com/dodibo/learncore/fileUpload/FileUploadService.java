package com.dodibo.learncore.fileUpload;

import org.springframework.web.multipart.MultipartFile;

public interface FileUploadService {

    FileUploadResult uploadImage(MultipartFile file, FilePurpose purpose);

    /** Deletes an image sent by uploadImage. Any other address is ignored, and a failure is only logged. */
    void deleteImage(String url);
}
