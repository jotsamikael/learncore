package com.dodibo.learncore.notification;

import com.dodibo.learncore.notification.dto.RegisterDeviceRequest;

public interface StudentDeviceService {

    /** Safe to repeat. A phone belongs to the last student who signed in on it. */
    void register(RegisterDeviceRequest request);

    /** Does nothing if the phone is unknown or now belongs to another student. */
    void remove(String token);
}
