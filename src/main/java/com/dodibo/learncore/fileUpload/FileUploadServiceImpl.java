package com.dodibo.learncore.fileUpload;

import com.cloudinary.Cloudinary;
import com.dodibo.learncore.exception.FileUploadFailedException;
import jakarta.annotation.Resource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class FileUploadServiceImpl implements FileUploadService {

    /** .../image/upload/v123/folder/name.png: the id is what follows the version, without the extension. */
    private static final Pattern PUBLIC_ID = Pattern.compile("/image/upload/(?:v\\d+/)?(.+?)(?:\\.\\w+)?$");

    @Resource
    private Cloudinary cloudinary;

    private final ImageFileValidator imageFileValidator;
    private final FileUploadProperties properties;

    @Override
    public FileUploadResult uploadImage(MultipartFile file, FilePurpose purpose) {
        imageFileValidator.validate(file);

        String folder = CloudinaryFolders.forPurpose(purpose, properties.getRootFolder());
        try {
            Map<String, Object> options = new HashMap<>();
            options.put("folder", folder);
            options.put("public_id", UUID.randomUUID().toString());
            options.put("resource_type", "image");

            @SuppressWarnings("unchecked")
            Map<String, Object> uploadedFile = cloudinary.uploader().upload(file.getBytes(), options);
            String publicId = (String) uploadedFile.get("public_id");
            String secureUrl = (String) uploadedFile.get("secure_url");

            return new FileUploadResult(
                    secureUrl != null ? secureUrl : cloudinary.url().secure(true).generate(publicId),
                    publicId,
                    file.getOriginalFilename(),
                    file.getContentType(),
                    file.getSize()
            );
        } catch (IOException ex) {
            throw new FileUploadFailedException("Failed to upload image to Cloudinary", ex);
        }
    }

    @Override
    public void deleteImage(String url) {
        String publicId = publicIdOf(url);
        if (publicId == null || !publicId.startsWith(properties.getRootFolder())) {
            log.warn("Not an image of this application, so it was not deleted: {}", url);
            return;
        }
        try {
            // invalidate also removes the copies kept by Cloudinary's delivery network
            Map<?, ?> answer = cloudinary.uploader().destroy(publicId, Map.of("invalidate", true));
            if (!"ok".equals(answer.get("result"))) {
                log.warn("Cloudinary did not delete the image {}: {}", publicId, answer.get("result"));
            }
        } catch (IOException | RuntimeException ex) {
            log.error("Failed to delete the image {} from Cloudinary", publicId, ex);
        }
    }

    static String publicIdOf(String url) {
        Matcher matcher = PUBLIC_ID.matcher(url);
        return matcher.find() ? matcher.group(1) : null;
    }
}
