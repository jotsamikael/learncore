package com.dodibo.learncore.notification.push;

import java.util.List;

public interface PushSender {

    /** Never throws. One outcome per message, in the same order. */
    List<PushOutcome> send(List<PushMessage> messages);
}
