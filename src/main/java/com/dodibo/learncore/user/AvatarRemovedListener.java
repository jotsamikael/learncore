package com.dodibo.learncore.user;

import com.dodibo.learncore.fileUpload.FileUploadService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class AvatarRemovedListener {

    private final FileUploadService fileUploadService;

    /** Runs only once the change is saved, and in the background: the user does not wait for Cloudinary. */
    @Async
    @TransactionalEventListener
    public void deleteAvatar(AvatarRemovedEvent event) {
        if (event.avatarUrl() != null) {
            fileUploadService.deleteImage(event.avatarUrl());
        }
    }
}
