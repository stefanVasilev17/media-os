package com.architecturalthinking.mediaos.publishing;

/** What is known after a failed call to a platform. Only the message is shown to the Director. */
final class PublishingException extends Exception {
    enum Kind {
        /** Nothing was published and trying again later is safe. */
        RETRY,
        /** Nothing was published and the Director has to change something. */
        REJECTED,
        /** It may have been published. Never send again automatically. */
        UNKNOWN
    }
    final Kind kind;
    PublishingException(Kind kind, String message) { super(message); this.kind = kind; }
}
