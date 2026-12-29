package com.dodibo.learncore.email;

import com.dodibo.learncore.tenant.Tenant;

/**
 * Who an email comes from, as the reader sees it. The address itself is always application.mailing.from.
 *
 * @param replyTo where the answers go; null for nowhere in particular
 */
public record EmailSender(String name, String replyTo) {

    /** Platform staff have no tenant: LearnCore writes to them. */
    public static EmailSender of(Tenant tenant) {
        return tenant == null
                ? new EmailSender("LearnCore", null)
                : new EmailSender(tenant.getName(), tenant.getEmail());
    }
}
