package com.familyhealth.notification;

/**
 * A reminder that is due now.
 *
 * @param key unique per reminder occurrence; used to make sure each one is emailed only once
 */
record Reminder(String key, String kind, Long memberId, String subject, String body) {}
