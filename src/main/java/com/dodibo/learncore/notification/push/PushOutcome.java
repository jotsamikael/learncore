package com.dodibo.learncore.notification.push;

public enum PushOutcome {
    SENT,
    /** The app was uninstalled, or its token replaced: forget this phone. */
    PHONE_GONE,
    /** Sending again would fail again. */
    REFUSED,
    /** Firebase could not be reached or was busy: try again later. */
    UNAVAILABLE
}
